package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClipTransform
import com.example.domain.model.ColorAdjustments
import com.example.domain.model.FilterPresets
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.formatTimecode
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ToolSheet
import kotlin.math.roundToInt

@Composable
fun ToolSheetContainer(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 310.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = "Done", tint = CyanPrimary)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun SliderSettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = CyanPrimary,
                activeTrackColor = CyanPrimary,
                inactiveTrackColor = StudioCard
            )
        )
    }
}

@Composable
fun EditClipSheet(
    clip: VideoClip?,
    reverseProgress: Float?,
    onSplit: () -> Unit,
    onOpenSubSheet: (ToolSheet) -> Unit,
    onReverse: () -> Unit,
    onFreezeFrame: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Edit Clip", onClose = onClose) {
        if (clip == null) {
            Text("Select a clip on the timeline to edit it.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            return@ToolSheetContainer
        }

        if (reverseProgress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Reversing clip on-device (${(reverseProgress * 100).roundToInt()}%)...", color = CyanPrimary, style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { reverseProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = CyanPrimary,
                    trackColor = StudioCard
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickToolPill(Icons.Filled.ContentCut, "Split", onClick = onSplit, tag = "split_clip_button")
            QuickToolPill(Icons.Filled.Tune, "Trim", onClick = { onOpenSubSheet(ToolSheet.TRIM_PRECISION) })
            QuickToolPill(Icons.Filled.Speed, "Speed", onClick = { onOpenSubSheet(ToolSheet.SPEED) })
            QuickToolPill(Icons.Filled.Crop, "Crop/Rot", onClick = { onOpenSubSheet(ToolSheet.TRANSFORM) })
            QuickToolPill(Icons.Filled.History, if (clip.isReversed) "Un-Reverse" else "Reverse", onClick = onReverse)
            QuickToolPill(Icons.Filled.AcUnit, "Freeze", onClick = onFreezeFrame)
            QuickToolPill(Icons.Filled.ContentCopy, "Duplicate", onClick = onDuplicate)
            QuickToolPill(Icons.AutoMirrored.Filled.ArrowBack, "Move Left", onClick = onMoveLeft)
            QuickToolPill(Icons.AutoMirrored.Filled.ArrowForward, "Move Right", onClick = onMoveRight)
            QuickToolPill(Icons.Filled.DeleteOutline, "Delete", tint = CoralAccent, onClick = onDelete)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (clip.muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = null,
                    tint = if (clip.muted) CoralAccent else CyanPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text("Clip Audio", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            }
            Switch(
                checked = !clip.muted,
                onCheckedChange = { onVolumeChange(clip.volume, !it) },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = CyanPrimary)
            )
        }

        if (!clip.muted) {
            SliderSettingRow(
                label = "Clip Volume",
                valueText = "${(clip.volume * 100).roundToInt()}%",
                value = clip.volume,
                valueRange = 0f..2f,
                onValueChange = { onVolumeChange(it, false) }
            )
        }
    }
}

@Composable
fun QuickToolPill(
    icon: ImageVector,
    label: String,
    tint: Color = TextPrimary,
    tag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        color = StudioCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}

@Composable
fun TrimPrecisionSheet(
    clip: VideoClip?,
    onTrimChange: (Long, Long) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Precision Trim", onClose = onClose) {
        if (clip == null) {
            Text("Select a clip first.", color = TextSecondary)
            return@ToolSheetContainer
        }
        val maxMs = (if (clip.isImage) 30_000L else clip.sourceDurationMs).coerceAtLeast(1000L).toFloat()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("In: ${formatTimecode(clip.trimStartMs)}", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
            Text("Duration: ${formatTimecode(clip.effectiveDurationMs)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            Text("Out: ${formatTimecode(clip.trimEndMs)}", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
        }
        RangeSlider(
            value = clip.trimStartMs.toFloat()..clip.trimEndMs.toFloat().coerceAtMost(maxMs),
            onValueChange = { range ->
                val s = range.start.toLong().coerceAtLeast(0L)
                val e = range.endInclusive.toLong().coerceAtLeast(s + 200L)
                onTrimChange(s, e)
            },
            valueRange = 0f..maxMs,
            colors = SliderDefaults.colors(thumbColor = CyanPrimary, activeTrackColor = CyanPrimary)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onTrimChange((clip.trimStartMs + 100L).coerceAtMost(clip.trimEndMs - 200L), clip.trimEndMs) },
                modifier = Modifier.weight(1f)
            ) { Text("In +0.1s") }
            OutlinedButton(
                onClick = { onTrimChange(clip.trimStartMs, (clip.trimEndMs - 100L).coerceAtLeast(clip.trimStartMs + 200L)) },
                modifier = Modifier.weight(1f)
            ) { Text("Out -0.1s") }
        }
    }
}

@Composable
fun SpeedSheet(
    clip: VideoClip?,
    onSpeedChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Playback Speed", onClose = onClose) {
        if (clip == null) {
            Text("Select a clip first.", color = TextSecondary)
            return@ToolSheetContainer
        }
        val presets = listOf(0.1f, 0.25f, 0.5f, 1f, 1.5f, 2f, 5f, 10f)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { spd ->
                FilterChip(
                    selected = kotlin.math.abs(clip.speed - spd) < 0.04f,
                    onClick = { onSpeedChange(spd) },
                    label = { Text("${spd}x") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanPrimary,
                        selectedLabelColor = StudioObsidian
                    )
                )
            }
        }
        SliderSettingRow(
            label = "Custom Speed (0.1x – 10x)",
            valueText = "${"%.2f".format(clip.speed)}x",
            value = clip.speed,
            valueRange = 0.1f..10f,
            onValueChange = onSpeedChange
        )
    }
}

@Composable
fun TransformSheet(
    clip: VideoClip?,
    onTransformChange: (ClipTransform) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Transform, Crop & Rotate", onClose = onClose) {
        if (clip == null) {
            Text("Select a clip first.", color = TextSecondary)
            return@ToolSheetContainer
        }
        val t = clip.transform
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickToolPill(Icons.Filled.RotateRight, "+90°", onClick = {
                onTransformChange(t.copy(rotationDeg = (t.rotationDeg + 90f) % 360f))
            })
            QuickToolPill(Icons.Filled.Flip, "Flip H", tint = if (t.flipH) CyanPrimary else TextPrimary, onClick = {
                onTransformChange(t.copy(flipH = !t.flipH))
            })
            QuickToolPill(Icons.Filled.Flip, "Flip V", tint = if (t.flipV) CyanPrimary else TextPrimary, onClick = {
                onTransformChange(t.copy(flipV = !t.flipV))
            })
            QuickToolPill(Icons.Filled.RestartAlt, "Reset", onClick = {
                onTransformChange(ClipTransform())
            })
        }
        SliderSettingRow("Zoom / Scale", "${"%.2f".format(t.scale)}x", t.scale, 0.4f..3.0f) {
            onTransformChange(t.copy(scale = it))
        }
        SliderSettingRow("Rotation", "${t.rotationDeg.roundToInt()}°", t.rotationDeg, -180f..180f) {
            onTransformChange(t.copy(rotationDeg = it))
        }
        Text("Crop Presets", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Full" to listOf(0f, 0f, 1f, 1f),
                "Center 80%" to listOf(0.1f, 0.1f, 0.9f, 0.9f),
                "Cinema 16:9" to listOf(0f, 0.22f, 1f, 0.78f),
                "Square 1:1" to listOf(0f, 0.18f, 1f, 0.82f)
            ).forEach { (label, c) ->
                FilterChip(
                    selected = false,
                    onClick = { onTransformChange(t.copy(cropLeft = c[0], cropTop = c[1], cropRight = c[2], cropBottom = c[3])) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
fun FiltersSheet(
    clip: VideoClip?,
    onUpdateAdjustments: (ColorAdjustments, Boolean) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Filters & Color Adjustments", onClose = onClose) {
        if (clip == null) {
            Text("Select a clip on the timeline to adjust color.", color = TextSecondary)
            return@ToolSheetContainer
        }
        val adj = clip.adjustments

        Text("16 Ready-Made Presets", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPresets.all.forEach { preset ->
                val selected = adj.presetId == preset.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onUpdateAdjustments(preset.adjustments, false) }
                        .padding(4.dp)
                        .testTag("filter_preset_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(preset.accentHex))
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) CyanPrimary else StudioBorder, CircleShape)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        preset.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CyanPrimary else TextSecondary
                    )
                }
            }
        }

        SliderSettingRow("Brightness", "${(adj.brightness * 100).roundToInt()}", adj.brightness, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", brightness = it), false)
        }
        SliderSettingRow("Contrast", "${(adj.contrast * 100).roundToInt()}", adj.contrast, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", contrast = it), false)
        }
        SliderSettingRow("Saturation", "${(adj.saturation * 100).roundToInt()}", adj.saturation, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", saturation = it), false)
        }
        SliderSettingRow("Exposure", "${(adj.exposure * 100).roundToInt()}", adj.exposure, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", exposure = it), false)
        }
        SliderSettingRow("Temperature", "${(adj.temperature * 100).roundToInt()}", adj.temperature, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", temperature = it), false)
        }
        SliderSettingRow("Tint", "${(adj.tint * 100).roundToInt()}", adj.tint, -1f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", tint = it), false)
        }
        SliderSettingRow("Sharpness", "${(adj.sharpness * 100).roundToInt()}%", adj.sharpness, 0f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", sharpness = it), false)
        }
        SliderSettingRow("Vignette", "${(adj.vignette * 100).roundToInt()}%", adj.vignette, 0f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", vignette = it), false)
        }
        SliderSettingRow("Blur", "${(adj.blur * 100).roundToInt()}%", adj.blur, 0f..1f) {
            onUpdateAdjustments(adj.copy(presetId = "custom", blur = it), false)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onUpdateAdjustments(ColorAdjustments(), false) },
                modifier = Modifier.weight(1f)
            ) { Text("Reset") }
            Button(
                onClick = { onUpdateAdjustments(adj, true) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                modifier = Modifier.weight(1f)
            ) { Text("Apply to All", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun TransitionSheet(
    clip: VideoClip?,
    onUpdateTransition: (String, TransitionType, Long) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Clip Transition", onClose = onClose) {
        if (clip == null) {
            Text("Tap the transition icon between two clips to configure.", color = TextSecondary)
            return@ToolSheetContainer
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransitionType.entries.forEach { t ->
                FilterChip(
                    selected = clip.transitionOut == t,
                    onClick = { onUpdateTransition(clip.id, t, clip.transitionDurationMs) },
                    label = { Text(t.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanPrimary,
                        selectedLabelColor = StudioObsidian
                    )
                )
            }
        }
        SliderSettingRow(
            label = "Transition Duration",
            valueText = "${"%.1f".format(clip.transitionDurationMs / 1000f)}s",
            value = clip.transitionDurationMs.toFloat(),
            valueRange = 200f..2000f,
            onValueChange = { onUpdateTransition(clip.id, clip.transitionOut, it.toLong()) }
        )
    }
}
