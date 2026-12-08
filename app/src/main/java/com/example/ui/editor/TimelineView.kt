package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.AudioClip
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.OverlayItem
import com.example.domain.model.TextItem
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.formatTimecode
import com.example.ui.theme.AmberTrack
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTrack
import com.example.ui.theme.GoldKeyframe
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletTrack
import com.example.ui.viewmodel.SelectionTarget
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MultiTrackTimeline(
    project: ClipForgeProject,
    playheadMs: Long,
    isPlaying: Boolean,
    dpPerSec: Float,
    snapEnabled: Boolean,
    showWaveforms: Boolean,
    selection: SelectionTarget,
    onSeekMs: (Long) -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleSnap: () -> Unit,
    onSelect: (SelectionTarget) -> Unit,
    onOpenTransition: (String) -> Unit,
    onTrimMainClip: (String, Long, Long) -> Unit,
    onUpdateOverlayTiming: (String, Long, Long) -> Unit,
    onUpdateTextTiming: (String, Long, Long) -> Unit,
    onUpdateAudioClip: (AudioClip) -> Unit,
    onAddVisualClip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val totalDurationMs = max(10_000L, project.totalDurationMs() + 3000L)
    val totalWidthDp = ((totalDurationMs / 1000f) * dpPerSec).dp
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }
    val pxPerMs = pxPerSec / 1000f

    // Keep playhead visible during playback
    LaunchedEffect(playheadMs, isPlaying) {
        if (isPlaying) {
            val targetPx = (playheadMs * pxPerMs).roundToInt()
            if (targetPx > scrollState.value + 400 || targetPx < scrollState.value) {
                scrollState.scrollTo((targetPx - 180).coerceAtLeast(0))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .border(1.dp, StudioBorder)
    ) {
        // Timeline Mini-Header (Zoom, Snap, Track Legend)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurfaceElevated)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (snapEnabled) CyanPrimary.copy(alpha = 0.2f) else StudioCard,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleSnap)
                        .testTag("snap_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.GridOn,
                            contentDescription = "Toggle magnetic snap",
                            tint = if (snapEnabled) CyanPrimary else TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (snapEnabled) "Snap ON" else "Snap OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapEnabled) CyanPrimary else TextMuted
                        )
                    }
                }
                Text(
                    text = "4 Tracks",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onZoomChange(dpPerSec - 14f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out timeline", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${((dpPerSec / 56f) * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                IconButton(
                    onClick = { onZoomChange(dpPerSec + 14f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in timeline", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Scrollable Multi-Track Canvas with Pinch Zoom & Scrubbing
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(dpPerSec) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            onZoomChange(dpPerSec * zoom)
                        }
                    }
                }
        ) {
            val sidePad = maxWidth / 2
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState)
            ) {
                Box(
                    modifier = Modifier
                        .width(totalWidthDp + sidePad)
                        .fillMaxHeight()
                        .padding(start = 16.dp, end = sidePad)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // 1. Time Ruler (draggable scrub)
                        TimeRulerBar(
                            totalDurationMs = totalDurationMs,
                            dpPerSec = dpPerSec,
                            totalWidthDp = totalWidthDp,
                            onSeekMs = onSeekMs
                        )

                        // 2. Main Video/Photo Track
                        MainVideoTrackRow(
                            project = project,
                            dpPerSec = dpPerSec,
                            selection = selection,
                            onSelect = onSelect,
                            onOpenTransition = onOpenTransition,
                            onTrimMainClip = onTrimMainClip,
                            onAddVisualClip = onAddVisualClip
                        )

                        // 3. Overlay / PIP / Sticker / Shape Track
                        OverlayTrackRow(
                            items = project.overlayItems,
                            totalWidthDp = totalWidthDp,
                            dpPerSec = dpPerSec,
                            selection = selection,
                            onSelect = { onSelect(SelectionTarget.Overlay(it)) },
                            onUpdateTiming = onUpdateOverlayTiming
                        )

                        // 4. Text / Captions Track
                        TextTrackRow(
                            items = project.textItems,
                            totalWidthDp = totalWidthDp,
                            dpPerSec = dpPerSec,
                            selection = selection,
                            onSelect = { onSelect(SelectionTarget.Text(it)) },
                            onUpdateTiming = onUpdateTextTiming
                        )

                        // 5. Audio / Voice-Over Track
                        AudioTrackRow(
                            clips = project.audioClips,
                            totalWidthDp = totalWidthDp,
                            dpPerSec = dpPerSec,
                            showWaveforms = showWaveforms,
                            selection = selection,
                            onSelect = { onSelect(SelectionTarget.Audio(it)) },
                            onUpdateAudio = onUpdateAudioClip
                        )
                    }

                    // Playhead Needle across all tracks
                    val playheadX = ((playheadMs / 1000f) * dpPerSec).dp
                    Box(
                        modifier = Modifier
                            .offset(x = playheadX - 6.dp)
                            .width(14.dp)
                            .fillMaxHeight()
                            .pointerInput(pxPerMs) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val deltaMs = (dragAmount.x / pxPerMs).roundToInt()
                                    onSeekMs((playheadMs + deltaMs).coerceAtLeast(0L))
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(CyanPrimary)
                                .border(1.5.dp, StudioObsidian, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color.White)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeRulerBar(
    totalDurationMs: Long,
    dpPerSec: Float,
    totalWidthDp: Dp,
    onSeekMs: (Long) -> Unit
) {
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }
    val stepSec = when {
        dpPerSec >= 80f -> 1
        dpPerSec >= 40f -> 2
        else -> 5
    }
    val totalSecs = (totalDurationMs / 1000L).toInt()

    Box(
        modifier = Modifier
            .width(totalWidthDp)
            .height(22.dp)
            .background(StudioObsidian)
            .pointerInput(pxPerSec) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val ms = ((change.position.x / pxPerSec) * 1000f).toLong().coerceAtLeast(0L)
                    onSeekMs(ms)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalTicks = (totalDurationMs / 500L).toInt()
            for (i in 0..totalTicks) {
                val x = (i * 0.5f) * pxPerSec
                val isMajor = (i % (stepSec * 2)) == 0
                drawLine(
                    color = if (isMajor) TextSecondary else StudioBorder,
                    start = Offset(x, size.height),
                    end = Offset(x, if (isMajor) 4f else 12f),
                    strokeWidth = if (isMajor) 2f else 1f
                )
            }
        }
        for (s in 0..totalSecs step stepSec) {
            Text(
                text = formatTimecode(s * 1000L, showTenths = false),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.offset(x = (s * dpPerSec).dp + 3.dp, y = 2.dp)
            )
        }
    }
}

@Composable
private fun MainVideoTrackRow(
    project: ClipForgeProject,
    dpPerSec: Float,
    selection: SelectionTarget,
    onSelect: (SelectionTarget) -> Unit,
    onOpenTransition: (String) -> Unit,
    onTrimMainClip: (String, Long, Long) -> Unit,
    onAddVisualClip: () -> Unit
) {
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }

    Row(
        modifier = Modifier.height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (project.mainClips.isEmpty()) {
            Surface(
                color = StudioCard,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .height(54.dp)
                    .width(164.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAddVisualClip)
                    .testTag("timeline_add_clip_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Clip", style = MaterialTheme.typography.titleSmall, color = CyanPrimary)
                }
            }
        } else {
            project.mainClips.forEachIndexed { idx, clip ->
                val isSelected = selection == SelectionTarget.MainClip(clip.id)
                val widthDp = ((clip.effectiveDurationMs / 1000f) * dpPerSec).dp.coerceAtLeast(36.dp)

                MainClipBlock(
                    clip = clip,
                    widthDp = widthDp,
                    isSelected = isSelected,
                    pxPerSec = pxPerSec,
                    onClick = { onSelect(SelectionTarget.MainClip(clip.id)) },
                    onTrim = { newStart, newEnd -> onTrimMainClip(clip.id, newStart, newEnd) }
                )

                // Transition Diamond between clips
                if (idx < project.mainClips.lastIndex) {
                    val hasTrans = clip.transitionOut != TransitionType.NONE
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (hasTrans) CyanPrimary else StudioCard)
                            .border(1.dp, if (hasTrans) CyanPrimary else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable { onOpenTransition(clip.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Edit transition",
                            tint = if (hasTrans) StudioObsidian else TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioCard)
                    .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onAddVisualClip),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add more clips", tint = CyanPrimary)
            }
        }
    }
}

@Composable
private fun MainClipBlock(
    clip: VideoClip,
    widthDp: Dp,
    isSelected: Boolean,
    pxPerSec: Float,
    onClick: () -> Unit,
    onTrim: (Long, Long) -> Unit
) {
    Box(
        modifier = Modifier
            .width(widthDp)
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioCard)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) CyanPrimary else StudioBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag("main_clip_${clip.id}")
    ) {
        // Filmstrip thumbnails
        Row(modifier = Modifier.fillMaxSize()) {
            if (clip.thumbnailPaths.isNotEmpty()) {
                clip.thumbnailPaths.forEach { path ->
                    AsyncImage(
                        model = File(path),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }

        // Subtle scrim + Clip label + Speed / Reverse badge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = clip.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (clip.speed != 1f) {
                    Text(
                        text = "${"%.1f".format(clip.speed)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (clip.isReversed) {
                    Text("REV", style = MaterialTheme.typography.labelSmall, color = CoralAccent, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = formatTimecode(clip.effectiveDurationMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.BottomStart)
            )

            // Keyframe diamonds on clip
            if (clip.keyframes.isNotEmpty()) {
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    clip.keyframes.take(5).forEach { _ ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(GoldKeyframe, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }

        // Draggable Trim Handles when selected
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(CyanPrimary)
                    .pointerInput(clip.id, pxPerSec) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount.x / pxPerSec) * 1000f * clip.speed).toLong()
                            onTrim(clip.trimStartMs + deltaMs, clip.trimEndMs)
                        }
                    }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(CyanPrimary)
                    .pointerInput(clip.id, pxPerSec) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount.x / pxPerSec) * 1000f * clip.speed).toLong()
                            onTrim(clip.trimStartMs, clip.trimEndMs + deltaMs)
                        }
                    }
            )
        }
    }
}

@Composable
private fun OverlayTrackRow(
    items: List<OverlayItem>,
    totalWidthDp: Dp,
    dpPerSec: Float,
    selection: SelectionTarget,
    onSelect: (String) -> Unit,
    onUpdateTiming: (String, Long, Long) -> Unit
) {
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }

    Box(
        modifier = Modifier
            .width(totalWidthDp)
            .height(30.dp)
            .background(StudioObsidian.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
    ) {
        if (items.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VioletTrack.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Overlay / PIP / Stickers", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        } else {
            items.forEach { item ->
                val isSelected = selection == SelectionTarget.Overlay(item.id)
                val offsetDp = ((item.startTimeMs / 1000f) * dpPerSec).dp
                val widthDp = ((item.durationMs / 1000f) * dpPerSec).dp.coerceAtLeast(36.dp)
                var dragAccum by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(with(density) { offsetDp.toPx() }.roundToInt(), 0) }
                        .width(widthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(VioletTrack.copy(alpha = if (isSelected) 0.45f else 0.28f))
                        .border(if (isSelected) 1.5.dp else 1.dp, VioletTrack, RoundedCornerShape(6.dp))
                        .clickable { onSelect(item.id) }
                        .pointerInput(item.id, pxPerSec) {
                            detectDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccum += dragAmount.x
                                    val deltaMs = ((dragAccum / pxPerSec) * 1000f).toLong()
                                    if (kotlin.math.abs(deltaMs) > 60L) {
                                        onUpdateTiming(item.id, item.startTimeMs + deltaMs, item.durationMs)
                                        dragAccum = 0f
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val label = when (item.type) {
                        com.example.domain.model.OverlayType.STICKER -> "${item.emojiOrSticker} Sticker"
                        com.example.domain.model.OverlayType.SHAPE -> item.shapeType.label
                        com.example.domain.model.OverlayType.PIP -> "PIP Media"
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun TextTrackRow(
    items: List<TextItem>,
    totalWidthDp: Dp,
    dpPerSec: Float,
    selection: SelectionTarget,
    onSelect: (String) -> Unit,
    onUpdateTiming: (String, Long, Long) -> Unit
) {
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }

    Box(
        modifier = Modifier
            .width(totalWidthDp)
            .height(30.dp)
            .background(StudioObsidian.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
    ) {
        if (items.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.TextFields, contentDescription = null, tint = AmberTrack.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Text & Captions", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        } else {
            items.forEach { item ->
                val isSelected = selection == SelectionTarget.Text(item.id)
                val offsetDp = ((item.startTimeMs / 1000f) * dpPerSec).dp
                val widthDp = ((item.durationMs / 1000f) * dpPerSec).dp.coerceAtLeast(42.dp)
                var dragAccum by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(with(density) { offsetDp.toPx() }.roundToInt(), 0) }
                        .width(widthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(AmberTrack.copy(alpha = if (isSelected) 0.45f else 0.25f))
                        .border(if (isSelected) 1.5.dp else 1.dp, AmberTrack, RoundedCornerShape(6.dp))
                        .clickable { onSelect(item.id) }
                        .pointerInput(item.id, pxPerSec) {
                            detectDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccum += dragAmount.x
                                    val deltaMs = ((dragAccum / pxPerSec) * 1000f).toLong()
                                    if (kotlin.math.abs(deltaMs) > 60L) {
                                        onUpdateTiming(item.id, item.startTimeMs + deltaMs, item.durationMs)
                                        dragAccum = 0f
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = if (item.isCaption) "CC: ${item.text}" else item.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioTrackRow(
    clips: List<AudioClip>,
    totalWidthDp: Dp,
    dpPerSec: Float,
    showWaveforms: Boolean,
    selection: SelectionTarget,
    onSelect: (String) -> Unit,
    onUpdateAudio: (AudioClip) -> Unit
) {
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }

    Box(
        modifier = Modifier
            .width(totalWidthDp)
            .height(34.dp)
            .background(StudioObsidian.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
    ) {
        if (clips.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = EmeraldTrack.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Music & Voice-Over", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        } else {
            clips.forEach { audio ->
                val isSelected = selection == SelectionTarget.Audio(audio.id)
                val offsetDp = ((audio.startTimeMs / 1000f) * dpPerSec).dp
                val widthDp = ((audio.effectiveDurationMs / 1000f) * dpPerSec).dp.coerceAtLeast(42.dp)
                var dragAccum by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(with(density) { offsetDp.toPx() }.roundToInt(), 0) }
                        .width(widthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(EmeraldTrack.copy(alpha = if (isSelected) 0.4f else 0.22f))
                        .border(if (isSelected) 1.5.dp else 1.dp, EmeraldTrack, RoundedCornerShape(6.dp))
                        .clickable { onSelect(audio.id) }
                        .pointerInput(audio.id, pxPerSec) {
                            detectDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccum += dragAmount.x
                                    val deltaMs = ((dragAccum / pxPerSec) * 1000f).toLong()
                                    if (kotlin.math.abs(deltaMs) > 60L) {
                                        onUpdateAudio(audio.copy(startTimeMs = audio.startTimeMs + deltaMs))
                                        dragAccum = 0f
                                    }
                                }
                            )
                        }
                ) {
                    if (showWaveforms && audio.waveformAmplitudes.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 4.dp)) {
                            val amps = audio.waveformAmplitudes
                            val barW = (size.width / amps.size.coerceAtLeast(1)).coerceAtLeast(2f)
                            amps.forEachIndexed { idx, amp ->
                                val h = size.height * amp.coerceIn(0.1f, 1f)
                                val x = idx * barW
                                drawLine(
                                    color = EmeraldTrack.copy(alpha = 0.7f),
                                    start = Offset(x, size.height - 2f),
                                    end = Offset(x, size.height - h),
                                    strokeWidth = max(1.5f, barW * 0.55f)
                                )
                            }
                            if (audio.fadeInMs > 0L) {
                                val fadePath = Path().apply {
                                    moveTo(0f, size.height)
                                    lineTo(size.width * 0.15f, 0f)
                                    lineTo(0f, 0f)
                                    close()
                                }
                                drawPath(fadePath, color = Color.Black.copy(alpha = 0.35f))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (audio.isVoiceOver) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = EmeraldTrack, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                        }
                        Text(
                            text = audio.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
