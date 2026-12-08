package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.AudioClip
import com.example.domain.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object MediaImportHelper {

    private const val LARGE_FILE_THRESHOLD_BYTES = 500L * 1024L * 1024L

    fun isLargeFile(bytes: Long): Boolean = bytes >= LARGE_FILE_THRESHOLD_BYTES

    suspend fun importVisualMedia(context: Context, uri: Uri): Result<VideoClip> = withContext(Dispatchers.IO) {
        runCatching {
            tryPersistPermission(context, uri)
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val isImage = mimeType.startsWith("image/")
            val (displayName, sizeBytes) = queryFileNameAndSize(context, uri)
            val localFile = copyUriToLocalMedia(context, uri, displayName, isImage)
            val activeUri = Uri.fromFile(localFile).toString()

            val clipId = UUID.randomUUID().toString()
            if (isImage) {
                val bounds = readImageDimensions(localFile)
                val thumbPath = saveThumbnailFile(context, clipId, 0, decodeScaledBitmap(localFile, 200, 120))
                VideoClip(
                    id = clipId,
                    uriString = activeUri,
                    displayName = displayName,
                    isImage = true,
                    sourceDurationMs = 3000L,
                    trimStartMs = 0L,
                    trimEndMs = 3000L,
                    thumbnailPaths = listOfNotNull(thumbPath),
                    width = bounds.first,
                    height = bounds.second,
                    fileSizeBytes = sizeBytes
                )
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(localFile.absolutePath)
                    val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L
                    val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
                    val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
                    val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    val (w, h) = if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH

                    val thumbs = extractVideoThumbnails(context, retriever, clipId, durationMs, 6)
                    VideoClip(
                        id = clipId,
                        uriString = activeUri,
                        displayName = displayName,
                        isImage = false,
                        sourceDurationMs = durationMs,
                        trimStartMs = 0L,
                        trimEndMs = durationMs,
                        thumbnailPaths = thumbs,
                        width = w,
                        height = h,
                        fileSizeBytes = sizeBytes
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
    }

    suspend fun importAudioMedia(context: Context, uri: Uri): Result<AudioClip> = withContext(Dispatchers.IO) {
        runCatching {
            tryPersistPermission(context, uri)
            val (displayName, _) = queryFileNameAndSize(context, uri)
            val localFile = copyUriToLocalMedia(context, uri, displayName, isImage = false, fallbackExt = "m4a")
            val activeUri = Uri.fromFile(localFile).toString()

            val retriever = MediaMetadataRetriever()
            val durationMs = try {
                retriever.setDataSource(localFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(500L) ?: 10_000L
            } finally {
                runCatching { retriever.release() }
            }

            val waveform = extractWaveformSamples(localFile.absolutePath, 64)
            AudioClip(
                uriString = activeUri,
                title = displayName.substringBeforeLast('.'),
                isVoiceOver = false,
                startTimeMs = 0L,
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                waveformAmplitudes = waveform
            )
        }
    }

    suspend fun createStudioCardClip(
        context: Context,
        title: String,
        startColor: Int,
        endColor: Int,
        width: Int = 1080,
        height: Int = 1920
    ): VideoClip = withContext(Dispatchers.IO) {
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val clipId = UUID.randomUUID().toString()
        val outFile = File(mediaDir, "card_$clipId.png")
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                startColor, endColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val thumb = saveThumbnailFile(context, clipId, 0, Bitmap.createScaledBitmap(bmp, 160, 90, true))
        bmp.recycle()

        VideoClip(
            id = clipId,
            uriString = Uri.fromFile(outFile).toString(),
            displayName = title,
            isImage = true,
            sourceDurationMs = 4000L,
            trimStartMs = 0L,
            trimEndMs = 4000L,
            thumbnailPaths = listOfNotNull(thumb),
            width = width,
            height = height,
            fileSizeBytes = outFile.length()
        )
    }

    suspend fun extractFreezeFrame(
        context: Context,
        clip: VideoClip,
        timeInSourceMs: Long
    ): Result<VideoClip> = withContext(Dispatchers.IO) {
        runCatching {
            val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
            val newId = UUID.randomUUID().toString()
            val outFile = File(mediaDir, "freeze_$newId.png")

            val bitmap = if (clip.isImage) {
                val srcFile = Uri.parse(clip.activeUriString).path?.let { File(it) }
                if (srcFile != null && srcFile.exists()) {
                    android.graphics.BitmapFactory.decodeFile(srcFile.absolutePath)
                } else null
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    val path = Uri.parse(clip.activeUriString).path
                    if (path != null && File(path).exists()) {
                        retriever.setDataSource(path)
                    } else {
                        retriever.setDataSource(context, Uri.parse(clip.activeUriString))
                    }
                    retriever.getFrameAtTime(timeInSourceMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { retriever.release() }
                }
            } ?: error("Unable to capture frame from clip")

            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            val thumb = saveThumbnailFile(context, newId, 0, Bitmap.createScaledBitmap(bitmap, 160, 90, true))
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()

            VideoClip(
                id = newId,
                uriString = Uri.fromFile(outFile).toString(),
                displayName = "Freeze (${clip.displayName})",
                isImage = true,
                sourceDurationMs = 3000L,
                trimStartMs = 0L,
                trimEndMs = 3000L,
                adjustments = clip.adjustments,
                transform = clip.transform,
                thumbnailPaths = listOfNotNull(thumb),
                width = w,
                height = h,
                fileSizeBytes = outFile.length()
            )
        }
    }

    fun extractWaveformSamples(filePath: String, count: Int = 64): List<Float> {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(filePath)
            var audioTrack = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            if (audioTrack < 0) return List(count) { 0.35f }
            extractor.selectTrack(audioTrack)
            val buffer = ByteBuffer.allocate(8192)
            val rawAmps = ArrayList<Float>(count * 4)
            var samples = 0
            while (samples < 300) {
                val size = extractor.readSampleData(buffer, 0)
                if (size <= 0) break
                var sum = 0.0
                val step = max(2, size / 64)
                var idx = 0
                while (idx < size) {
                    sum += abs(buffer.get(idx).toInt())
                    idx += step
                }
                val avg = (sum / max(1, size / step) / 128.0).toFloat().coerceIn(0.08f, 1f)
                rawAmps.add(avg)
                buffer.clear()
                extractor.advance()
                // Skip ahead slightly on long audio files
                if (samples % 3 == 0) extractor.advance()
                samples++
            }
            if (rawAmps.isEmpty()) return List(count) { 0.4f }
            List(count) { i ->
                val mappedIdx = ((i.toFloat() / count) * rawAmps.size).toInt().coerceIn(0, rawAmps.lastIndex)
                rawAmps[mappedIdx]
            }
        } catch (_: Throwable) {
            List(count) { idx -> 0.25f + 0.55f * abs(kotlin.math.sin(idx * 0.45)).toFloat() }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun extractVideoThumbnails(
        context: Context,
        retriever: MediaMetadataRetriever,
        clipId: String,
        durationMs: Long,
        count: Int
    ): List<String> {
        val result = mutableListOf<String>()
        for (i in 0 until count) {
            val timeUs = ((durationMs * (i + 0.5f)) / count).toLong().coerceAtLeast(0L) * 1000L
            val frame = runCatching {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull() ?: continue
            val scaled = scaleBitmapKeepAspect(frame, 180, 120)
            if (scaled !== frame) frame.recycle()
            saveThumbnailFile(context, clipId, i, scaled)?.let { result.add(it) }
            scaled.recycle()
        }
        return result
    }

    private fun saveThumbnailFile(context: Context, clipId: String, index: Int, bitmap: Bitmap?): String? {
        if (bitmap == null) return null
        val dir = File(context.filesDir, "thumbs/$clipId").apply { mkdirs() }
        val file = File(dir, "t_$index.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return file.absolutePath
    }

    private fun scaleBitmapKeepAspect(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val ratio = min(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
        val w = max(1, (src.width * ratio).toInt())
        val h = max(1, (src.height * ratio).toInt())
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun decodeScaledBitmap(file: File, maxW: Int, maxH: Int): Bitmap? {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > maxW * 2 || opts.outHeight / sample > maxH * 2) {
            sample *= 2
        }
        val loadOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath, loadOpts) ?: return null
        val scaled = scaleBitmapKeepAspect(bmp, maxW, maxH)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }

    private fun readImageDimensions(file: File): Pair<Int, Int> {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)
        return (opts.outWidth.takeIf { it > 0 } ?: 1080) to (opts.outHeight.takeIf { it > 0 } ?: 1920)
    }

    private fun tryPersistPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun queryFileNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "clip_${System.currentTimeMillis()}"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private fun copyUriToLocalMedia(
        context: Context,
        uri: Uri,
        displayName: String,
        isImage: Boolean,
        fallbackExt: String = if (isImage) "png" else "mp4"
    ): File {
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = safeName.substringAfterLast('.', fallbackExt)
        val outFile = File(mediaDir, "${UUID.randomUUID()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("Unable to open selected media stream")
        return outFile
    }
}
