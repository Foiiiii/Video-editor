package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.speech.SpeechRecognizer
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.local.StudioSettingsRepository
import com.example.domain.model.AspectRatioOption
import com.example.domain.model.AudioClip
import com.example.domain.model.ChromaKeyConfig
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.ClipTransform
import com.example.domain.model.ColorAdjustments
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import com.example.domain.model.Keyframe
import com.example.domain.model.OverlayItem
import com.example.domain.model.OverlayType
import com.example.domain.model.ShapeType
import com.example.domain.model.TextItem
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.media.AudioEngine
import com.example.media.ExportState
import com.example.media.MediaImportHelper
import com.example.media.VideoExportEngine
import com.example.media.VideoReverseEngine
import com.example.media.VoiceOverRecorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed interface SelectionTarget {
    data object None : SelectionTarget
    data class MainClip(val clipId: String) : SelectionTarget
    data class Overlay(val itemId: String) : SelectionTarget
    data class Text(val itemId: String) : SelectionTarget
    data class Audio(val clipId: String) : SelectionTarget
}

enum class ToolSheet {
    NONE,
    EDIT_CLIP,
    TRIM_PRECISION,
    SPEED,
    TRANSFORM,
    FILTERS,
    TRANSITION,
    TEXT_EDITOR,
    OVERLAY_PICKER,
    OVERLAY_EDIT,
    AUDIO_MIX,
    VOICE_OVER,
    KEYFRAMES,
    CHROMA_KEY,
    AUTO_CAPTIONS,
    ASPECT_RATIO,
    EXPORT
}

@OptIn(UnstableApi::class)
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val db = AppDatabase.getInstance(context)
    private val projectRepo = ProjectRepository(db.projectDao())
    private val settingsRepo = StudioSettingsRepository(context)
    private val exportEngine = VideoExportEngine(context)
    private val voiceRecorder = VoiceOverRecorder(context)

    private val _project = MutableStateFlow(ClipForgeProject())
    val project: StateFlow<ClipForgeProject> = _project.asStateFlow()

    private val _selection = MutableStateFlow<SelectionTarget>(SelectionTarget.None)
    val selection: StateFlow<SelectionTarget> = _selection.asStateFlow()

    private val _activeSheet = MutableStateFlow(ToolSheet.NONE)
    val activeSheet: StateFlow<ToolSheet> = _activeSheet.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _timelineDpPerSec = MutableStateFlow(56f)
    val timelineDpPerSec: StateFlow<Float> = _timelineDpPerSec.asStateFlow()

    private val _snapEnabled = MutableStateFlow(true)
    val snapEnabled: StateFlow<Boolean> = _snapEnabled.asStateFlow()

    private val _showOnboardingTour = MutableStateFlow(false)
    val showOnboardingTour: StateFlow<Boolean> = _showOnboardingTour.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _largeFileWarning = MutableStateFlow<String?>(null)
    val largeFileWarning: StateFlow<String?> = _largeFileWarning.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _reverseProgress = MutableStateFlow<Float?>(null)
    val reverseProgress: StateFlow<Float?> = _reverseProgress.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0.1f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _voiceDurationMs = MutableStateFlow(0L)
    val voiceDurationMs: StateFlow<Long> = _voiceDurationMs.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _saveStatusText = MutableStateFlow("Saved locally")
    val saveStatusText: StateFlow<String> = _saveStatusText.asStateFlow()

    private val undoStack = ArrayDeque<ClipForgeProject>()
    private val redoStack = ArrayDeque<ClipForgeProject>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var autoSaveJob: Job? = null
    private var voiceMeterJob: Job? = null
    private var autoSaveEnabled = true

    val isSpeechRecognitionSupported: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            val settings = settingsRepo.settingsFlow.first()
            autoSaveEnabled = settings.autoSaveEnabled
            _snapEnabled.value = settings.magneticSnap
            _showOnboardingTour.value = !settings.onboardingSeen

            val loaded = projectRepo.getProject(projectId) ?: projectRepo.createNewProject("Studio Edit")
            undoStack.clear()
            redoStack.clear()
            _canUndo.value = false
            _canRedo.value = false
            _project.value = loaded
            _playheadMs.value = 0L
            _selection.value = loaded.mainClips.firstOrNull()?.let { SelectionTarget.MainClip(it.id) }
                ?: SelectionTarget.None
        }
    }

    fun dismissOnboardingTour() {
        _showOnboardingTour.value = false
        viewModelScope.launch { settingsRepo.markOnboardingSeen() }
    }

    fun showOnboardingTour() {
        _showOnboardingTour.value = true
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissLargeFileWarning() {
        _largeFileWarning.value = null
    }

    fun setPlayheadMs(ms: Long) {
        val total = _project.value.totalDurationMs().coerceAtLeast(0L)
        _playheadMs.value = ms.coerceIn(0L, max(total, 100L))
    }

    fun stepPlayhead(deltaMs: Long) {
        _isPlaying.value = false
        setPlayheadMs(_playheadMs.value + deltaMs)
    }

    fun togglePlayPause() {
        val total = _project.value.totalDurationMs()
        if (total <= 0L) {
            _statusMessage.value = "Import a video or photo clip to start playback."
            return
        }
        if (!_isPlaying.value && _playheadMs.value >= total - 50L) {
            _playheadMs.value = 0L
        }
        _isPlaying.value = !_isPlaying.value
    }

    fun pausePlayback() {
        _isPlaying.value = false
    }

    fun setTimelineZoom(dpPerSec: Float) {
        _timelineDpPerSec.value = dpPerSec.coerceIn(22f, 160f)
    }

    fun toggleSnap() {
        _snapEnabled.value = !_snapEnabled.value
    }

    fun selectTarget(target: SelectionTarget) {
        _selection.value = target
    }

    fun openToolSheet(sheet: ToolSheet) {
        _activeSheet.value = if (_activeSheet.value == sheet) ToolSheet.NONE else sheet
    }

    fun closeToolSheet() {
        _activeSheet.value = ToolSheet.NONE
    }

    private fun commitEdit(recordUndo: Boolean = true, mutator: (ClipForgeProject) -> ClipForgeProject) {
        val current = _project.value
        val updated = mutator(current)
        if (updated == current) return
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
        }
        _project.value = updated
        scheduleAutoSave(updated)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_project.value)
        _project.value = prev
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        scheduleAutoSave(prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_project.value)
        _project.value = next
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        scheduleAutoSave(next)
    }

    private fun scheduleAutoSave(projectSnapshot: ClipForgeProject) {
        if (!autoSaveEnabled) return
        _saveStatusText.value = "Saving..."
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(400L)
            projectRepo.saveProject(projectSnapshot)
            _saveStatusText.value = "Saved locally"
        }
    }

    fun saveImmediately() {
        viewModelScope.launch {
            projectRepo.saveProject(_project.value)
            _saveStatusText.value = "Saved locally"
        }
    }

    fun importVisualClips(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val imported = mutableListOf<VideoClip>()
            var largeFound = false
            for (uri in uris) {
                MediaImportHelper.importVisualMedia(context, uri)
                    .onSuccess { clip ->
                        imported.add(clip)
                        if (MediaImportHelper.isLargeFile(clip.fileSizeBytes)) largeFound = true
                    }
                    .onFailure {
                        _statusMessage.value = "Could not import clip: ${it.localizedMessage}"
                    }
            }
            if (imported.isNotEmpty()) {
                commitEdit { p -> p.copy(mainClips = p.mainClips + imported) }
                _selection.value = SelectionTarget.MainClip(imported.last().id)
                if (largeFound) {
                    _largeFileWarning.value = "Large file (>500 MB) imported. Frames stream from disk safely, though reverse & export will take longer."
                }
            }
            _isBusy.value = false
        }
    }

    fun addStudioCardClip(title: String, startColor: Int, endColor: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val clip = MediaImportHelper.createStudioCardClip(context, title, startColor, endColor)
            commitEdit { p -> p.copy(mainClips = p.mainClips + clip) }
            _selection.value = SelectionTarget.MainClip(clip.id)
            _isBusy.value = false
        }
    }

    fun importPipOverlay(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            MediaImportHelper.importVisualMedia(context, uri)
                .onSuccess { clip ->
                    val overlay = OverlayItem(
                        type = OverlayType.PIP,
                        mediaUriString = clip.uriString,
                        isVideo = !clip.isImage,
                        startTimeMs = _playheadMs.value,
                        durationMs = clip.effectiveDurationMs.coerceIn(1000L, 10_000L),
                        sourceDurationMs = clip.sourceDurationMs
                    )
                    commitEdit { p -> p.copy(overlayItems = p.overlayItems + overlay) }
                    _selection.value = SelectionTarget.Overlay(overlay.id)
                    _activeSheet.value = ToolSheet.OVERLAY_EDIT
                }
                .onFailure { _statusMessage.value = "Could not import overlay: ${it.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun importAudioTrack(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            MediaImportHelper.importAudioMedia(context, uri)
                .onSuccess { audio ->
                    val placed = audio.copy(startTimeMs = _playheadMs.value)
                    commitEdit { p -> p.copy(audioClips = p.audioClips + placed) }
                    _selection.value = SelectionTarget.Audio(placed.id)
                }
                .onFailure { _statusMessage.value = "Could not import audio: ${it.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun extractAudioFromSelectedClip() {
        val clip = selectedMainClip() ?: run {
            _statusMessage.value = "Select a video clip first to extract its audio."
            return
        }
        if (clip.isImage) {
            _statusMessage.value = "Static photos have no audio track to extract."
            return
        }
        val clipStartMs = _project.value.mainClipRanges().firstOrNull { it.first.id == clip.id }?.second ?: 0L
        viewModelScope.launch {
            _isBusy.value = true
            AudioEngine.extractAudioFromVideo(context, clip)
                .onSuccess { audio ->
                    val placed = audio.copy(startTimeMs = clipStartMs)
                    commitEdit { p ->
                        p.copy(
                            mainClips = p.mainClips.map { if (it.id == clip.id) it.copy(muted = true) else it },
                            audioClips = p.audioClips + placed
                        )
                    }
                    _selection.value = SelectionTarget.Audio(placed.id)
                    _statusMessage.value = "Audio extracted to Audio Track (video muted)."
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "No audio track found." }
            _isBusy.value = false
        }
    }

    fun startVoiceOverRecording() {
        if (_isRecordingVoice.value) return
        _isPlaying.value = false
        voiceRecorder.startRecording()
            .onSuccess {
                _isRecordingVoice.value = true
                _voiceDurationMs.value = 0L
                voiceMeterJob?.cancel()
                voiceMeterJob = viewModelScope.launch {
                    val start = System.currentTimeMillis()
                    while (_isRecordingVoice.value) {
                        _voiceAmplitude.value = voiceRecorder.sampleNormalizedAmplitude()
                        _voiceDurationMs.value = System.currentTimeMillis() - start
                        delay(80L)
                    }
                }
            }
            .onFailure {
                _statusMessage.value = "Microphone error: ${it.localizedMessage}"
            }
    }

    fun stopVoiceOverRecording() {
        if (!_isRecordingVoice.value) return
        _isRecordingVoice.value = false
        voiceMeterJob?.cancel()
        val clip = voiceRecorder.stopAndBuildClip(_playheadMs.value)
        if (clip != null) {
            commitEdit { p -> p.copy(audioClips = p.audioClips + clip) }
            _selection.value = SelectionTarget.Audio(clip.id)
            _statusMessage.value = "Voice-over added to timeline."
        } else {
            _statusMessage.value = "Recording too short or empty."
        }
    }

    fun cancelVoiceOverRecording() {
        _isRecordingVoice.value = false
        voiceMeterJob?.cancel()
        voiceRecorder.cancel()
    }

    fun selectedMainClip(): VideoClip? {
        val id = (_selection.value as? SelectionTarget.MainClip)?.clipId ?: return null
        return _project.value.mainClips.firstOrNull { it.id == id }
    }

    fun selectedOverlayItem(): OverlayItem? {
        val id = (_selection.value as? SelectionTarget.Overlay)?.itemId ?: return null
        return _project.value.overlayItems.firstOrNull { it.id == id }
    }

    fun selectedTextItem(): TextItem? {
        val id = (_selection.value as? SelectionTarget.Text)?.itemId ?: return null
        return _project.value.textItems.firstOrNull { it.id == id }
    }

    fun selectedAudioClip(): AudioClip? {
        val id = (_selection.value as? SelectionTarget.Audio)?.clipId ?: return null
        return _project.value.audioClips.firstOrNull { it.id == id }
    }

    fun splitSelectedAtPlayhead() {
        val t = _playheadMs.value
        when (val sel = _selection.value) {
            is SelectionTarget.MainClip -> {
                val range = _project.value.mainClipRanges().firstOrNull { it.first.id == sel.clipId } ?: return
                val (clip, start, end) = range
                if (t <= start + 150L || t >= end - 150L) {
                    _statusMessage.value = "Move playhead inside the clip to split."
                    return
                }
                val offsetInTimeline = t - start
                val splitSourceMs = clip.trimStartMs + (offsetInTimeline * clip.speed).toLong()
                val firstPart = clip.copy(trimEndMs = splitSourceMs)
                val secondPart = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = splitSourceMs)
                commitEdit { p ->
                    val idx = p.mainClips.indexOfFirst { it.id == clip.id }
                    if (idx < 0) p else p.copy(
                        mainClips = p.mainClips.toMutableList().apply {
                            set(idx, firstPart)
                            add(idx + 1, secondPart)
                        }
                    )
                }
                _selection.value = SelectionTarget.MainClip(secondPart.id)
            }
            is SelectionTarget.Overlay -> {
                val item = selectedOverlayItem() ?: return
                if (t <= item.startTimeMs + 150L || t >= item.endTimeMs - 150L) {
                    _statusMessage.value = "Move playhead inside the overlay to split."
                    return
                }
                val leftDur = t - item.startTimeMs
                val rightDur = item.endTimeMs - t
                val first = item.copy(durationMs = leftDur)
                val second = item.copy(id = UUID.randomUUID().toString(), startTimeMs = t, durationMs = rightDur)
                commitEdit { p ->
                    p.copy(overlayItems = p.overlayItems.flatMap { if (it.id == item.id) listOf(first, second) else listOf(it) })
                }
                _selection.value = SelectionTarget.Overlay(second.id)
            }
            is SelectionTarget.Text -> {
                val item = selectedTextItem() ?: return
                if (t <= item.startTimeMs + 150L || t >= item.endTimeMs - 150L) {
                    _statusMessage.value = "Move playhead inside the title to split."
                    return
                }
                val first = item.copy(durationMs = t - item.startTimeMs)
                val second = item.copy(id = UUID.randomUUID().toString(), startTimeMs = t, durationMs = item.endTimeMs - t)
                commitEdit { p ->
                    p.copy(textItems = p.textItems.flatMap { if (it.id == item.id) listOf(first, second) else listOf(it) })
                }
                _selection.value = SelectionTarget.Text(second.id)
            }
            is SelectionTarget.Audio -> {
                val audio = selectedAudioClip() ?: return
                if (t <= audio.startTimeMs + 150L || t >= audio.endTimeMs - 150L) {
                    _statusMessage.value = "Move playhead inside the audio clip to split."
                    return
                }
                val splitOffset = t - audio.startTimeMs
                val first = audio.copy(trimEndMs = audio.trimStartMs + splitOffset)
                val second = audio.copy(
                    id = UUID.randomUUID().toString(),
                    startTimeMs = t,
                    trimStartMs = audio.trimStartMs + splitOffset
                )
                commitEdit { p ->
                    p.copy(audioClips = p.audioClips.flatMap { if (it.id == audio.id) listOf(first, second) else listOf(it) })
                }
                _selection.value = SelectionTarget.Audio(second.id)
            }
            SelectionTarget.None -> _statusMessage.value = "Select a clip on the timeline first."
        }
    }

    fun deleteSelected() {
        when (val sel = _selection.value) {
            is SelectionTarget.MainClip -> {
                commitEdit { p -> p.copy(mainClips = p.mainClips.filterNot { it.id == sel.clipId }) }
                _selection.value = SelectionTarget.None
            }
            is SelectionTarget.Overlay -> {
                commitEdit { p -> p.copy(overlayItems = p.overlayItems.filterNot { it.id == sel.itemId }) }
                _selection.value = SelectionTarget.None
            }
            is SelectionTarget.Text -> {
                commitEdit { p -> p.copy(textItems = p.textItems.filterNot { it.id == sel.itemId }) }
                _selection.value = SelectionTarget.None
            }
            is SelectionTarget.Audio -> {
                commitEdit { p -> p.copy(audioClips = p.audioClips.filterNot { it.id == sel.clipId }) }
                _selection.value = SelectionTarget.None
            }
            SelectionTarget.None -> _statusMessage.value = "Select an item to delete."
        }
        _activeSheet.value = ToolSheet.NONE
    }

    fun duplicateSelected() {
        when (val sel = _selection.value) {
            is SelectionTarget.MainClip -> {
                val clip = selectedMainClip() ?: return
                val copy = clip.copy(id = UUID.randomUUID().toString())
                commitEdit { p ->
                    val idx = p.mainClips.indexOfFirst { it.id == clip.id }
                    if (idx < 0) p else p.copy(mainClips = p.mainClips.toMutableList().apply { add(idx + 1, copy) })
                }
                _selection.value = SelectionTarget.MainClip(copy.id)
            }
            is SelectionTarget.Overlay -> {
                val item = selectedOverlayItem() ?: return
                val copy = item.copy(id = UUID.randomUUID().toString(), startTimeMs = item.endTimeMs)
                commitEdit { p -> p.copy(overlayItems = p.overlayItems + copy) }
                _selection.value = SelectionTarget.Overlay(copy.id)
            }
            is SelectionTarget.Text -> {
                val item = selectedTextItem() ?: return
                val copy = item.copy(id = UUID.randomUUID().toString(), startTimeMs = item.endTimeMs)
                commitEdit { p -> p.copy(textItems = p.textItems + copy) }
                _selection.value = SelectionTarget.Text(copy.id)
            }
            is SelectionTarget.Audio -> {
                val item = selectedAudioClip() ?: return
                val copy = item.copy(id = UUID.randomUUID().toString(), startTimeMs = item.endTimeMs)
                commitEdit { p -> p.copy(audioClips = p.audioClips + copy) }
                _selection.value = SelectionTarget.Audio(copy.id)
            }
            SelectionTarget.None -> _statusMessage.value = "Select an item to duplicate."
        }
    }

    fun moveMainClip(clipId: String, delta: Int) {
        commitEdit { p ->
            val list = p.mainClips.toMutableList()
            val idx = list.indexOfFirst { it.id == clipId }
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx >= 0 && targetIdx != idx) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
                p.copy(mainClips = list)
            } else p
        }
    }

    fun trimMainClip(clipId: String, trimStartMs: Long, trimEndMs: Long) {
        commitEdit(recordUndo = true) { p ->
            p.copy(
                mainClips = p.mainClips.map { clip ->
                    if (clip.id == clipId) {
                        val maxDur = if (clip.isImage) 60_000L else clip.sourceDurationMs
                        val s = trimStartMs.coerceIn(0L, maxDur - 200L)
                        val e = trimEndMs.coerceIn(s + 200L, maxDur)
                        clip.copy(trimStartMs = s, trimEndMs = e)
                    } else clip
                }
            )
        }
    }

    fun reverseSelectedClip() {
        val clip = selectedMainClip() ?: return
        if (clip.isImage) {
            _statusMessage.value = "Freeze frames and photos cannot be reversed."
            return
        }
        if (clip.isReversed) {
            commitEdit { p ->
                p.copy(mainClips = p.mainClips.map { if (it.id == clip.id) it.copy(isReversed = false) else it })
            }
            _statusMessage.value = "Restored original forward playback."
            return
        }
        if (!clip.reversedUriString.isNullOrBlank()) {
            commitEdit { p ->
                p.copy(mainClips = p.mainClips.map { if (it.id == clip.id) it.copy(isReversed = true) else it })
            }
            return
        }

        viewModelScope.launch {
            _reverseProgress.value = 0f
            VideoReverseEngine.reverseVideoClip(context, clip) { prog ->
                _reverseProgress.value = prog
            }.onSuccess { revUri ->
                commitEdit { p ->
                    p.copy(
                        mainClips = p.mainClips.map {
                            if (it.id == clip.id) it.copy(isReversed = true, reversedUriString = revUri) else it
                        }
                    )
                }
                _statusMessage.value = "Reversed clip ready."
            }.onFailure {
                _statusMessage.value = "Reverse failed: ${it.localizedMessage}"
            }
            _reverseProgress.value = null
        }
    }

    fun freezeFrameAtPlayhead() {
        val t = _playheadMs.value
        val range = _project.value.mainClipRanges().firstOrNull { (_, s, e) -> t in s..e }
            ?: _project.value.mainClipRanges().firstOrNull()
            ?: run {
                _statusMessage.value = "Import a clip first to capture a freeze frame."
                return
            }
        val (clip, startMs, _) = range
        val sourceTime = clip.trimStartMs + ((t - startMs).coerceAtLeast(0L) * clip.speed).toLong()

        viewModelScope.launch {
            _isBusy.value = true
            MediaImportHelper.extractFreezeFrame(context, clip, sourceTime)
                .onSuccess { frozenClip ->
                    commitEdit { p ->
                        val idx = p.mainClips.indexOfFirst { it.id == clip.id }
                        if (idx < 0) p else p.copy(
                            mainClips = p.mainClips.toMutableList().apply { add(idx + 1, frozenClip) }
                        )
                    }
                    _selection.value = SelectionTarget.MainClip(frozenClip.id)
                    _statusMessage.value = "3s Freeze Frame inserted."
                }
                .onFailure { _statusMessage.value = "Freeze failed: ${it.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun updateSelectedClipSpeed(speed: Float) {
        val id = (_selection.value as? SelectionTarget.MainClip)?.clipId ?: return
        commitEdit { p ->
            p.copy(mainClips = p.mainClips.map { if (it.id == id) it.copy(speed = speed.coerceIn(0.1f, 10f)) else it })
        }
    }

    fun updateSelectedMainVolume(volume: Float, muted: Boolean) {
        val id = (_selection.value as? SelectionTarget.MainClip)?.clipId ?: return
        commitEdit { p ->
            p.copy(mainClips = p.mainClips.map { if (it.id == id) it.copy(volume = volume.coerceIn(0f, 2f), muted = muted) else it })
        }
    }

    fun updateSelectedTransform(transform: ClipTransform) {
        val id = (_selection.value as? SelectionTarget.MainClip)?.clipId ?: return
        commitEdit { p ->
            p.copy(mainClips = p.mainClips.map { if (it.id == id) it.copy(transform = transform) else it })
        }
    }

    fun updateSelectedAdjustments(adjustments: ColorAdjustments, applyToAll: Boolean = false) {
        val id = (_selection.value as? SelectionTarget.MainClip)?.clipId
            ?: _project.value.mainClipRanges().firstOrNull { (_, s, e) -> _playheadMs.value in s until e }?.first?.id
            ?: _project.value.mainClips.firstOrNull()?.id
        commitEdit { p ->
            p.copy(
                mainClips = p.mainClips.map {
                    if (applyToAll || it.id == id) it.copy(adjustments = adjustments) else it
                }
            )
        }
    }

    fun updateTransition(clipId: String, type: TransitionType, durationMs: Long) {
        commitEdit { p ->
            p.copy(
                mainClips = p.mainClips.map {
                    if (it.id == clipId) it.copy(transitionOut = type, transitionDurationMs = durationMs.coerceIn(200L, 2000L)) else it
                }
            )
        }
    }

    fun updateChromaKeyAndBlur(chroma: ChromaKeyConfig, backgroundBlur: Float) {
        when (val sel = _selection.value) {
            is SelectionTarget.MainClip -> {
                commitEdit { p ->
                    p.copy(
                        mainClips = p.mainClips.map {
                            if (it.id == sel.clipId) it.copy(chromaKey = chroma, backgroundBlur = backgroundBlur) else it
                        }
                    )
                }
            }
            is SelectionTarget.Overlay -> {
                commitEdit { p ->
                    p.copy(
                        overlayItems = p.overlayItems.map {
                            if (it.id == sel.itemId) it.copy(chromaKey = chroma) else it
                        }
                    )
                }
            }
            else -> Unit
        }
    }

    fun addDefaultText(initialText: String = "ClipForge Title", isCaption: Boolean = false) {
        val item = TextItem(
            text = initialText,
            startTimeMs = _playheadMs.value,
            durationMs = 3000L,
            isCaption = isCaption,
            posY = if (isCaption) 0.82f else 0.5f,
            fontSizeSp = if (isCaption) 22f else 34f,
            backgroundAlpha = if (isCaption) 0.65f else 0f
        )
        commitEdit { p -> p.copy(textItems = p.textItems + item) }
        _selection.value = SelectionTarget.Text(item.id)
        _activeSheet.value = ToolSheet.TEXT_EDITOR
    }

    fun addCaptionLine(text: String, startMs: Long, durationMs: Long) {
        val item = TextItem(
            text = text,
            fontId = "jakarta",
            fontSizeSp = 22f,
            backgroundColorHex = 0xFF000000,
            backgroundAlpha = 0.72f,
            startTimeMs = startMs,
            durationMs = durationMs.coerceAtLeast(800L),
            posX = 0.5f,
            posY = 0.84f,
            isCaption = true
        )
        commitEdit { p -> p.copy(textItems = p.textItems + item) }
        _selection.value = SelectionTarget.Text(item.id)
    }

    fun updateTextItem(updated: TextItem) {
        commitEdit { p ->
            p.copy(textItems = p.textItems.map { if (it.id == updated.id) updated else it })
        }
    }

    fun addStickerOverlay(emoji: String) {
        val item = OverlayItem(
            type = OverlayType.STICKER,
            emojiOrSticker = emoji,
            startTimeMs = _playheadMs.value,
            durationMs = 3000L
        )
        commitEdit { p -> p.copy(overlayItems = p.overlayItems + item) }
        _selection.value = SelectionTarget.Overlay(item.id)
        _activeSheet.value = ToolSheet.OVERLAY_EDIT
    }

    fun addShapeOverlay(shapeType: ShapeType) {
        val item = OverlayItem(
            type = OverlayType.SHAPE,
            shapeType = shapeType,
            startTimeMs = _playheadMs.value,
            durationMs = 3000L
        )
        commitEdit { p -> p.copy(overlayItems = p.overlayItems + item) }
        _selection.value = SelectionTarget.Overlay(item.id)
        _activeSheet.value = ToolSheet.OVERLAY_EDIT
    }

    fun updateOverlayItem(updated: OverlayItem) {
        commitEdit { p ->
            p.copy(overlayItems = p.overlayItems.map { if (it.id == updated.id) updated else it })
        }
    }

    fun updateOverlayTiming(id: String, newStartMs: Long, newDurationMs: Long) {
        val snappedStart = maybeSnap(newStartMs)
        commitEdit { p ->
            p.copy(
                overlayItems = p.overlayItems.map {
                    if (it.id == id) it.copy(
                        startTimeMs = snappedStart.coerceAtLeast(0L),
                        durationMs = newDurationMs.coerceAtLeast(400L)
                    ) else it
                }
            )
        }
    }

    fun updateTextTiming(id: String, newStartMs: Long, newDurationMs: Long) {
        val snappedStart = maybeSnap(newStartMs)
        commitEdit { p ->
            p.copy(
                textItems = p.textItems.map {
                    if (it.id == id) it.copy(
                        startTimeMs = snappedStart.coerceAtLeast(0L),
                        durationMs = newDurationMs.coerceAtLeast(400L)
                    ) else it
                }
            )
        }
    }

    fun updateAudioClip(updated: AudioClip) {
        val snappedStart = maybeSnap(updated.startTimeMs)
        commitEdit { p ->
            p.copy(
                audioClips = p.audioClips.map {
                    if (it.id == updated.id) updated.copy(startTimeMs = snappedStart.coerceAtLeast(0L)) else it
                }
            )
        }
    }

    fun updateMasterVolume(vol: Float) {
        commitEdit { p -> p.copy(masterVolume = vol.coerceIn(0f, 1.5f)) }
    }

    fun updateAspectRatio(ratio: AspectRatioOption) {
        commitEdit { p -> p.copy(aspectRatio = ratio) }
    }

    fun addOrUpdateKeyframeAtPlayhead(
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDeg: Float? = null,
        opacity: Float? = null
    ) {
        val t = _playheadMs.value
        when (val sel = _selection.value) {
            is SelectionTarget.Overlay -> {
                val item = selectedOverlayItem() ?: return
                val localOffset = (t - item.startTimeMs).coerceIn(0L, item.durationMs)
                val nextKf = upsertKeyframe(
                    item.keyframes, localOffset,
                    posX ?: item.posX, posY ?: item.posY,
                    scale ?: item.scale, rotationDeg ?: item.rotationDeg, opacity ?: item.opacity
                )
                updateOverlayItem(item.copy(keyframes = nextKf))
            }
            is SelectionTarget.Text -> {
                val item = selectedTextItem() ?: return
                val localOffset = (t - item.startTimeMs).coerceIn(0L, item.durationMs)
                val nextKf = upsertKeyframe(
                    item.keyframes, localOffset,
                    posX ?: item.posX, posY ?: item.posY,
                    scale ?: item.scale, rotationDeg ?: item.rotationDeg, opacity ?: item.opacity
                )
                updateTextItem(item.copy(keyframes = nextKf))
            }
            is SelectionTarget.MainClip -> {
                val range = _project.value.mainClipRanges().firstOrNull { it.first.id == sel.clipId } ?: return
                val clip = range.first
                val localOffset = (t - range.second).coerceIn(0L, clip.effectiveDurationMs)
                val nextKf = upsertKeyframe(
                    clip.keyframes, localOffset,
                    posX ?: (0.5f + clip.transform.panX * 0.5f),
                    posY ?: (0.5f + clip.transform.panY * 0.5f),
                    scale ?: clip.transform.scale,
                    rotationDeg ?: clip.transform.rotationDeg,
                    opacity ?: 1f
                )
                commitEdit { p ->
                    p.copy(mainClips = p.mainClips.map { if (it.id == clip.id) it.copy(keyframes = nextKf) else it })
                }
            }
            else -> _statusMessage.value = "Select a clip, overlay, or title to add a keyframe."
        }
    }

    fun removeKeyframe(keyframeId: String) {
        when (val sel = _selection.value) {
            is SelectionTarget.Overlay -> {
                val item = selectedOverlayItem() ?: return
                updateOverlayItem(item.copy(keyframes = item.keyframes.filterNot { it.id == keyframeId }))
            }
            is SelectionTarget.Text -> {
                val item = selectedTextItem() ?: return
                updateTextItem(item.copy(keyframes = item.keyframes.filterNot { it.id == keyframeId }))
            }
            is SelectionTarget.MainClip -> {
                commitEdit { p ->
                    p.copy(mainClips = p.mainClips.map { c ->
                        if (c.id == sel.clipId) c.copy(keyframes = c.keyframes.filterNot { it.id == keyframeId }) else c
                    })
                }
            }
            else -> Unit
        }
    }

    private fun upsertKeyframe(
        existing: List<Keyframe>,
        offsetMs: Long,
        posX: Float,
        posY: Float,
        scale: Float,
        rotationDeg: Float,
        opacity: Float
    ): List<Keyframe> {
        val near = existing.firstOrNull { abs(it.timeOffsetMs - offsetMs) < 120L }
        val newKf = Keyframe(
            id = near?.id ?: UUID.randomUUID().toString(),
            timeOffsetMs = offsetMs,
            posX = posX,
            posY = posY,
            scale = scale,
            rotationDeg = rotationDeg,
            opacity = opacity
        )
        return (existing.filterNot { it.id == near?.id } + newKf).sortedBy { it.timeOffsetMs }
    }

    fun dragActiveCanvasElement(deltaXNorm: Float, deltaYNorm: Float) {
        when (val sel = _selection.value) {
            is SelectionTarget.Text -> {
                val item = selectedTextItem() ?: return
                updateTextItem(
                    item.copy(
                        posX = (item.posX + deltaXNorm).coerceIn(0.05f, 0.95f),
                        posY = (item.posY + deltaYNorm).coerceIn(0.05f, 0.95f)
                    )
                )
            }
            is SelectionTarget.Overlay -> {
                val item = selectedOverlayItem() ?: return
                updateOverlayItem(
                    item.copy(
                        posX = (item.posX + deltaXNorm).coerceIn(0.05f, 0.95f),
                        posY = (item.posY + deltaYNorm).coerceIn(0.05f, 0.95f)
                    )
                )
            }
            is SelectionTarget.MainClip -> {
                val clip = selectedMainClip() ?: return
                val t = clip.transform
                updateSelectedTransform(
                    t.copy(
                        panX = (t.panX + deltaXNorm).coerceIn(-0.8f, 0.8f),
                        panY = (t.panY + deltaYNorm).coerceIn(-0.8f, 0.8f)
                    )
                )
            }
            else -> Unit
        }
    }

    fun updateExportConfig(resolution: ExportResolution, fps: Int, quality: ExportQuality) {
        commitEdit(recordUndo = false) { p ->
            p.copy(exportResolution = resolution, exportFps = fps, exportQuality = quality)
        }
    }

    fun startExport() {
        _isPlaying.value = false
        saveImmediately()
        exportEngine.startExport(_project.value) { state ->
            _exportState.value = state
        }
    }

    fun cancelExport() {
        exportEngine.cancelExport()
        _exportState.value = ExportState.Idle
    }

    fun resetExportState() {
        _exportState.value = ExportState.Idle
    }

    private fun maybeSnap(targetMs: Long): Long {
        if (!_snapEnabled.value) return targetMs
        val snapThreshold = 180L
        val anchors = buildList {
            add(0L)
            add(_playheadMs.value)
            _project.value.mainClipRanges().forEach { (_, s, e) ->
                add(s)
                add(e)
            }
        }
        val closest = anchors.minByOrNull { abs(it - targetMs) }
        return if (closest != null && abs(closest - targetMs) <= snapThreshold) closest else targetMs
    }

    override fun onCleared() {
        super.onCleared()
        voiceMeterJob?.cancel()
        voiceRecorder.cancel()
        exportEngine.cancelExport()
    }
}
