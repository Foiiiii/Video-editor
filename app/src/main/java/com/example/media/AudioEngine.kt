package com.example.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.domain.model.AudioClip
import com.example.domain.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

object AudioEngine {

    suspend fun extractAudioFromVideo(context: Context, clip: VideoClip): Result<AudioClip> = withContext(Dispatchers.IO) {
        runCatching {
            val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(mediaDir, "extracted_${UUID.randomUUID()}.m4a")
            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null

            try {
                val path = Uri.parse(clip.activeUriString).path
                if (path != null && File(path).exists()) {
                    extractor.setDataSource(path)
                } else {
                    extractor.setDataSource(context, Uri.parse(clip.activeUriString), null)
                }

                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = format
                        break
                    }
                }
                if (audioTrackIndex < 0 || audioFormat == null) {
                    error("This clip does not contain an audio track.")
                }

                extractor.selectTrack(audioTrackIndex)
                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val muxerTrack = muxer.addTrack(audioFormat)
                muxer.start()

                val startUs = clip.trimStartMs * 1000L
                val endUs = clip.trimEndMs * 1000L
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                val buffer = ByteBuffer.allocate(256 * 1024)
                val bufferInfo = MediaCodec.BufferInfo()
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val pts = extractor.sampleTime
                    if (pts > endUs) break
                    if (pts >= startUs) {
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = (pts - startUs).coerceAtLeast(0L)
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                    }
                    extractor.advance()
                }
            } finally {
                runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }

            val durationMs = readDurationMs(outFile.absolutePath).coerceAtLeast(500L)
            val waveform = MediaImportHelper.extractWaveformSamples(outFile.absolutePath, 64)
            AudioClip(
                uriString = Uri.fromFile(outFile).toString(),
                title = "Audio: ${clip.displayName.substringBeforeLast('.')}",
                isVoiceOver = false,
                startTimeMs = 0L,
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                waveformAmplitudes = waveform
            )
        }
    }

    private fun readDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L
        } catch (_: Throwable) {
            3000L
        } finally {
            runCatching { retriever.release() }
        }
    }
}

class VoiceOverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeWallMs: Long = 0L
    private val capturedAmplitudes = mutableListOf<Float>()

    fun startRecording(): Result<File> = runCatching {
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val file = File(mediaDir, "vo_${UUID.randomUUID()}.m4a")
        outputFile = file
        capturedAmplitudes.clear()

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        startTimeWallMs = System.currentTimeMillis()
        file
    }

    fun sampleNormalizedAmplitude(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        val norm = (amp / 22000f).coerceIn(0.08f, 1f)
        capturedAmplitudes.add(norm)
        return norm
    }

    fun stopAndBuildClip(timelineInsertMs: Long): AudioClip? {
        val file = outputFile ?: return null
        val elapsedMs = (System.currentTimeMillis() - startTimeWallMs).coerceAtLeast(500L)
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null

        if (!file.exists() || file.length() == 0L) return null
        val waveform = if (capturedAmplitudes.isEmpty()) {
            MediaImportHelper.extractWaveformSamples(file.absolutePath, 48)
        } else {
            val targetCount = 48
            List(targetCount) { i ->
                val idx = ((i.toFloat() / targetCount) * capturedAmplitudes.size).toInt()
                    .coerceIn(0, capturedAmplitudes.lastIndex)
                capturedAmplitudes[idx]
            }
        }
        return AudioClip(
            uriString = Uri.fromFile(file).toString(),
            title = "Voiceover",
            isVoiceOver = true,
            startTimeMs = timelineInsertMs,
            sourceDurationMs = elapsedMs,
            trimStartMs = 0L,
            trimEndMs = elapsedMs,
            waveformAmplitudes = waveform
        )
    }

    fun cancel() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}
