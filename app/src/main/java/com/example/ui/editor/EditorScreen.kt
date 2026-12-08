package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.formatTimecode
import com.example.ui.theme.AmberTrack
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.SelectionTarget
import com.example.ui.viewmodel.ToolSheet

@Composable
fun EditorScreen(
    projectId: String,
    viewModel: EditorViewModel,
    showWaveforms: Boolean,
    onBack: () -> Unit
) {
    LaunchedEffect(projectId) {
        viewModel.loadProject(projectId)
    }

    val project by viewModel.project.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val dpPerSec by viewModel.timelineDpPerSec.collectAsStateWithLifecycle()
    val snapEnabled by viewModel.snapEnabled.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val reverseProgress by viewModel.reverseProgress.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val largeFileWarning by viewModel.largeFileWarning.collectAsStateWithLifecycle()
    val showOnboarding by viewModel.showOnboardingTour.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val voiceDurationMs by viewModel.voiceDurationMs.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatusText.collectAsStateWithLifecycle()

    var transitionTargetClipId by remember { mutableStateOf<String?>(null) }
    var showAddMediaMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = activeSheet != ToolSheet.NONE) {
        viewModel.closeToolSheet()
    }

    // Android Photo Picker (Multiple Video & Image) - zero storage permissions
    val visualPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importVisualClips(uris)
    }

    val pipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importPipOverlay(it) }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importAudioTrack(it) }
    }

    val shortcutState = remember { KeyboardShortcutState() }

    CompositionLocalProvider(LocalKeyboardShortcutState provides shortcutState) {
        Scaffold(
            containerColor = StudioObsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier = Modifier
                .fillMaxSize()
                .testTag("editor_root")
                .focusable()
                .onPreviewKeyEvent { event ->
                    KeyboardShortcutManager.handleComposeKeyEvent(
                        event = event,
                        isTextInputFocused = shortcutState.isTextInputFocused
                    ) { action ->
                        when (action) {
                            ShortcutAction.PLAY_PAUSE -> viewModel.togglePlayPause()
                            ShortcutAction.SPLIT -> viewModel.splitSelectedAtPlayhead()
                            ShortcutAction.DELETE -> viewModel.deleteSelected()
                            ShortcutAction.UNDO -> viewModel.undo()
                            ShortcutAction.REDO -> viewModel.redo()
                            ShortcutAction.STEP_BACK -> viewModel.stepPlayhead(-100L)
                            ShortcutAction.STEP_FORWARD -> viewModel.stepPlayhead(100L)
                            ShortcutAction.DUPLICATE -> viewModel.duplicateSelected()
                        }
                    }
                }
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // 1. Top Studio Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = {
                        viewModel.saveImmediately()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to projects", tint = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${project.aspectRatio.label} • $saveStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { viewModel.undo() }, enabled = canUndo, modifier = Modifier.testTag("undo_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) TextPrimary else TextMuted
                        )
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = canRedo, modifier = Modifier.testTag("redo_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) TextPrimary else TextMuted
                        )
                    }
                    IconButton(onClick = { viewModel.showOnboardingTour() }) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Editor tips", tint = TextSecondary)
                    }
                    Button(
                        onClick = { viewModel.openToolSheet(ToolSheet.EXPORT) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp).testTag("export_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Large file memory-safety warning banner
            if (largeFileWarning != null) {
                Surface(
                    color = WarningAmber.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(largeFileWarning.orEmpty(), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                        Text(
                            "Dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            modifier = Modifier.clickable { viewModel.dismissLargeFileWarning() }.padding(start = 8.dp)
                        )
                    }
                }
            }

            // 2. Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                PreviewCanvas(
                    project = project,
                    playheadMs = playheadMs,
                    isPlaying = isPlaying,
                    onTickPlayhead = { viewModel.setPlayheadMs(it) },
                    onPausePlayback = { viewModel.pausePlayback() },
                    onDragSelectedElement = { dx, dy -> viewModel.dragActiveCanvasElement(dx, dy) },
                    modifier = Modifier.fillMaxSize()
                )

                if (project.mainClips.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                visualPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                            modifier = Modifier.height(48.dp).testTag("empty_import_media_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import Video / Photo", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.addStudioCardClip("Studio Intro", 0xFF0F2027.toInt(), 0xFF2C5364.toInt())
                            },
                            modifier = Modifier.height(48.dp).testTag("create_studio_card_button")
                        ) {
                            Text("Title Card")
                        }
                    }
                }

                if (isBusy) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = CyanPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Processing...", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }

            // 3. Transport Playback & Quick Action Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = formatTimecode(playheadMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary
                    )
                    Text(
                        text = "/ ${formatTimecode(project.totalDurationMs())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.stepPlayhead(-100L) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.FastRewind, contentDescription = "Step back 0.1s", tint = TextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CyanPrimary)
                            .clickable { viewModel.togglePlayPause() }
                            .testTag("play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = StudioObsidian
                        )
                    }
                    IconButton(onClick = { viewModel.stepPlayhead(100L) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.FastForward, contentDescription = "Step forward 0.1s", tint = TextSecondary)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.splitSelectedAtPlayhead() },
                        modifier = Modifier.size(40.dp).testTag("quick_split_button")
                    ) {
                        Icon(Icons.Filled.ContentCut, contentDescription = "Split at playhead", tint = TextPrimary)
                    }
                    Box {
                        IconButton(
                            onClick = { showAddMediaMenu = true },
                            modifier = Modifier.size(40.dp).testTag("add_media_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add media", tint = CyanPrimary)
                        }
                        DropdownMenu(
                            expanded = showAddMediaMenu,
                            onDismissRequest = { showAddMediaMenu = false },
                            containerColor = StudioSurfaceElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("Import Videos / Photos") },
                                leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                                onClick = {
                                    showAddMediaMenu = false
                                    visualPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import Music / Audio") },
                                leadingIcon = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
                                onClick = {
                                    showAddMediaMenu = false
                                    audioPickerLauncher.launch(arrayOf("audio/*"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add Studio Color Card") },
                                leadingIcon = { Icon(Icons.Filled.ColorLens, contentDescription = null) },
                                onClick = {
                                    showAddMediaMenu = false
                                    viewModel.addStudioCardClip("Title Card", 0xFF1A1C2C.toInt(), 0xFF4A1942.toInt())
                                }
                            )
                        }
                    }
                }
            }

            // 4. Multi-Track Timeline
            MultiTrackTimeline(
                project = project,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                dpPerSec = dpPerSec,
                snapEnabled = snapEnabled,
                showWaveforms = showWaveforms,
                selection = selection,
                onSeekMs = {
                    viewModel.pausePlayback()
                    viewModel.setPlayheadMs(it)
                },
                onZoomChange = { viewModel.setTimelineZoom(it) },
                onToggleSnap = { viewModel.toggleSnap() },
                onSelect = { target ->
                    viewModel.selectTarget(target)
                    when (target) {
                        is SelectionTarget.Text -> if (activeSheet == ToolSheet.NONE) viewModel.openToolSheet(ToolSheet.TEXT_EDITOR)
                        is SelectionTarget.Overlay -> if (activeSheet == ToolSheet.NONE) viewModel.openToolSheet(ToolSheet.OVERLAY_EDIT)
                        else -> Unit
                    }
                },
                onOpenTransition = { clipId ->
                    transitionTargetClipId = clipId
                    viewModel.openToolSheet(ToolSheet.TRANSITION)
                },
                onTrimMainClip = { clipId, s, e -> viewModel.trimMainClip(clipId, s, e) },
                onUpdateOverlayTiming = { id, s, d -> viewModel.updateOverlayTiming(id, s, d) },
                onUpdateTextTiming = { id, s, d -> viewModel.updateTextTiming(id, s, d) },
                onUpdateAudioClip = { viewModel.updateAudioClip(it) },
                onAddVisualClip = {
                    visualPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                modifier = Modifier.height(216.dp)
            )

            // 5. Active Tool Panel Sheet (slides cleanly over bottom area)
            AnimatedVisibility(
                visible = activeSheet != ToolSheet.NONE,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                val selMain = viewModel.selectedMainClip()
                val selOverlay = viewModel.selectedOverlayItem()
                val selText = viewModel.selectedTextItem()
                val selAudio = viewModel.selectedAudioClip()

                when (activeSheet) {
                    ToolSheet.EDIT_CLIP -> EditClipSheet(
                        clip = selMain,
                        reverseProgress = reverseProgress,
                        onSplit = { viewModel.splitSelectedAtPlayhead() },
                        onOpenSubSheet = { viewModel.openToolSheet(it) },
                        onReverse = { viewModel.reverseSelectedClip() },
                        onFreezeFrame = { viewModel.freezeFrameAtPlayhead() },
                        onDuplicate = { viewModel.duplicateSelected() },
                        onMoveLeft = { selMain?.let { viewModel.moveMainClip(it.id, -1) } },
                        onMoveRight = { selMain?.let { viewModel.moveMainClip(it.id, 1) } },
                        onVolumeChange = { vol, muted -> viewModel.updateSelectedMainVolume(vol, muted) },
                        onDelete = { viewModel.deleteSelected() },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.TRIM_PRECISION -> TrimPrecisionSheet(
                        clip = selMain,
                        onTrimChange = { s, e -> selMain?.let { viewModel.trimMainClip(it.id, s, e) } },
                        onClose = { viewModel.openToolSheet(ToolSheet.EDIT_CLIP) }
                    )
                    ToolSheet.SPEED -> SpeedSheet(
                        clip = selMain,
                        onSpeedChange = { viewModel.updateSelectedClipSpeed(it) },
                        onClose = { viewModel.openToolSheet(ToolSheet.EDIT_CLIP) }
                    )
                    ToolSheet.TRANSFORM -> TransformSheet(
                        clip = selMain,
                        onTransformChange = { viewModel.updateSelectedTransform(it) },
                        onClose = { viewModel.openToolSheet(ToolSheet.EDIT_CLIP) }
                    )
                    ToolSheet.FILTERS -> FiltersSheet(
                        clip = selMain,
                        onUpdateAdjustments = { adj, all -> viewModel.updateSelectedAdjustments(adj, all) },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.TRANSITION -> {
                        val tClip = project.mainClips.firstOrNull { it.id == transitionTargetClipId } ?: selMain
                        TransitionSheet(
                            clip = tClip,
                            onUpdateTransition = { id, type, dur -> viewModel.updateTransition(id, type, dur) },
                            onClose = { viewModel.closeToolSheet() }
                        )
                    }
                    ToolSheet.TEXT_EDITOR -> TextEditorSheet(
                        textItem = selText,
                        onAddNew = { viewModel.addDefaultText() },
                        onUpdate = { viewModel.updateTextItem(it) },
                        onDelete = { viewModel.deleteSelected() },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.OVERLAY_PICKER -> OverlayPickerSheet(
                        onPickPipMedia = {
                            pipPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onAddSticker = { viewModel.addStickerOverlay(it) },
                        onAddShape = { viewModel.addShapeOverlay(it) },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.OVERLAY_EDIT -> OverlayEditSheet(
                        item = selOverlay,
                        onUpdate = { viewModel.updateOverlayItem(it) },
                        onDelete = { viewModel.deleteSelected() },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.AUDIO_MIX -> AudioMixSheet(
                        masterVolume = project.masterVolume,
                        selectedAudio = selAudio,
                        onImportAudio = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        onExtractAudio = { viewModel.extractAudioFromSelectedClip() },
                        onOpenVoiceOver = { viewModel.openToolSheet(ToolSheet.VOICE_OVER) },
                        onMasterVolume = { viewModel.updateMasterVolume(it) },
                        onUpdateAudio = { viewModel.updateAudioClip(it) },
                        onDeleteAudio = { viewModel.deleteSelected() },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.VOICE_OVER -> VoiceOverSheet(
                        isRecording = isRecordingVoice,
                        amplitude = voiceAmplitude,
                        durationMs = voiceDurationMs,
                        onStartRecording = { viewModel.startVoiceOverRecording() },
                        onStopRecording = { viewModel.stopVoiceOverRecording() },
                        onClose = {
                            if (isRecordingVoice) viewModel.cancelVoiceOverRecording()
                            viewModel.closeToolSheet()
                        }
                    )
                    ToolSheet.KEYFRAMES -> KeyframesSheet(
                        clip = selMain,
                        overlay = selOverlay,
                        textItem = selText,
                        playheadMs = playheadMs,
                        onAddOrUpdateKeyframe = { px, py, sc, rot, op ->
                            viewModel.addOrUpdateKeyframeAtPlayhead(px, py, sc, rot, op)
                        },
                        onRemoveKeyframe = { viewModel.removeKeyframe(it) },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.CHROMA_KEY -> ChromaKeySheet(
                        clip = selMain,
                        overlay = selOverlay,
                        onUpdate = { chroma, blur -> viewModel.updateChromaKeyAndBlur(chroma, blur) },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.AUTO_CAPTIONS -> AutoCaptionsSheet(
                        project = project,
                        playheadMs = playheadMs,
                        speechSupported = viewModel.isSpeechRecognitionSupported,
                        onAddCaption = { text, start, dur -> viewModel.addCaptionLine(text, start, dur) },
                        onUpdateCaption = { viewModel.updateTextItem(it) },
                        onDeleteCaption = { cap ->
                            viewModel.selectTarget(SelectionTarget.Text(cap.id))
                            viewModel.deleteSelected()
                        },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.ASPECT_RATIO -> AspectRatioSheet(
                        current = project.aspectRatio,
                        onSelect = { viewModel.updateAspectRatio(it) },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.EXPORT -> ExportSheet(
                        project = project,
                        exportState = exportState,
                        onUpdateConfig = { res, fps, q -> viewModel.updateExportConfig(res, fps, q) },
                        onStartExport = { viewModel.startExport() },
                        onCancelExport = { viewModel.cancelExport() },
                        onResetExport = { viewModel.resetExportState() },
                        onClose = { viewModel.closeToolSheet() }
                    )
                    ToolSheet.NONE -> Unit
                }
            }

            // 6. Bottom Scrollable Studio Toolbar (CapCut-style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .border(1.dp, StudioBorder)
                    .navigationBarsPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BottomToolButton(Icons.Filled.ContentCut, "Edit", activeSheet == ToolSheet.EDIT_CLIP, "tool_edit") {
                    viewModel.openToolSheet(ToolSheet.EDIT_CLIP)
                }
                BottomToolButton(Icons.Filled.MusicNote, "Audio", activeSheet == ToolSheet.AUDIO_MIX, "tool_audio") {
                    viewModel.openToolSheet(ToolSheet.AUDIO_MIX)
                }
                BottomToolButton(Icons.Filled.TextFields, "Text", activeSheet == ToolSheet.TEXT_EDITOR, "tool_text") {
                    if (viewModel.selectedTextItem() == null) viewModel.addDefaultText()
                    else viewModel.openToolSheet(ToolSheet.TEXT_EDITOR)
                }
                BottomToolButton(Icons.Filled.Layers, "Overlays", activeSheet == ToolSheet.OVERLAY_PICKER, "tool_overlays") {
                    viewModel.openToolSheet(ToolSheet.OVERLAY_PICKER)
                }
                BottomToolButton(Icons.Filled.Tune, "Filters", activeSheet == ToolSheet.FILTERS, "tool_filters") {
                    viewModel.openToolSheet(ToolSheet.FILTERS)
                }
                BottomToolButton(Icons.Filled.Diamond, "Keyframes", activeSheet == ToolSheet.KEYFRAMES, "tool_keyframes") {
                    viewModel.openToolSheet(ToolSheet.KEYFRAMES)
                }
                BottomToolButton(Icons.Filled.AutoFixHigh, "Chroma", activeSheet == ToolSheet.CHROMA_KEY, "tool_chroma") {
                    viewModel.openToolSheet(ToolSheet.CHROMA_KEY)
                }
                BottomToolButton(Icons.Filled.ClosedCaption, "Captions", activeSheet == ToolSheet.AUTO_CAPTIONS, "tool_captions") {
                    viewModel.openToolSheet(ToolSheet.AUTO_CAPTIONS)
                }
                BottomToolButton(Icons.Filled.AspectRatio, "Ratio", activeSheet == ToolSheet.ASPECT_RATIO, "tool_ratio") {
                    viewModel.openToolSheet(ToolSheet.ASPECT_RATIO)
                }
                BottomToolButton(Icons.Filled.Mic, "Voiceover", activeSheet == ToolSheet.VOICE_OVER, "tool_voiceover") {
                    viewModel.openToolSheet(ToolSheet.VOICE_OVER)
                }
            }
        }
    }
    }

    // First-Launch Onboarding Hint Dialog
    if (showOnboarding) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissOnboardingTour() },
            containerColor = StudioSurfaceElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanPrimary)
                    Text("Welcome to ClipForge", color = TextPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Top Stage: Pinch or drag titles, stickers, and clips right on the preview.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• 4-Track Timeline: Trim clip handles, pinch-to-zoom, and tap diamond icons for transitions.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• Bottom Studio Bar: Scroll tools for Speed (0.1x–10x), 16 Filters, Keyframes, Chroma Key, Voice-Over, and Captions.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• 100% On-Device: Zero uploads, zero watermarks. Export MP4 directly to your Gallery.", style = MaterialTheme.typography.bodySmall, color = AmberTrack)
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissOnboardingTour() },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = StudioObsidian),
                    modifier = Modifier.testTag("onboarding_got_it_button")
                ) {
                    Text("Start Editing", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun BottomToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(width = 62.dp, height = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) CyanPrimary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) CyanPrimary else TextPrimary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) CyanPrimary else TextSecondary,
            maxLines = 1
        )
    }
}
