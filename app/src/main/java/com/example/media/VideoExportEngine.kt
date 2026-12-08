package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.domain.model.AspectRatioOption
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int) : ExportState
    data class Completed(
        val filePath: String,
        val shareUri: Uri,
        val galleryUri: Uri?,
        val fileSizeBytes: Long
    ) : ExportState
    data class Failed(val message: String) : ExportState
}

@UnstableApi
class VolumeScaleAudioProcessor(private val gain: Float) : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != androidx.media3.common.C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val inShorts = inputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val outShorts = out.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val count = inShorts.remaining()
        for (i in 0 until count) {
            val scaled = (inShorts.get(i) * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outShorts.put(scaled.toShort())
        }
        inputBuffer.position(inputBuffer.position() + remaining)
        out.position(out.position() + remaining)
        out.flip()
    }
}

@UnstableApi
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun computeOutputDimensions(
        aspectRatio: AspectRatioOption,
        resolution: ExportResolution
    ): Pair<Int, Int> {
        val shortSide = resolution.shortSidePx
        val (w, h) = when (aspectRatio) {
            AspectRatioOption.RATIO_9_16, AspectRatioOption.ORIGINAL -> shortSide to (shortSide * 16 / 9)
            AspectRatioOption.RATIO_16_9 -> (shortSide * 16 / 9) to shortSide
            AspectRatioOption.RATIO_1_1 -> shortSide to shortSide
            AspectRatioOption.RATIO_4_5 -> shortSide to (shortSide * 5 / 4)
        }
        return ((w / 16) * 16) to ((h / 16) * 16)
    }

    fun startExport(
        project: ClipForgeProject,
        onStateChange: (ExportState) -> Unit
    ) {
        if (project.mainClips.isEmpty()) {
            onStateChange(ExportState.Failed("Add at least one video or photo clip before exporting."))
            return
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outputFile = File(exportDir, "ClipForge_${System.currentTimeMillis()}.mp4")
        val (outW, outH) = computeOutputDimensions(project.aspectRatio, project.exportResolution)
        val cachedOverlayBitmaps = mutableMapOf<String, Bitmap>()

        val mainEditedItems = project.mainClips.map { clip ->
            val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.activeUriString))
            if (clip.isImage) {
                mediaItemBuilder.setImageDurationMs(clip.effectiveDurationMs)
            } else {
                mediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 200L))
                        .build()
                )
            }

            val videoEffects = mutableListOf<Effect>()
            if (abs(clip.speed - 1f) > 0.02f && !clip.isImage) {
                videoEffects.add(SpeedChangeEffect(clip.speed.coerceIn(0.1f, 10f)))
            }
            val t = clip.transform
            if (t.cropLeft > 0.01f || t.cropTop > 0.01f || t.cropRight < 0.99f || t.cropBottom < 0.99f) {
                videoEffects.add(
                    Crop(
                        (t.cropLeft * 2f - 1f).coerceIn(-1f, 0.9f),
                        (t.cropRight * 2f - 1f).coerceIn(-0.9f, 1f),
                        (1f - t.cropBottom * 2f).coerceIn(-1f, 0.9f),
                        (1f - t.cropTop * 2f).coerceIn(-0.9f, 1f)
                    )
                )
            }
            val sx = t.scale * (if (t.flipH) -1f else 1f)
            val sy = t.scale * (if (t.flipV) -1f else 1f)
            if (abs(t.rotationDeg) > 0.5f || abs(sx - 1f) > 0.01f || abs(sy - 1f) > 0.01f) {
                videoEffects.add(
                    ScaleAndRotateTransformation.Builder()
                        .setRotationDegrees(-t.rotationDeg)
                        .setScale(sx, sy)
                        .build()
                )
            }
            val adj = clip.adjustments
            if (adj.presetId != "original" || abs(adj.brightness) > 0.01f || abs(adj.contrast) > 0.01f ||
                abs(adj.saturation) > 0.01f || abs(adj.exposure) > 0.01f || abs(adj.temperature) > 0.01f ||
                abs(adj.tint) > 0.01f
            ) {
                val matrix = OverlayRenderEngine.buildGlRgbMatrix4x4(adj)
                videoEffects.add(RgbMatrix { _, _ -> matrix })
            }

            val audioProcessors = mutableListOf<AudioProcessor>()
            val effectiveVol = (clip.volume * project.masterVolume).coerceIn(0f, 2f)
            if (!clip.muted && abs(effectiveVol - 1f) > 0.05f) {
                audioProcessors.add(VolumeScaleAudioProcessor(effectiveVol))
            }

            EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(clip.muted || clip.isImage)
                .setFrameRate(project.exportFps)
                .setEffects(Effects(audioProcessors, videoEffects))
                .build()
        }

        val videoSequence = EditedMediaItemSequence.Builder(mainEditedItems).build()
        val sequences = mutableListOf(videoSequence)

        val activeAudioClips = project.audioClips.filter { !it.muted && it.volume > 0.01f }
        if (activeAudioClips.isNotEmpty()) {
            val audioItems = activeAudioClips.map { audio ->
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(audio.uriString))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audio.trimStartMs)
                            .setEndPositionMs(audio.trimEndMs.coerceAtLeast(audio.trimStartMs + 200L))
                            .build()
                    )
                    .build()
                val vol = (audio.volume * project.masterVolume).coerceIn(0f, 2f)
                EditedMediaItem.Builder(item)
                    .setEffects(Effects(listOf(VolumeScaleAudioProcessor(vol)), emptyList()))
                    .build()
            }
            sequences.add(EditedMediaItemSequence.Builder(audioItems).build())
        }

        val compositionEffects = mutableListOf<Effect>(
            Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT)
        )

        val hasOverlaysOrText = project.overlayItems.isNotEmpty() ||
            project.textItems.isNotEmpty() ||
            project.mainClips.any { it.adjustments.vignette > 0.01f }

        if (hasOverlaysOrText) {
            val overlay = object : BitmapOverlay() {
                private var videoSize = Size(outW, outH)
                private var lastBitmap: Bitmap? = null
                private var lastRenderMs: Long = -1000L

                override fun configure(videoSize: Size) {
                    super.configure(videoSize)
                    this.videoSize = videoSize
                }

                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    val timeMs = presentationTimeUs / 1000L
                    val existing = lastBitmap
                    // Reuse frame if within 16ms bucket to speed up encoding
                    if (existing != null && abs(timeMs - lastRenderMs) < 16L) {
                        return existing
                    }
                    lastRenderMs = timeMs
                    val rendered = OverlayRenderEngine.renderTimelineOverlayFrame(
                        context = context,
                        project = project,
                        timelineMs = timeMs,
                        canvasWidth = videoSize.width.coerceAtLeast(320),
                        canvasHeight = videoSize.height.coerceAtLeast(320),
                        cachedOverlayBitmaps = cachedOverlayBitmaps
                    )
                    lastBitmap?.recycle()
                    lastBitmap = rendered
                    return rendered
                }
            }
            compositionEffects.add(OverlayEffect(listOf(overlay)))
        }

        val composition = Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compositionEffects))
            .build()

        val bitrateBps = project.exportQuality.bitrateMbps * 1_000_000
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(bitrateBps)
                    .build()
            )
            .build()

        onStateChange(ExportState.Exporting(0))

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    cachedOverlayBitmaps.values.forEach { it.recycle() }
                    cachedOverlayBitmaps.clear()
                    val galleryUri = saveMp4ToGallery(outputFile)
                    val shareUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        outputFile
                    )
                    onStateChange(
                        ExportState.Completed(
                            filePath = outputFile.absolutePath,
                            shareUri = shareUri,
                            galleryUri = galleryUri,
                            fileSizeBytes = outputFile.length()
                        )
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    cachedOverlayBitmaps.values.forEach { it.recycle() }
                    cachedOverlayBitmaps.clear()
                    onStateChange(
                        ExportState.Failed(
                            exportException.localizedMessage ?: "Export failed on this device codec."
                        )
                    )
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(composition, outputFile.absolutePath)

        val holder = ProgressHolder()
        progressRunnable = object : Runnable {
            override fun run() {
                val t = activeTransformer ?: return
                val state = t.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onStateChange(ExportState.Exporting(holder.progress.coerceIn(0, 99)))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        mainHandler.postDelayed(progressRunnable!!, 250L)
    }

    fun cancelExport() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun saveMp4ToGallery(file: File): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipForge")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }
}
