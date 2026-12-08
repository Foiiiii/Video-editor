package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.os.Build
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import com.example.domain.model.AspectRatioOption
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.interpolateKeyframes
import com.example.domain.model.volumeAtTimelinePosition
import com.example.media.OverlayRenderEngine
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import kotlin.math.abs
import kotlin.math.max

@Composable
fun PreviewCanvas(
    project: ClipForgeProject,
    playheadMs: Long,
    isPlaying: Boolean,
    onTickPlayhead: (Long) -> Unit,
    onPausePlayback: () -> Unit,
    onDragSelectedElement: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Main video player + auxiliary audio track player
    val videoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }
    val audioPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            videoPlayer.release()
            audioPlayer.release()
        }
    }

    val ranges = remember(project.mainClips) { project.mainClipRanges() }
    val activeTriple = remember(ranges, playheadMs) {
        ranges.firstOrNull { (_, s, e) -> playheadMs in s until e } ?: ranges.lastOrNull()
    }
    val activeClip = activeTriple?.first
    val activeClipStartMs = activeTriple?.second ?: 0L
    val activeClipEndMs = activeTriple?.third ?: 0L

    var loadedClipUri by remember { mutableStateOf<String?>(null) }
    var loadedAudioUri by remember { mutableStateOf<String?>(null) }
    val cachedOverlayBitmaps = remember { mutableStateMapOf<String, Bitmap>() }

    // Advance playhead smoothly when playing
    LaunchedEffect(isPlaying, project.totalDurationMs()) {
        if (!isPlaying) {
            videoPlayer.pause()
            audioPlayer.pause()
            return@LaunchedEffect
        }
        val total = project.totalDurationMs().coerceAtLeast(100L)
        var lastTick = System.currentTimeMillis()
        while (isActive && isPlaying) {
            delay(24L)
            val now = System.currentTimeMillis()
            val dt = (now - lastTick).coerceIn(1L, 80L)
            lastTick = now
            val next = playheadMs + dt
            if (next >= total) {
                onTickPlayhead(total)
                onPausePlayback()
                break
            } else {
                onTickPlayhead(next)
            }
        }
    }

    // Sync ExoPlayer to active video clip & playhead
    LaunchedEffect(activeClip?.id, activeClip?.activeUriString, activeClip?.speed, activeClip?.volume, activeClip?.muted, project.masterVolume, isPlaying) {
        val clip = activeClip
        if (clip == null || clip.isImage) {
            videoPlayer.pause()
            return@LaunchedEffect
        }
        val key = "${clip.id}_${clip.activeUriString}"
        if (loadedClipUri != key) {
            loadedClipUri = key
            videoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(clip.activeUriString)))
            videoPlayer.prepare()
        }
        val clipLocalMs = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
        val sourcePosMs = (clip.trimStartMs + (clipLocalMs * clip.speed).toLong()).coerceIn(clip.trimStartMs, clip.trimEndMs)
        if (abs(videoPlayer.currentPosition - sourcePosMs) > 220L || !isPlaying) {
            videoPlayer.seekTo(sourcePosMs)
        }
        videoPlayer.playbackParameters = PlaybackParameters(clip.speed.coerceIn(0.1f, 10f))
        videoPlayer.volume = if (clip.muted) 0f else (clip.volume * project.masterVolume).coerceIn(0f, 1f)
        if (isPlaying) {
            if (!videoPlayer.isPlaying) videoPlayer.play()
        } else {
            videoPlayer.pause()
        }
    }

    // Seek videoPlayer accurately while scrubbing when paused
    LaunchedEffect(playheadMs, isPlaying) {
        val clip = activeClip
        if (!isPlaying && clip != null && !clip.isImage) {
            val clipLocalMs = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
            val sourcePosMs = (clip.trimStartMs + (clipLocalMs * clip.speed).toLong()).coerceIn(clip.trimStartMs, clip.trimEndMs)
            if (abs(videoPlayer.currentPosition - sourcePosMs) > 60L) {
                videoPlayer.seekTo(sourcePosMs)
            }
        }
    }

    // Sync primary active AudioClip during playback
    val activeAudio = remember(project.audioClips, playheadMs) {
        project.audioClips.firstOrNull { playheadMs in it.startTimeMs until it.endTimeMs }
    }
    LaunchedEffect(activeAudio?.id, activeAudio?.uriString, isPlaying, playheadMs / 250L) {
        val audio = activeAudio
        if (audio == null || !isPlaying) {
            audioPlayer.pause()
            return@LaunchedEffect
        }
        if (loadedAudioUri != audio.id) {
            loadedAudioUri = audio.id
            audioPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(audio.uriString)))
            audioPlayer.prepare()
        }
        val audioSourcePos = audio.trimStartMs + (playheadMs - audio.startTimeMs)
        if (abs(audioPlayer.currentPosition - audioSourcePos) > 260L) {
            audioPlayer.seekTo(audioSourcePos)
        }
        audioPlayer.volume = (audio.volumeAtTimelinePosition(playheadMs) * project.masterVolume).coerceIn(0f, 1f)
        if (!audioPlayer.isPlaying) audioPlayer.play()
    }

    // Compute live overlay bitmap for Text, Stickers, Shapes, PIP & Vignette
    var overlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        project,
        playheadMs / 32L
    ) {
        if (project.overlayItems.isEmpty() && project.textItems.isEmpty() &&
            (activeClip?.adjustments?.vignette ?: 0f) <= 0.01f
        ) {
            overlayBitmap = null
        } else {
            val (bw, bh) = when (project.aspectRatio) {
                AspectRatioOption.RATIO_16_9 -> 640 to 360
                AspectRatioOption.RATIO_1_1 -> 480 to 480
                AspectRatioOption.RATIO_4_5 -> 432 to 540
                else -> 360 to 640
            }
            overlayBitmap = OverlayRenderEngine.renderTimelineOverlayFrame(
                context = context,
                project = project,
                timelineMs = playheadMs,
                canvasWidth = bw,
                canvasHeight = bh,
                cachedOverlayBitmaps = cachedOverlayBitmaps
            )
        }
    }

    val stageRatio = remember(project.aspectRatio, activeClip) {
        if (project.aspectRatio == AspectRatioOption.ORIGINAL && activeClip != null && activeClip.height > 0) {
            (activeClip.width.toFloat() / activeClip.height.toFloat()).coerceIn(0.45f, 2.2f)
        } else {
            project.aspectRatio.ratio
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioObsidian)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val maxW = maxWidth
        val maxH = maxHeight
        val stageMod = if (maxW / maxH > stageRatio) {
            Modifier.fillMaxHeight().aspectRatio(stageRatio)
        } else {
            Modifier.fillMaxWidth().aspectRatio(stageRatio)
        }

        Box(
            modifier = stageMod
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                .clipToBounds()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (size.width > 0 && size.height > 0) {
                            onDragSelectedElement(dragAmount.x / size.width, dragAmount.y / size.height)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (activeClip == null) {
                Text(
                    text = "Tap + Add Media below to begin",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                val localMs = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
                val kf = interpolateKeyframes(
                    keyframes = activeClip.keyframes,
                    localTimeMs = localMs,
                    defaultPosX = 0.5f + activeClip.transform.panX * 0.5f,
                    defaultPosY = 0.5f + activeClip.transform.panY * 0.5f,
                    defaultScale = activeClip.transform.scale,
                    defaultRotation = activeClip.transform.rotationDeg,
                    defaultOpacity = 1f
                )

                // Compute transition animation at end of clip
                val remainingMs = (activeClipEndMs - playheadMs).coerceAtLeast(0L)
                val transDur = activeClip.transitionDurationMs.coerceAtLeast(200L)
                val inTransition = activeClip.transitionOut != TransitionType.NONE && remainingMs in 0L..transDur
                val transProgress = if (inTransition) (1f - remainingMs.toFloat() / transDur).coerceIn(0f, 1f) else 0f

                var transAlpha = 1f
                var transScale = 1f
                var transShiftX = 0f
                var transShiftY = 0f
                var flashAlpha = 0f

                if (inTransition) {
                    when (activeClip.transitionOut) {
                        TransitionType.NONE -> Unit
                        TransitionType.FADE, TransitionType.DISSOLVE -> transAlpha = 1f - transProgress
                        TransitionType.SLIDE_LEFT -> transShiftX = -transProgress
                        TransitionType.SLIDE_RIGHT -> transShiftX = transProgress
                        TransitionType.ZOOM_IN -> {
                            transScale = 1f + transProgress * 0.6f
                            transAlpha = 1f - transProgress
                        }
                        TransitionType.ZOOM_OUT -> {
                            transScale = (1f - transProgress * 0.45f).coerceAtLeast(0.4f)
                            transAlpha = 1f - transProgress
                        }
                        TransitionType.WIPE_LEFT -> transShiftX = -transProgress * 0.9f
                        TransitionType.WIPE_UP -> transShiftY = -transProgress * 0.9f
                        TransitionType.FLASH -> flashAlpha = if (transProgress < 0.5f) transProgress * 2f else (1f - transProgress) * 2f
                    }
                }

                // Background blur fill if enabled
                if (activeClip.backgroundBlur > 0.02f) {
                    val blurThumb = activeClip.thumbnailPaths.firstOrNull() ?: if (activeClip.isImage) activeClip.uriString else null
                    val bgBmp = remember(blurThumb) {
                        blurThumb?.let { p ->
                            val path = if (p.startsWith("file:")) Uri.parse(p).path else p
                            path?.let { BitmapFactory.decodeFile(it) }
                        }
                    }
                    if (bgBmp != null) {
                        Image(
                            bitmap = bgBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur((activeClip.backgroundBlur * 24f).dp)
                                .alpha(0.85f)
                        )
                    }
                }

                val colorFilter = remember(activeClip.adjustments) {
                    androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                        androidx.compose.ui.graphics.ColorMatrix(
                            OverlayRenderEngine.buildAndroidColorMatrix(activeClip.adjustments).array
                        )
                    )
                }

                val transformModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val flipX = if (activeClip.transform.flipH) -1f else 1f
                        val flipY = if (activeClip.transform.flipV) -1f else 1f
                        scaleX = kf.scale * transScale * flipX
                        scaleY = kf.scale * transScale * flipY
                        rotationZ = kf.rotationDeg
                        translationX = ((kf.posX - 0.5f) + transShiftX) * size.width
                        translationY = ((kf.posY - 0.5f) + transShiftY) * size.height
                        alpha = kf.opacity * transAlpha
                    }
                    .let { mod ->
                        val blurDp = (activeClip.adjustments.blur * 16f).dp
                        if (activeClip.adjustments.blur > 0.02f) mod.blur(blurDp) else mod
                    }

                if (activeClip.isImage) {
                    val imageBmp = remember(activeClip.activeUriString, activeClip.chromaKey) {
                        val path = Uri.parse(activeClip.activeUriString).path
                        val raw = if (path != null && File(path).exists()) BitmapFactory.decodeFile(path) else null
                        if (raw != null && activeClip.chromaKey.enabled) {
                            val keyed = OverlayRenderEngine.applyChromaKey(raw, activeClip.chromaKey)
                            raw.recycle()
                            keyed
                        } else raw
                    }
                    if (imageBmp != null) {
                        Image(
                            bitmap = imageBmp.asImageBitmap(),
                            contentDescription = activeClip.displayName,
                            contentScale = ContentScale.Fit,
                            colorFilter = colorFilter,
                            modifier = transformModifier
                        )
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { tv ->
                                videoPlayer.setVideoTextureView(tv)
                            }
                        },
                        update = { tv ->
                            videoPlayer.setVideoTextureView(tv)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val cm = OverlayRenderEngine.buildAndroidColorMatrix(activeClip.adjustments)
                                tv.setRenderEffect(
                                    android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                                )
                            }
                        },
                        modifier = transformModifier
                    )
                }

                // Flash transition overlay
                if (flashAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = flashAlpha.coerceIn(0f, 1f)))
                    )
                }

                // Sharpness / Chroma hint badge if chroma enabled on video
                if (activeClip.chromaKey.enabled && !activeClip.isImage) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .background(StudioSurface.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Chroma Key Active", style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                    }
                }
            }

            // Live Text, Stickers, Shapes, PIP & Vignette Overlay Layer
            overlayBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Active overlays",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
