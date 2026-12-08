package com.example.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.AspectRatioOption
import com.example.domain.model.AudioClip
import com.example.domain.model.BlendModeOption
import com.example.domain.model.ChromaKeyConfig
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import com.example.domain.model.OverlayItem
import com.example.domain.model.OverlayType
import com.example.domain.model.ShapeType
import com.example.domain.model.TextAlignment
import com.example.domain.model.TextAnimation
import com.example.domain.model.TextItem
import com.example.domain.model.VideoClip
import com.example.domain.model.formatFileSize
import com.example.domain.model.formatTimecode
import com.example.media.ExportState
import com.example.ui.theme.AmberTrack
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTrack
import com.example.ui.theme.GoldKeyframe
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VideoFontCatalog
import kotlin.math.roundToInt

private val STUDIO_COLORS = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFF00E5CC, 0xFFFF4D6D,
    0xFFF59E0B, 0xFF8B5CF6, 0xFF10B981, 0xFF38BDF8
)

private val STICKER_PACK = listOf(
    "✨", "🔥", "🎬", "💯", "❤️", "⚡", "🚀", "🎵",
    "😂", "👏", "🌟", "💥", "💎", "🎉", "👀", "🎯"
)

@Composable
fun TextEditorSheet(
    textItem: TextItem?,
    onAddNew: () -> Unit,
    onUpdate: (TextItem) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Text & Title Designer", onClose = onClose) {
        if (textItem == null) {
            Button(
                onClick = onAddNew,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                modifier = Modifier.fillMaxWidth().testTag("add_text_title_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Title at Playhead", fontWeight = FontWeight.Bold)
            }
            return@ToolSheetContainer
        }

        OutlinedTextField(
            value = textItem.text,
            onValueChange = { onUpdate(textItem.copy(text = it)) },
            label = { Text("Title / Caption Text") },
            modifier = Modifier
                .fillMaxWidth()
                .blocksEditorShortcuts()
                .testTag("text_editor_input")
        )

        Text("Font Style", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoFontCatalog.fonts.forEach { fontOpt ->
                FilterChip(
                    selected = textItem.fontId == fontOpt.id,
                    onClick = { onUpdate(textItem.copy(fontId = fontOpt.id)) },
                    label = {
                        Text(fontOpt.label, fontFamily = fontOpt.composeFamily)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanPrimary,
                        selectedLabelColor = StudioObsidian
                    )
                )
            }
        }

        Text("Text Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        ColorSwatchRow(selectedHex = textItem.colorHex) { hex ->
            onUpdate(textItem.copy(colorHex = hex))
        }

        Text("Background Pill", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        ColorSwatchRow(selectedHex = textItem.backgroundColorHex) { hex ->
            onUpdate(textItem.copy(backgroundColorHex = hex, backgroundAlpha = if (textItem.backgroundAlpha < 0.1f) 0.7f else textItem.backgroundAlpha))
        }
        SliderSettingRow("Background Opacity", "${(textItem.backgroundAlpha * 100).roundToInt()}%", textItem.backgroundAlpha, 0f..1f) {
            onUpdate(textItem.copy(backgroundAlpha = it))
        }

        SliderSettingRow("Font Size", "${textItem.fontSizeSp.roundToInt()}sp", textItem.fontSizeSp, 14f..72f) {
            onUpdate(textItem.copy(fontSizeSp = it))
        }
        SliderSettingRow("Outline Width", "${textItem.outlineWidth.roundToInt()}px", textItem.outlineWidth, 0f..8f) {
            onUpdate(textItem.copy(outlineWidth = it))
        }
        SliderSettingRow("Duration", "${"%.1f".format(textItem.durationMs / 1000f)}s", textItem.durationMs.toFloat(), 500f..15000f) {
            onUpdate(textItem.copy(durationMs = it.toLong()))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Drop Shadow", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Switch(
                checked = textItem.shadowEnabled,
                onCheckedChange = { onUpdate(textItem.copy(shadowEnabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = CyanPrimary)
            )
        }

        Text("Alignment", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextAlignment.entries.forEach { align ->
                FilterChip(
                    selected = textItem.alignment == align,
                    onClick = { onUpdate(textItem.copy(alignment = align)) },
                    label = { Text(align.label) }
                )
            }
        }

        Text("Animation", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextAnimation.entries.forEach { anim ->
                FilterChip(
                    selected = textItem.animation == anim,
                    onClick = { onUpdate(textItem.copy(animation = anim)) },
                    label = { Text(anim.label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmberTrack, selectedLabelColor = StudioObsidian)
                )
            }
        }

        OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CoralAccent)
            Spacer(Modifier.width(6.dp))
            Text("Delete Title", color = CoralAccent)
        }
    }
}

@Composable
fun OverlayPickerSheet(
    onPickPipMedia: () -> Unit,
    onAddSticker: (String) -> Unit,
    onAddShape: (ShapeType) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Overlays, PIP, Stickers & Shapes", onClose = onClose) {
        Button(
            onClick = onPickPipMedia,
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
            modifier = Modifier.fillMaxWidth().testTag("pick_pip_button")
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add Picture-in-Picture (Photo / Video)", fontWeight = FontWeight.Bold)
        }

        Text("Stickers & Emoji", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            STICKER_PACK.forEach { emoji ->
                Surface(
                    color = StudioCard,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAddSticker(emoji) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(emoji, fontSize = 22.sp)
                    }
                }
            }
        }

        Text("Vector Shapes", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShapeType.entries.forEach { shape ->
                FilterChip(
                    selected = false,
                    onClick = { onAddShape(shape) },
                    label = { Text(shape.label) }
                )
            }
        }
    }
}

@Composable
fun OverlayEditSheet(
    item: OverlayItem?,
    onUpdate: (OverlayItem) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Edit Overlay & Blend", onClose = onClose) {
        if (item == null) {
            Text("Select an overlay item on the timeline.", color = TextSecondary)
            return@ToolSheetContainer
        }
        SliderSettingRow("Opacity", "${(item.opacity * 100).roundToInt()}%", item.opacity, 0.05f..1f) {
            onUpdate(item.copy(opacity = it))
        }
        SliderSettingRow("Scale", "${"%.2f".format(item.scale)}x", item.scale, 0.25f..3f) {
            onUpdate(item.copy(scale = it))
        }
        SliderSettingRow("Rotation", "${item.rotationDeg.roundToInt()}°", item.rotationDeg, -180f..180f) {
            onUpdate(item.copy(rotationDeg = it))
        }
        SliderSettingRow("Duration", "${"%.1f".format(item.durationMs / 1000f)}s", item.durationMs.toFloat(), 500f..15000f) {
            onUpdate(item.copy(durationMs = it.toLong()))
        }

        Text("Blend Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BlendModeOption.entries.forEach { bm ->
                FilterChip(
                    selected = item.blendMode == bm,
                    onClick = { onUpdate(item.copy(blendMode = bm)) },
                    label = { Text(bm.label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = StudioObsidian)
                )
            }
        }

        if (item.type == OverlayType.SHAPE) {
            Text("Shape Fill Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchRow(selectedHex = item.fillColorHex) { hex ->
                onUpdate(item.copy(fillColorHex = hex))
            }
        }

        OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CoralAccent)
            Spacer(Modifier.width(6.dp))
            Text("Delete Overlay", color = CoralAccent)
        }
    }
}

@Composable
fun AudioMixSheet(
    masterVolume: Float,
    selectedAudio: AudioClip?,
    onImportAudio: () -> Unit,
    onExtractAudio: () -> Unit,
    onOpenVoiceOver: () -> Unit,
    onMasterVolume: (Float) -> Unit,
    onUpdateAudio: (AudioClip) -> Unit,
    onDeleteAudio: () -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Audio & Volume Mixing", onClose = onClose) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickToolPill(Icons.Filled.LibraryMusic, "Add Music", onClick = onImportAudio, tag = "import_audio_button")
            QuickToolPill(Icons.Filled.AudioFile, "Extract Audio", onClick = onExtractAudio, tag = "extract_audio_button")
            QuickToolPill(Icons.Filled.Mic, "Voice-Over", onClick = onOpenVoiceOver, tag = "open_voiceover_button")
        }

        SliderSettingRow("Master Output Volume", "${(masterVolume * 100).roundToInt()}%", masterVolume, 0f..1.5f, onMasterVolume)

        if (selectedAudio != null) {
            Text("Selected Track: ${selectedAudio.title}", style = MaterialTheme.typography.titleSmall, color = EmeraldTrack)
            SliderSettingRow("Track Volume", "${(selectedAudio.volume * 100).roundToInt()}%", selectedAudio.volume, 0f..2f) {
                onUpdateAudio(selectedAudio.copy(volume = it))
            }
            SliderSettingRow("Fade In", "${"%.1f".format(selectedAudio.fadeInMs / 1000f)}s", selectedAudio.fadeInMs.toFloat(), 0f..5000f) {
                onUpdateAudio(selectedAudio.copy(fadeInMs = it.toLong()))
            }
            SliderSettingRow("Fade Out", "${"%.1f".format(selectedAudio.fadeOutMs / 1000f)}s", selectedAudio.fadeOutMs.toFloat(), 0f..5000f) {
                onUpdateAudio(selectedAudio.copy(fadeOutMs = it.toLong()))
            }
            OutlinedButton(onClick = onDeleteAudio, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CoralAccent)
                Spacer(Modifier.width(6.dp))
                Text("Remove Audio Track", color = CoralAccent)
            }
        }
    }
}

@Composable
fun VoiceOverSheet(
    isRecording: Boolean,
    amplitude: Float,
    durationMs: Long,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var micDenied by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            micDenied = false
            onStartRecording()
        } else {
            micDenied = true
        }
    }

    ToolSheetContainer(title = "Voice-Over Studio", onClose = onClose) {
        if (micDenied) {
            Text("Microphone permission is needed to record voice-overs.", color = CoralAccent, style = MaterialTheme.typography.bodySmall)
        }

        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, if (isRecording) CoralAccent else StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isRecording) "Recording • ${formatTimecode(durationMs)}" else "Tap below to record at playhead",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isRecording) CoralAccent else TextSecondary
                )
                Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
                    val bars = 28
                    val barW = size.width / bars
                    for (i in 0 until bars) {
                        val h = if (isRecording) {
                            size.height * (0.15f + amplitude * 0.85f * (((i * 7) % 10) / 10f))
                        } else size.height * 0.12f
                        drawLine(
                            color = if (isRecording) CoralAccent else EmeraldTrack.copy(alpha = 0.4f),
                            start = Offset(i * barW + barW / 2f, (size.height - h) / 2f),
                            end = Offset(i * barW + barW / 2f, (size.height + h) / 2f),
                            strokeWidth = barW * 0.5f
                        )
                    }
                }
                Button(
                    onClick = {
                        if (isRecording) {
                            onStopRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartRecording() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) CoralAccent else CyanPrimary,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier.height(48.dp).testTag("voice_record_toggle_button")
                ) {
                    Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRecording) "Stop & Add to Track" else "Record Voice-Over", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun KeyframesSheet(
    clip: VideoClip?,
    overlay: OverlayItem?,
    textItem: TextItem?,
    playheadMs: Long,
    onAddOrUpdateKeyframe: (Float?, Float?, Float?, Float?, Float?) -> Unit,
    onRemoveKeyframe: (String) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Keyframe Animation", onClose = onClose) {
        val keyframes = overlay?.keyframes ?: textItem?.keyframes ?: clip?.keyframes
        if (keyframes == null) {
            Text("Select a Video Clip, Overlay, or Text item first.", color = TextSecondary)
            return@ToolSheetContainer
        }

        Button(
            onClick = { onAddOrUpdateKeyframe(null, null, null, null, null) },
            colors = ButtonDefaults.buttonColors(containerColor = GoldKeyframe, contentColor = StudioObsidian),
            modifier = Modifier.fillMaxWidth().testTag("add_keyframe_button")
        ) {
            Icon(Icons.Filled.Diamond, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add Keyframe at ${formatTimecode(playheadMs)}", fontWeight = FontWeight.Bold)
        }

        if (keyframes.isNotEmpty()) {
            Text("Active Keyframes (${keyframes.size})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keyframes.forEach { kf ->
                    FilterChip(
                        selected = true,
                        onClick = { onRemoveKeyframe(kf.id) },
                        label = { Text("${formatTimecode(kf.timeOffsetMs)} ✕") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldKeyframe.copy(alpha = 0.25f),
                            selectedLabelColor = GoldKeyframe
                        )
                    )
                }
            }
        }

        val curPosX = overlay?.posX ?: textItem?.posX ?: (0.5f + (clip?.transform?.panX ?: 0f) * 0.5f)
        val curPosY = overlay?.posY ?: textItem?.posY ?: (0.5f + (clip?.transform?.panY ?: 0f) * 0.5f)
        val curScale = overlay?.scale ?: textItem?.scale ?: (clip?.transform?.scale ?: 1f)
        val curRot = overlay?.rotationDeg ?: textItem?.rotationDeg ?: (clip?.transform?.rotationDeg ?: 0f)

        SliderSettingRow("Position X", "${(curPosX * 100).roundToInt()}%", curPosX, 0.05f..0.95f) {
            onAddOrUpdateKeyframe(it, null, null, null, null)
        }
        SliderSettingRow("Position Y", "${(curPosY * 100).roundToInt()}%", curPosY, 0.05f..0.95f) {
            onAddOrUpdateKeyframe(null, it, null, null, null)
        }
        SliderSettingRow("Scale", "${"%.2f".format(curScale)}x", curScale, 0.25f..3f) {
            onAddOrUpdateKeyframe(null, null, it, null, null)
        }
        SliderSettingRow("Rotation", "${curRot.roundToInt()}°", curRot, -180f..180f) {
            onAddOrUpdateKeyframe(null, null, null, it, null)
        }
    }
}

@Composable
fun ChromaKeySheet(
    clip: VideoClip?,
    overlay: OverlayItem?,
    onUpdate: (ChromaKeyConfig, Float) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Chroma Key & Background Blur", onClose = onClose) {
        val chroma = overlay?.chromaKey ?: clip?.chromaKey
        val bgBlur = clip?.backgroundBlur ?: 0f
        if (chroma == null) {
            Text("Select a Video, Photo, or PIP Overlay first.", color = TextSecondary)
            return@ToolSheetContainer
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Enable Chroma Key (Green Screen)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Switch(
                checked = chroma.enabled,
                onCheckedChange = { onUpdate(chroma.copy(enabled = it), bgBlur) },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = CyanPrimary)
            )
        }

        if (chroma.enabled) {
            Text("Key Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0xFF00FF00, 0xFF0000FF, 0xFF00FFFF, 0xFFFFFFFF).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (chroma.targetColorHex == hex) 2.5.dp else 1.dp, CyanPrimary, CircleShape)
                            .clickable { onUpdate(chroma.copy(targetColorHex = hex), bgBlur) }
                    )
                }
            }
            SliderSettingRow("Color Tolerance", "${(chroma.tolerance * 100).roundToInt()}%", chroma.tolerance, 0.05f..0.85f) {
                onUpdate(chroma.copy(tolerance = it), bgBlur)
            }
            SliderSettingRow("Edge Feather", "${(chroma.feather * 100).roundToInt()}%", chroma.feather, 0.01f..0.4f) {
                onUpdate(chroma.copy(feather = it), bgBlur)
            }
        }

        if (clip != null) {
            SliderSettingRow("Canvas Background Blur", "${(bgBlur * 100).roundToInt()}%", bgBlur, 0f..1f) {
                onUpdate(chroma, it)
            }
        }
    }
}

@Composable
fun AutoCaptionsSheet(
    project: ClipForgeProject,
    playheadMs: Long,
    speechSupported: Boolean,
    onAddCaption: (String, Long, Long) -> Unit,
    onUpdateCaption: (TextItem) -> Unit,
    onDeleteCaption: (TextItem) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }
    var livePartial by remember { mutableStateOf("") }
    var manualCaption by remember { mutableStateOf("") }
    var speechError by remember { mutableStateOf<String?>(null) }

    val recognizer = remember(speechSupported) {
        if (speechSupported) runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull() else null
    }

    DisposableEffect(recognizer) {
        onDispose { runCatching { recognizer?.destroy() } }
    }

    fun startSpeechListen() {
        val sr = recognizer ?: return
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true; speechError = null }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                speechError = "Speech service returned code $error. You can type captions manually below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    onAddCaption(text, playheadMs, 3000L)
                }
                livePartial = ""
            }
            override fun onPartialResults(partialResults: Bundle?) {
                livePartial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startSpeechListen() else speechError = "Microphone permission denied."
    }

    ToolSheetContainer(title = "Auto Captions", onClose = onClose) {
        if (!speechSupported) {
            Surface(
                color = StudioCard,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberTrack.copy(alpha = 0.5f))
            ) {
                Text(
                    text = stringResource(R.string.speech_unavailable_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberTrack,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else {
            Button(
                onClick = {
                    if (isListening) {
                        recognizer?.stopListening()
                        isListening = false
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) startSpeechListen() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) CoralAccent else CyanPrimary,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.ClosedCaption, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isListening) "Listening... Tap to Stop" else "Dictate Timed Caption (Speech Recognition)", fontWeight = FontWeight.Bold)
            }
            if (livePartial.isNotBlank()) {
                Text("Heard: \"$livePartial\"", style = MaterialTheme.typography.bodySmall, color = CyanPrimary)
            }
        }

        speechError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = CoralAccent)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualCaption,
                onValueChange = { manualCaption = it },
                label = { Text("Add caption at ${formatTimecode(playheadMs)}") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .blocksEditorShortcuts()
                    .testTag("manual_caption_input")
            )
            Button(
                onClick = {
                    if (manualCaption.isNotBlank()) {
                        onAddCaption(manualCaption.trim(), playheadMs, 2800L)
                        manualCaption = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian)
            ) {
                Text("Add")
            }
        }

        val captions = project.textItems.filter { it.isCaption }
        if (captions.isNotEmpty()) {
            Text("Captions (${captions.size})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            captions.forEach { cap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioCard, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(formatTimecode(cap.startTimeMs), style = MaterialTheme.typography.labelSmall, color = AmberTrack)
                        OutlinedTextField(
                            value = cap.text,
                            onValueChange = { onUpdateCaption(cap.copy(text = it)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .blocksEditorShortcuts()
                        )
                    }
                    IconButton(onClick = { onDeleteCaption(cap) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete caption", tint = CoralAccent)
                    }
                }
            }
        }
    }
}

@Composable
fun AspectRatioSheet(
    current: AspectRatioOption,
    onSelect: (AspectRatioOption) -> Unit,
    onClose: () -> Unit
) {
    ToolSheetContainer(title = "Canvas Aspect Ratio", onClose = onClose) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioOption.entries.forEach { ratio ->
                FilterChip(
                    selected = current == ratio,
                    onClick = { onSelect(ratio) },
                    label = { Text(ratio.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanPrimary,
                        selectedLabelColor = StudioObsidian
                    )
                )
            }
        }
    }
}

@Composable
fun ExportSheet(
    project: ClipForgeProject,
    exportState: ExportState,
    onUpdateConfig: (ExportResolution, Int, ExportQuality) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    ToolSheetContainer(title = "Export MP4 (Zero Watermark)", onClose = onClose) {
        when (exportState) {
            is ExportState.Idle -> {
                Text("Resolution", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportResolution.entries.forEach { res ->
                        FilterChip(
                            selected = project.exportResolution == res,
                            onClick = { onUpdateConfig(res, project.exportFps, project.exportQuality) },
                            label = { Text(res.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = StudioObsidian)
                        )
                    }
                }

                Text("Frame Rate (FPS)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        FilterChip(
                            selected = project.exportFps == fps,
                            onClick = { onUpdateConfig(project.exportResolution, fps, project.exportQuality) },
                            label = { Text("$fps FPS") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = StudioObsidian)
                        )
                    }
                }

                Text("Quality", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportQuality.entries.forEach { q ->
                        FilterChip(
                            selected = project.exportQuality == q,
                            onClick = { onUpdateConfig(project.exportResolution, project.exportFps, q) },
                            label = { Text(q.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = StudioObsidian)
                        )
                    }
                }

                val estBytes = ((project.totalDurationMs() / 1000.0) * (project.exportQuality.bitrateMbps * 125_000.0)).toLong()
                Text(
                    text = "Estimated size: ~${formatFileSize(estBytes)} • Saved to Movies/ClipForge",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Button(
                    onClick = onStartExport,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Export MP4 to Device Gallery", fontWeight = FontWeight.Bold)
                }
            }
            is ExportState.Exporting -> {
                Text("Rendering on-device MP4... ${exportState.progressPercent}%", style = MaterialTheme.typography.titleSmall, color = CyanPrimary)
                LinearProgressIndicator(
                    progress = { exportState.progressPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = CyanPrimary,
                    trackColor = StudioCard
                )
                OutlinedButton(onClick = onCancelExport, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel Export", color = CoralAccent)
                }
            }
            is ExportState.Completed -> {
                Surface(
                    color = SuccessGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Export Complete! Saved to Gallery", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                        Text(
                            text = "Size: ${formatFileSize(exportState.fileSizeBytes)} • Movies/ClipForge",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(exportState.shareUri, "video/mp4")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, exportState.shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share ClipForge MP4")) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
                OutlinedButton(onClick = onResetExport, modifier = Modifier.fillMaxWidth()) {
                    Text("Export Another Version")
                }
            }
            is ExportState.Failed -> {
                Text("Export Error: ${exportState.message}", style = MaterialTheme.typography.bodySmall, color = CoralAccent)
                Button(
                    onClick = onResetExport,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back to Export Settings")
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(selectedHex: Long, onSelect: (Long) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        STUDIO_COLORS.forEach { hex ->
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(
                        width = if (selectedHex == hex) 2.5.dp else 1.dp,
                        color = if (selectedHex == hex) CyanPrimary else StudioBorder,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}
