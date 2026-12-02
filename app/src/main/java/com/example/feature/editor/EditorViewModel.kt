package com.example.feature.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.data.repository.ProjectRepository
import com.example.core.media.AudioRecorderManager
import com.example.core.media.ExportResolution
import com.example.core.media.ExportState
import com.example.core.media.MediaMetadataInspector
import com.example.core.media.PlayerSnapshot
import com.example.core.media.StudioPlayerController
import com.example.core.media.ThumbnailCacheWorker
import com.example.core.media.VideoExportManager
import com.example.core.model.AudioClip
import com.example.core.model.ClipEffectsSpec
import com.example.core.model.CropRect
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.KeyframeSpec
import com.example.core.model.MediaAssetType
import com.example.core.model.MediaOverlayItem
import com.example.core.model.StudioPreferences
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.model.TransitionSpec
import com.example.core.model.VideoProject
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SaveStatus(val label: String) {
    SAVED("Saved"),
    SAVING("Saving…"),
    MODIFIED("Unsaved")
}

enum class EditorToolCategory(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    TEXT("Text"),
    EFFECTS("Effects"),
    OVERLAY("Overlay"),
    ANIMATION("Animate"),
    TRANSITIONS("Transitions")
}

data class RecordingUiState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0.05f
)

data class EditorUiState(
    val project: VideoProject? = null,
    val preferences: StudioPreferences = StudioPreferences(),
    val playerSnapshot: PlayerSnapshot = PlayerSnapshot(),
    val selectedVideoClipId: String? = null,
    val selectedAudioClipId: String? = null,
    val selectedTextOverlayId: String? = null,
    val selectedMediaOverlayId: String? = null,
    val activeToolCategory: EditorToolCategory? = null,
    val zoomDpPerSecond: Float = 56f,
    val filmstripsByClipId: Map<String, List<String>> = emptyMap(),
    val saveStatus: SaveStatus = SaveStatus.SAVED,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isImportingMedia: Boolean = false,
    val recordingState: RecordingUiState = RecordingUiState(),
    val exportState: ExportState = ExportState.Idle,
    val snackbarMessage: String? = null
) {
    val selectedVideoClip: TimelineClip?
        get() = project?.videoClips?.firstOrNull { it.id == selectedVideoClipId }
            ?: project?.videoClips?.firstOrNull {
                playerSnapshot.currentTimelineMs in it.timelineStartMs..it.timelineEndMs
            }

    val selectedAudioClip: AudioClip?
        get() = project?.audioClips?.firstOrNull { it.id == selectedAudioClipId }

    val selectedTextOverlay: TextOverlayItem?
        get() = project?.textOverlays?.firstOrNull { it.id == selectedTextOverlayId }

    val selectedMediaOverlay: MediaOverlayItem?
        get() = project?.mediaOverlays?.firstOrNull { it.id == selectedMediaOverlayId }
}

private data class SelectionBundle(
    val videoClipId: String? = null,
    val audioClipId: String? = null,
    val textOverlayId: String? = null,
    val mediaOverlayId: String? = null,
    val activeCategory: EditorToolCategory? = null
)

class EditorViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    preferencesRepository: StudioPreferencesRepository,
    private val mediaInspector: MediaMetadataInspector,
    private val audioRecorder: AudioRecorderManager,
    private val exportManager: VideoExportManager,
    private val appContext: Context
) : ViewModel() {

    val playerController = StudioPlayerController(appContext, viewModelScope)

    private val selection = MutableStateFlow(SelectionBundle())
    private val zoomDpPerSecond = MutableStateFlow(56f)
    private val filmstripsByClipId = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    private val saveStatus = MutableStateFlow(SaveStatus.SAVED)
    private val undoStack = MutableStateFlow<List<VideoProject>>(emptyList())
    private val redoStack = MutableStateFlow<List<VideoProject>>(emptyList())
    private val isImportingMedia = MutableStateFlow(false)
    private val recordingState = MutableStateFlow(RecordingUiState())
    private val snackbarMessage = MutableStateFlow<String?>(null)

    private var autosaveJob: Job? = null
    private var recordingTickerJob: Job? = null

    val uiState: StateFlow<EditorUiState> = combine(
        projectRepository.observeProject(projectId),
        preferencesRepository.preferencesFlow,
        playerController.snapshot,
        selection,
        zoomDpPerSecond,
        filmstripsByClipId,
        saveStatus,
        undoStack,
        redoStack,
        isImportingMedia,
        recordingState,
        exportManager.exportState,
        snackbarMessage
    ) { values ->
        val project = values[0] as VideoProject?
        val prefs = values[1] as StudioPreferences
        val snapshot = values[2] as PlayerSnapshot
        val sel = values[3] as SelectionBundle
        val zoom = values[4] as Float
        @Suppress("UNCHECKED_CAST")
        val strips = values[5] as Map<String, List<String>>
        val save = values[6] as SaveStatus
        @Suppress("UNCHECKED_CAST")
        val undo = values[7] as List<VideoProject>
        @Suppress("UNCHECKED_CAST")
        val redo = values[8] as List<VideoProject>
        val importing = values[9] as Boolean
        val rec = values[10] as RecordingUiState
        val exp = values[11] as ExportState
        val snack = values[12] as String?

        EditorUiState(
            project = project,
            preferences = prefs,
            playerSnapshot = snapshot,
            selectedVideoClipId = sel.videoClipId,
            selectedAudioClipId = sel.audioClipId,
            selectedTextOverlayId = sel.textOverlayId,
            selectedMediaOverlayId = sel.mediaOverlayId,
            activeToolCategory = sel.activeCategory,
            zoomDpPerSecond = zoom,
            filmstripsByClipId = strips,
            saveStatus = save,
            canUndo = undo.isNotEmpty(),
            canRedo = redo.isNotEmpty(),
            isImportingMedia = importing,
            recordingState = rec,
            exportState = exp,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = EditorUiState()
    )

    init {
        viewModelScope.launch {
            projectRepository.observeProject(projectId).collect { project ->
                if (project != null) {
                    val totalDuration = TimelineMath.recalculateDurationMs(
                        project.videoClips,
                        project.audioClips,
                        project.textOverlays,
                        project.mediaOverlays
                    )
                    playerController.syncTimeline(
                        videoClips = project.videoClips,
                        audioClips = project.audioClips,
                        tracks = project.tracks,
                        totalDurationOverrideMs = totalDuration
                    )
                    loadMissingFilmstrips(project)
                }
            }
        }
        startAutosaveLoop()
    }

    private fun startAutosaveLoop() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            while (true) {
                val intervalSec = uiState.value.preferences.autosaveIntervalSeconds.coerceAtLeast(10)
                delay(intervalSec * 1000L)
                val current = uiState.value.project
                if (current != null && saveStatus.value == SaveStatus.MODIFIED) {
                    persistProject(current)
                }
            }
        }
    }

    private fun loadMissingFilmstrips(project: VideoProject) {
        val currentStrips = filmstripsByClipId.value
        val missingClips = project.videoClips.filter { !currentStrips.containsKey(it.id) }
        if (missingClips.isEmpty()) return

        val lowMem = uiState.value.preferences.lowMemoryMode
        viewModelScope.launch {
            missingClips.forEach { clip ->
                val frames = mediaInspector.extractFilmstripForClip(
                    mediaId = clip.mediaId,
                    sourceUri = clip.sourceUri,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    frameCount = if (lowMem) 4 else 6,
                    lowMemoryMode = lowMem
                )
                if (frames.isNotEmpty()) {
                    filmstripsByClipId.value = filmstripsByClipId.value + (clip.id to frames)
                }
            }
        }
    }

    // --- Selection & Tool Navigation ---

    fun selectVideoClip(clipId: String?) {
        selection.value = selection.value.copy(
            videoClipId = clipId,
            audioClipId = if (clipId != null) null else selection.value.audioClipId,
            textOverlayId = if (clipId != null) null else selection.value.textOverlayId,
            mediaOverlayId = if (clipId != null) null else selection.value.mediaOverlayId
        )
    }

    fun selectAudioClip(audioId: String?) {
        selection.value = selection.value.copy(
            audioClipId = audioId,
            videoClipId = if (audioId != null) null else selection.value.videoClipId,
            textOverlayId = if (audioId != null) null else selection.value.textOverlayId,
            mediaOverlayId = if (audioId != null) null else selection.value.mediaOverlayId
        )
    }

    fun selectTextOverlay(textId: String?) {
        selection.value = selection.value.copy(
            textOverlayId = textId,
            videoClipId = if (textId != null) null else selection.value.videoClipId,
            audioClipId = if (textId != null) null else selection.value.audioClipId,
            mediaOverlayId = if (textId != null) null else selection.value.mediaOverlayId,
            activeCategory = if (textId != null) EditorToolCategory.TEXT else selection.value.activeCategory
        )
    }

    fun selectMediaOverlay(overlayId: String?) {
        selection.value = selection.value.copy(
            mediaOverlayId = overlayId,
            videoClipId = if (overlayId != null) null else selection.value.videoClipId,
            audioClipId = if (overlayId != null) null else selection.value.audioClipId,
            textOverlayId = if (overlayId != null) null else selection.value.textOverlayId,
            activeCategory = if (overlayId != null) EditorToolCategory.OVERLAY else selection.value.activeCategory
        )
    }

    fun openToolCategory(category: EditorToolCategory?) {
        val currentCat = selection.value.activeCategory
        selection.value = selection.value.copy(
            activeCategory = if (currentCat == category) null else category
        )
    }

    fun clearSelection() {
        selection.value = SelectionBundle()
    }

    fun setZoomDpPerSecond(nextZoom: Float) {
        zoomDpPerSecond.value = nextZoom.coerceIn(24f, 140f)
    }

    // --- Media Import & Recording ---

    fun importMedia(uri: Uri, mediaType: MediaAssetType, targetAudioTrackId: String? = null) {
        val current = uiState.value.project ?: return
        viewModelScope.launch {
            isImportingMedia.value = true
            try {
                pushUndoSnapshot(current)
                val lowMem = uiState.value.preferences.lowMemoryMode
                val asset = mediaInspector.inspectAndCacheAsset(
                    projectId = current.id,
                    uri = uri,
                    expectedType = mediaType,
                    lowMemoryMode = lowMem
                )
                if (mediaType == MediaAssetType.AUDIO && targetAudioTrackId != null) {
                    val savedProject = projectRepository.addMediaAssetAndAppendClip(
                        projectId = current.id,
                        asset = asset,
                        appendToTimeline = false
                    ) ?: return@launch
                    val startMs = savedProject.audioClips
                        .filter { it.trackId == targetAudioTrackId }
                        .maxOfOrNull { it.timelineEndMs } ?: 0L
                    val audio = AudioClip(
                        id = UUID.randomUUID().toString(),
                        trackId = targetAudioTrackId,
                        mediaId = asset.id,
                        displayName = asset.displayName,
                        sourceUri = asset.uri,
                        sourceDurationMs = asset.durationMs.coerceAtLeast(1000L),
                        trimStartMs = 0L,
                        trimEndMs = asset.durationMs.coerceAtLeast(1000L),
                        timelineStartMs = startMs,
                        waveformPeaks = asset.waveformPeaks
                    )
                    persistProject(savedProject.copy(audioClips = savedProject.audioClips + audio))
                    selectAudioClip(audio.id)
                } else {
                    val updated = projectRepository.addMediaAssetAndAppendClip(
                        projectId = current.id,
                        asset = asset,
                        appendToTimeline = true
                    )
                    if (mediaType == MediaAssetType.VIDEO) {
                        ThumbnailCacheWorker.enqueue(
                            context = appContext,
                            mediaId = asset.id,
                            sourceUri = asset.uri,
                            trimStartMs = 0L,
                            trimEndMs = asset.durationMs,
                            lowMemoryMode = lowMem
                        )
                        updated?.videoClips?.lastOrNull()?.let { selectVideoClip(it.id) }
                    } else if (mediaType == MediaAssetType.AUDIO) {
                        updated?.audioClips?.lastOrNull()?.let { selectAudioClip(it.id) }
                    }
                }
                saveStatus.value = SaveStatus.SAVED
                snackbarMessage.value = "Added ${asset.displayName}"
            } catch (e: Exception) {
                snackbarMessage.value = "Media import failed: ${e.localizedMessage ?: "Unsupported format"}"
            } finally {
                isImportingMedia.value = false
            }
        }
    }

    fun importMediaOverlay(uri: Uri, mediaType: MediaAssetType) {
        val current = uiState.value.project ?: return
        viewModelScope.launch {
            isImportingMedia.value = true
            try {
                pushUndoSnapshot(current)
                val lowMem = uiState.value.preferences.lowMemoryMode
                val asset = mediaInspector.inspectAndCacheAsset(
                    projectId = current.id,
                    uri = uri,
                    expectedType = mediaType,
                    lowMemoryMode = lowMem
                )
                val updatedProj = projectRepository.addMediaAssetAndAppendClip(
                    projectId = current.id,
                    asset = asset,
                    appendToTimeline = false
                ) ?: current
                val overlay = MediaOverlayItem(
                    id = UUID.randomUUID().toString(),
                    trackId = "track_v2",
                    mediaType = mediaType,
                    sourceUri = asset.uri,
                    displayName = asset.displayName,
                    startMs = playerController.snapshot.value.currentTimelineMs,
                    durationMs = if (mediaType == MediaAssetType.IMAGE) 3500L else asset.durationMs.coerceIn(1500L, 12000L)
                )
                persistProject(updatedProj.copy(mediaOverlays = updatedProj.mediaOverlays + overlay))
                selectMediaOverlay(overlay.id)
                snackbarMessage.value = "Added ${overlay.displayName} to V2 Overlay"
            } catch (e: Exception) {
                snackbarMessage.value = "Overlay import failed: ${e.localizedMessage ?: "Error"}"
            } finally {
                isImportingMedia.value = false
            }
        }
    }

    fun startVoiceoverRecording() {
        playerController.pause()
        val result = audioRecorder.startRecording()
        if (result.isFailure) {
            snackbarMessage.value = "Microphone error: ${result.exceptionOrNull()?.localizedMessage ?: "Unavailable"}"
            return
        }
        recordingState.value = RecordingUiState(isRecording = true, elapsedMs = 0L, amplitude = 0.1f)
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            val started = System.currentTimeMillis()
            while (audioRecorder.isRecording) {
                recordingState.value = RecordingUiState(
                    isRecording = true,
                    elapsedMs = System.currentTimeMillis() - started,
                    amplitude = audioRecorder.currentAmplitudeNormalized()
                )
                delay(100L)
            }
        }
    }

    fun stopVoiceoverRecording() {
        recordingTickerJob?.cancel()
        val uri = audioRecorder.stopRecording()
        recordingState.value = RecordingUiState(isRecording = false)
        if (uri != null) {
            importMedia(uri, MediaAssetType.AUDIO, targetAudioTrackId = "track_a1")
        } else {
            snackbarMessage.value = "Recording discarded (empty audio)"
        }
    }

    fun appendAssetFromBin(asset: ImportedMediaAsset) {
        val current = uiState.value.project ?: return
        viewModelScope.launch {
            pushUndoSnapshot(current)
            val safeDuration = asset.durationMs.coerceAtLeast(1000L)
            val updated = when (asset.mediaType) {
                MediaAssetType.VIDEO -> {
                    val clip = TimelineClip(
                        id = UUID.randomUUID().toString(),
                        trackId = "track_v1",
                        mediaId = asset.id,
                        displayName = asset.displayName,
                        sourceUri = asset.uri,
                        sourceDurationMs = safeDuration,
                        trimStartMs = 0L,
                        trimEndMs = safeDuration,
                        thumbnailPath = asset.thumbnailPath
                    )
                    val packed = TimelineMath.packSequentialMainTrack(current.videoClips + clip)
                    selectVideoClip(clip.id)
                    current.copy(videoClips = packed)
                }

                MediaAssetType.AUDIO -> {
                    val trackId = if (current.audioClips.none { it.trackId == "track_a1" }) "track_a1" else "track_a2"
                    val startMs = current.audioClips
                        .filter { it.trackId == trackId }
                        .maxOfOrNull { it.timelineEndMs } ?: 0L
                    val audio = AudioClip(
                        id = UUID.randomUUID().toString(),
                        trackId = trackId,
                        mediaId = asset.id,
                        displayName = asset.displayName,
                        sourceUri = asset.uri,
                        sourceDurationMs = safeDuration,
                        trimStartMs = 0L,
                        trimEndMs = safeDuration,
                        timelineStartMs = startMs,
                        waveformPeaks = asset.waveformPeaks
                    )
                    selectAudioClip(audio.id)
                    current.copy(audioClips = current.audioClips + audio)
                }

                MediaAssetType.IMAGE -> {
                    val overlay = MediaOverlayItem(
                        id = UUID.randomUUID().toString(),
                        trackId = "track_v2",
                        mediaType = MediaAssetType.IMAGE,
                        sourceUri = asset.uri,
                        displayName = asset.displayName,
                        startMs = playerController.snapshot.value.currentTimelineMs,
                        durationMs = 3500L
                    )
                    selectMediaOverlay(overlay.id)
                    current.copy(mediaOverlays = current.mediaOverlays + overlay)
                }
            }
            persistProject(updated)
            snackbarMessage.value = "Inserted ${asset.displayName}"
        }
    }

    // --- Video Operations ---

    fun updateSelectedVideoClipTrim(newStartMs: Long, newEndMs: Long) {
        val current = uiState.value.project ?: return
        val target = uiState.value.selectedVideoClip ?: return
        if (isTrackLocked(current, target.trackId)) return

        val safeStart = newStartMs.coerceIn(0L, (target.sourceDurationMs - 300L).coerceAtLeast(0L))
        val safeEnd = newEndMs.coerceIn(safeStart + 300L, target.sourceDurationMs.coerceAtLeast(safeStart + 300L))
        if (safeStart == target.trimStartMs && safeEnd == target.trimEndMs) return

        pushUndoSnapshot(current)
        val updatedClips = current.videoClips.map {
            if (it.id == target.id) it.copy(trimStartMs = safeStart, trimEndMs = safeEnd) else it
        }
        filmstripsByClipId.value = filmstripsByClipId.value - target.id
        viewModelScope.launch {
            persistProject(current.copy(videoClips = TimelineMath.packSequentialMainTrack(updatedClips)))
        }
    }

    fun updateSelectedVideoClipProperties(transform: (TimelineClip) -> TimelineClip) {
        val current = uiState.value.project ?: return
        val target = uiState.value.selectedVideoClip ?: return
        if (isTrackLocked(current, target.trackId)) return

        pushUndoSnapshot(current)
        val updatedClips = current.videoClips.map {
            if (it.id == target.id) transform(it) else it
        }
        viewModelScope.launch {
            persistProject(current.copy(videoClips = TimelineMath.packSequentialMainTrack(updatedClips)))
        }
    }

    fun updateSelectedVideoClipEffects(effects: ClipEffectsSpec) {
        updateSelectedVideoClipProperties { it.copy(effects = effects) }
    }

    fun updateSelectedVideoClipTransition(transition: TransitionSpec) {
        updateSelectedVideoClipProperties { it.copy(transitionIn = transition) }
    }

    fun splitSelectedAtPlayhead() {
        val current = uiState.value.project ?: return
        val playheadMs = uiState.value.playerSnapshot.currentTimelineMs

        val selAudio = uiState.value.selectedAudioClip
        if (selAudio != null) {
            if (isTrackLocked(current, selAudio.trackId)) return
            val firstId = UUID.randomUUID().toString()
            val secondId = UUID.randomUUID().toString()
            val splitAudio = TimelineMath.splitAudioClipAt(
                clips = current.audioClips,
                clipId = selAudio.id,
                playheadMs = playheadMs,
                firstId = firstId,
                secondId = secondId
            )
            if (splitAudio == null) {
                snackbarMessage.value = "Move playhead inside the audio clip to split"
                return
            }
            pushUndoSnapshot(current)
            selectAudioClip(secondId)
            viewModelScope.launch {
                persistProject(current.copy(audioClips = splitAudio))
                snackbarMessage.value = "Audio clip split"
            }
            return
        }

        val targetVideo = uiState.value.selectedVideoClip ?: run {
            snackbarMessage.value = "Select a video or audio clip at playhead to split"
            return
        }
        if (isTrackLocked(current, targetVideo.trackId)) return

        val firstId = UUID.randomUUID().toString()
        val secondId = UUID.randomUUID().toString()
        val splitResult = TimelineMath.splitVideoClipAt(
            clips = current.videoClips,
            clipId = targetVideo.id,
            playheadMs = playheadMs,
            firstId = firstId,
            secondId = secondId
        )
        if (splitResult == null) {
            snackbarMessage.value = "Move playhead at least 0.3s inside the clip to split"
            return
        }
        pushUndoSnapshot(current)
        selectVideoClip(secondId)
        viewModelScope.launch {
            persistProject(current.copy(videoClips = splitResult))
            snackbarMessage.value = "Video clip split at playhead"
        }
    }

    fun freezeFrameAtPlayhead() {
        val current = uiState.value.project ?: return
        val target = uiState.value.selectedVideoClip ?: return
        if (isTrackLocked(current, target.trackId)) return

        val playheadMs = uiState.value.playerSnapshot.currentTimelineMs
        val relativeMs = (playheadMs - target.timelineStartMs).coerceIn(0L, target.effectiveDurationMs)
        val sourceTimeMs = (target.trimStartMs + (relativeMs * target.speed).toLong())
            .coerceIn(0L, target.sourceDurationMs)

        viewModelScope.launch {
            val framePath = mediaInspector.extractFreezeFrameToFile(target.sourceUri, sourceTimeMs)
            pushUndoSnapshot(current)
            val index = current.videoClips.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
            val freezeClip = TimelineClip(
                id = UUID.randomUUID().toString(),
                trackId = "track_v1",
                mediaId = target.mediaId,
                displayName = "${target.displayName} (Freeze)",
                sourceUri = target.sourceUri,
                sourceDurationMs = target.sourceDurationMs,
                trimStartMs = 0L,
                trimEndMs = 2000L,
                volume = 0f,
                speed = 1f,
                thumbnailPath = framePath ?: target.thumbnailPath,
                crop = target.crop,
                rotationDegrees = target.rotationDegrees,
                flipHorizontal = target.flipHorizontal,
                flipVertical = target.flipVertical,
                isFreezeFrame = true,
                freezeFrameSourceMs = sourceTimeMs,
                effects = target.effects
            )
            val mutable = current.videoClips.toMutableList()
            mutable.add(index + 1, freezeClip)
            val packed = TimelineMath.packSequentialMainTrack(mutable)
            selectVideoClip(freezeClip.id)
            persistProject(current.copy(videoClips = packed))
            snackbarMessage.value = "Inserted 2.0s freeze frame"
        }
    }

    fun duplicateSelectedVideoClip() {
        val current = uiState.value.project ?: return
        val original = uiState.value.selectedVideoClip ?: return
        if (isTrackLocked(current, original.trackId)) return

        val index = current.videoClips.indexOfFirst { it.id == original.id }
        if (index < 0) return

        pushUndoSnapshot(current)
        val copyClip = original.copy(id = UUID.randomUUID().toString())
        val mutable = current.videoClips.toMutableList()
        mutable.add(index + 1, copyClip)
        val packed = TimelineMath.packSequentialMainTrack(mutable)
        selectVideoClip(copyClip.id)
        viewModelScope.launch {
            persistProject(current.copy(videoClips = packed))
            snackbarMessage.value = "Clip duplicated"
        }
    }

    fun moveSelectedVideoClip(deltaIndex: Int) {
        val current = uiState.value.project ?: return
        val target = uiState.value.selectedVideoClip ?: return
        if (isTrackLocked(current, "track_v1")) return

        val mainClips = current.videoClips.filter { it.trackId == "track_v1" }.toMutableList()
        val otherClips = current.videoClips.filter { it.trackId != "track_v1" }
        val index = mainClips.indexOfFirst { it.id == target.id }
        if (index < 0) return

        val targetIndex = (index + deltaIndex).coerceIn(0, mainClips.lastIndex)
        if (targetIndex == index) return

        pushUndoSnapshot(current)
        val item = mainClips.removeAt(index)
        mainClips.add(targetIndex, item)
        val packed = TimelineMath.packSequentialMainTrack(mainClips + otherClips)
        viewModelScope.launch {
            persistProject(current.copy(videoClips = packed))
        }
    }

    // --- Audio Operations ---

    fun updateSelectedAudioClip(transform: (AudioClip) -> AudioClip) {
        val current = uiState.value.project ?: return
        val target = uiState.value.selectedAudioClip ?: return
        if (isTrackLocked(current, target.trackId)) return

        pushUndoSnapshot(current)
        val updatedAudio = current.audioClips.map {
            if (it.id == target.id) transform(it) else it
        }
        viewModelScope.launch {
            persistProject(current.copy(audioClips = updatedAudio))
        }
    }

    // --- Text & Subtitles ---

    fun addTextOverlay(isSubtitle: Boolean) {
        val current = uiState.value.project ?: return
        val trackId = if (isSubtitle) "track_t1" else "track_t2"
        if (isTrackLocked(current, trackId)) return

        pushUndoSnapshot(current)
        val item = TextOverlayItem(
            id = UUID.randomUUID().toString(),
            trackId = trackId,
            isSubtitle = isSubtitle,
            text = if (isSubtitle) "Subtitle caption" else "Studio Title",
            fontSizeSp = if (isSubtitle) 18f else 26f,
            posY = if (isSubtitle) 0.86f else 0.50f,
            startMs = playerController.snapshot.value.currentTimelineMs,
            durationMs = 3000L
        )
        selectTextOverlay(item.id)
        viewModelScope.launch {
            persistProject(current.copy(textOverlays = current.textOverlays + item))
            snackbarMessage.value = if (isSubtitle) "Added subtitle segment" else "Added text overlay"
        }
    }

    fun updateTextOverlay(updatedItem: TextOverlayItem) {
        val current = uiState.value.project ?: return
        if (isTrackLocked(current, updatedItem.trackId)) return

        pushUndoSnapshot(current)
        val next = current.textOverlays.map { if (it.id == updatedItem.id) updatedItem else it }
        viewModelScope.launch {
            persistProject(current.copy(textOverlays = next))
        }
    }

    // --- Media Overlays ---

    fun updateMediaOverlay(updatedItem: MediaOverlayItem) {
        val current = uiState.value.project ?: return
        if (isTrackLocked(current, updatedItem.trackId)) return

        pushUndoSnapshot(current)
        val next = current.mediaOverlays.map { if (it.id == updatedItem.id) updatedItem else it }
        viewModelScope.launch {
            persistProject(current.copy(mediaOverlays = next))
        }
    }

    // --- Keyframe Animation ---

    fun addKeyframeAtPlayhead(
        posX: Float,
        posY: Float,
        scale: Float,
        rotationDegrees: Float,
        opacity: Float
    ) {
        val target = uiState.value.selectedVideoClip ?: return
        val playheadMs = uiState.value.playerSnapshot.currentTimelineMs
        val offsetMs = (playheadMs - target.timelineStartMs).coerceIn(0L, target.effectiveDurationMs)

        updateSelectedVideoClipProperties { clip ->
            val existingIdx = clip.keyframes.indexOfFirst { kotlin.math.abs(it.offsetMs - offsetMs) < 120L }
            val nextList = clip.keyframes.toMutableList()
            val kf = KeyframeSpec(
                id = if (existingIdx >= 0) nextList[existingIdx].id else UUID.randomUUID().toString(),
                offsetMs = offsetMs,
                posX = posX,
                posY = posY,
                scale = scale,
                rotationDegrees = rotationDegrees,
                opacity = opacity
            )
            if (existingIdx >= 0) {
                nextList[existingIdx] = kf
            } else {
                nextList.add(kf)
            }
            clip.copy(keyframes = nextList.sortedBy { it.offsetMs })
        }
        snackbarMessage.value = "Keyframe saved at ${offsetMs}ms"
    }

    fun deleteKeyframe(keyframeId: String) {
        updateSelectedVideoClipProperties { clip ->
            clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
        }
    }

    // --- Delete Selected Item (Video / Audio / Text / Overlay) ---

    fun deleteSelectedClip() {
        val current = uiState.value.project ?: return
        val sel = selection.value

        when {
            sel.videoClipId != null -> {
                val target = current.videoClips.firstOrNull { it.id == sel.videoClipId } ?: return
                if (isTrackLocked(current, target.trackId)) return
                pushUndoSnapshot(current)
                val remaining = TimelineMath.packSequentialMainTrack(current.videoClips.filterNot { it.id == target.id })
                clearSelection()
                viewModelScope.launch {
                    persistProject(current.copy(videoClips = remaining))
                    snackbarMessage.value = "Deleted video clip"
                }
            }

            sel.audioClipId != null -> {
                val target = current.audioClips.firstOrNull { it.id == sel.audioClipId } ?: return
                if (isTrackLocked(current, target.trackId)) return
                pushUndoSnapshot(current)
                val remaining = current.audioClips.filterNot { it.id == target.id }
                clearSelection()
                viewModelScope.launch {
                    persistProject(current.copy(audioClips = remaining))
                    snackbarMessage.value = "Deleted audio clip"
                }
            }

            sel.textOverlayId != null -> {
                val target = current.textOverlays.firstOrNull { it.id == sel.textOverlayId } ?: return
                if (isTrackLocked(current, target.trackId)) return
                pushUndoSnapshot(current)
                val remaining = current.textOverlays.filterNot { it.id == target.id }
                clearSelection()
                viewModelScope.launch {
                    persistProject(current.copy(textOverlays = remaining))
                    snackbarMessage.value = "Deleted text item"
                }
            }

            sel.mediaOverlayId != null -> {
                val target = current.mediaOverlays.firstOrNull { it.id == sel.mediaOverlayId } ?: return
                if (isTrackLocked(current, target.trackId)) return
                pushUndoSnapshot(current)
                val remaining = current.mediaOverlays.filterNot { it.id == target.id }
                clearSelection()
                viewModelScope.launch {
                    persistProject(current.copy(mediaOverlays = remaining))
                    snackbarMessage.value = "Deleted overlay item"
                }
            }
        }
    }

    // --- Track Controls & Persistence ---

    fun toggleTrackMute(trackId: String) {
        val current = uiState.value.project ?: return
        val nextTracks = current.tracks.map {
            if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it
        }
        viewModelScope.launch {
            persistProject(current.copy(tracks = nextTracks))
        }
    }

    fun toggleTrackLock(trackId: String) {
        val current = uiState.value.project ?: return
        val nextTracks = current.tracks.map {
            if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it
        }
        viewModelScope.launch {
            persistProject(current.copy(tracks = nextTracks))
        }
    }

    fun renameProject(newTitle: String) {
        viewModelScope.launch {
            projectRepository.renameProject(projectId, newTitle)
            saveStatus.value = SaveStatus.SAVED
        }
    }

    fun saveNow() {
        val current = uiState.value.project ?: return
        viewModelScope.launch {
            persistProject(current)
            snackbarMessage.value = "Project saved"
        }
    }

    fun undoLastEdit() {
        val current = uiState.value.project ?: return
        val stack = undoStack.value
        if (stack.isEmpty()) return
        val previous = stack.last()
        undoStack.value = stack.dropLast(1)
        redoStack.value = (redoStack.value + current).takeLast(20)
        viewModelScope.launch {
            persistProject(previous)
            snackbarMessage.value = "Undid edit"
        }
    }

    fun redoLastEdit() {
        val current = uiState.value.project ?: return
        val stack = redoStack.value
        if (stack.isEmpty()) return
        val next = stack.last()
        redoStack.value = stack.dropLast(1)
        undoStack.value = (undoStack.value + current).takeLast(20)
        viewModelScope.launch {
            persistProject(next)
            snackbarMessage.value = "Redid edit"
        }
    }

    // --- Real Media3 Transformer Export ---

    fun startExport(resolution: ExportResolution) {
        val current = uiState.value.project ?: return
        playerController.pause()
        exportManager.startExport(current, resolution)
    }

    fun cancelExport() {
        exportManager.cancelExport()
    }

    fun resetExportState() {
        exportManager.resetState()
    }

    fun saveExportedFileToUri(sourceFile: File, targetUri: Uri) {
        val result = exportManager.copyExportToDocumentUri(sourceFile, targetUri)
        snackbarMessage.value = if (result.isSuccess) {
            "Exported video saved to device storage"
        } else {
            "Save failed: ${result.exceptionOrNull()?.localizedMessage ?: "Error"}"
        }
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    private fun isTrackLocked(project: VideoProject, trackId: String): Boolean {
        val locked = project.tracks.firstOrNull { it.id == trackId }?.isLocked == true
        if (locked) snackbarMessage.value = "Track is locked"
        return locked
    }

    private fun pushUndoSnapshot(snapshot: VideoProject) {
        undoStack.value = (undoStack.value + snapshot).takeLast(20)
        redoStack.value = emptyList()
        saveStatus.value = SaveStatus.MODIFIED
    }

    private suspend fun persistProject(project: VideoProject) {
        saveStatus.value = SaveStatus.SAVING
        projectRepository.saveProject(project)
        saveStatus.value = SaveStatus.SAVED
    }

    override fun onCleared() {
        autosaveJob?.cancel()
        recordingTickerJob?.cancel()
        audioRecorder.release()
        exportManager.cancelExport()
        playerController.release()
        super.onCleared()
    }

    class Factory(
        private val projectId: String,
        private val projectRepository: ProjectRepository,
        private val preferencesRepository: StudioPreferencesRepository,
        private val mediaInspector: MediaMetadataInspector,
        private val audioRecorder: AudioRecorderManager,
        private val exportManager: VideoExportManager,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(
                projectId = projectId,
                projectRepository = projectRepository,
                preferencesRepository = preferencesRepository,
                mediaInspector = mediaInspector,
                audioRecorder = audioRecorder,
                exportManager = exportManager,
                appContext = appContext
            ) as T
        }
    }
}
