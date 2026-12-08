package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import com.example.domain.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.min

object VideoReverseEngine {

    /**
     * Reverses a trimmed video segment by sampling frames in reverse order
     * and encoding them via hardware-backed MediaCodec Surface -> MediaMuxer.
     * Capped cleanly at 720p / 15s (max 300 frames) for device memory safety.
     */
    suspend fun reverseVideoClip(
        context: Context,
        clip: VideoClip,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (clip.isImage) error("Static images do not need reversal.")
            val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(mediaDir, "rev_${UUID.randomUUID()}.mp4")

            val retriever = MediaMetadataRetriever()
            var codec: MediaCodec? = null
            var muxer: MediaMuxer? = null

            try {
                val path = Uri.parse(clip.uriString).path
                if (path != null && File(path).exists()) {
                    retriever.setDataSource(path)
                } else {
                    retriever.setDataSource(context, Uri.parse(clip.uriString))
                }

                val durationMs = (clip.trimEndMs - clip.trimStartMs).coerceIn(300L, 15_000L)
                val fps = 20
                val totalFrames = ((durationMs / 1000.0) * fps).toInt().coerceIn(6, 300)

                val scaleFactor = min(1f, 720f / maxOf(1, minOf(clip.width, clip.height)))
                val outW = (((clip.width * scaleFactor).toInt() / 16) * 16).coerceAtLeast(320)
                val outH = (((clip.height * scaleFactor).toInt() / 16) * 16).coerceAtLeast(320)

                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }

                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = codec.createInputSurface()
                codec.start()

                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                var trackIndex = -1
                var muxerStarted = false
                val bufferInfo = MediaCodec.BufferInfo()

                fun drainEncoder(endOfStream: Boolean) {
                    if (endOfStream) codec.signalEndOfInputStream()
                    while (true) {
                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                            if (!endOfStream) break
                        } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        } else if (outIdx >= 0) {
                            val encoded = codec.getOutputBuffer(outIdx)
                            if (encoded != null && bufferInfo.size > 0 && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }

                val dstRect = Rect(0, 0, outW, outH)
                for (i in 0 until totalFrames) {
                    val progress = (i + 1).toFloat() / totalFrames.toFloat()
                    val reverseRatio = 1f - (i.toFloat() / maxOf(1, totalFrames - 1))
                    val sampleTimeUs = (clip.trimStartMs + (durationMs * reverseRatio).toLong()) * 1000L

                    val rawBitmap = retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (rawBitmap != null) {
                        val canvas: Canvas = inputSurface.lockCanvas(null)
                        try {
                            canvas.drawColor(android.graphics.Color.BLACK)
                            canvas.drawBitmap(rawBitmap, null, dstRect, null)
                        } finally {
                            inputSurface.unlockCanvasAndPost(canvas)
                        }
                        rawBitmap.recycle()
                    }
                    drainEncoder(false)
                    onProgress(progress)
                }

                drainEncoder(true)
                inputSurface.release()
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { retriever.release() }
            }

            Uri.fromFile(outFile).toString()
        }
    }
}
