package com.example.feature.ai

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.LocalMediaAnalyzer
import com.example.core.ai.MovieSceneIndexItem
import com.example.core.ai.NarrationSegment
import com.example.core.ai.SmartClipSuggestion
import com.example.core.ai.SmartCutAiProvider
import com.example.core.ai.SuggestionStatus
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.data.repository.ProjectRepository
import com.example.core.media.MediaMetadataInspector
import com.example.core.model.AudioClip
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.MediaAssetType
import com.example.core.model.StudioPreferences
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.model.VideoProject
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiStudioUiState(
    val projects: List<VideoProject> = emptyList(),
    val selectedProjectId: String? = null,
    val preferences: StudioPreferences = StudioPreferences(),
    val movieAsset: ImportedMediaAsset? = null,
    val voiceoverAsset: ImportedMediaAsset? = null,
    val narrationSegments: List<NarrationSegment> = emptyList(),
    val scenes: List<MovieSceneIndexItem> = emptyList(),
    val sceneSearchQuery: String = "",
    val suggestions: List<SmartClipSuggestion> = emptyList(),
    val isImportingMovie: Boolean = false,
    val isImportingVoiceover: Boolean = false,
    val isTranscribing: Boolean = false,
    val isAnalyzingScenes: Boolean = false,
    val isMatching: Boolean = false,
    val regeneratingSuggestionId: String? = null,
    val previewingSuggestionId: String? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val selectedProject: VideoProject?
        get() = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()

    val filteredScenes: List<MovieSceneIndexItem>
        get() {
            val q = sceneSearchQuery.trim().lowercase()
            if (q.isEmpty()) return scenes
            return scenes.filter { s ->
                s.description.lowercase().contains(q) ||
                    s.emotionalTone.lowercase().contains(q) ||
                    s.tags.any { it.lowercase().contains(q) }
            }
        }

    val acceptedSuggestions: List<SmartClipSuggestion>
        get() = suggestions.filter { it.status == SuggestionStatus.ACCEPTED }
}

private data class AiWorkingState(
    val selectedProjectId: String? = null,
    val movieAsset: ImportedMediaAsset? = null,
    val voiceoverAsset: ImportedMediaAsset? = null,
    val narrationSegments: List<NarrationSegment> = emptyList(),
    val scenes: List<MovieSceneIndexItem> = emptyList(),
    val sceneSearchQuery: String = "",
    val suggestions: List<SmartClipSuggestion> = emptyList(),
    val isImportingMovie: Boolean = false,
    val isImportingVoiceover: Boolean = false,
    val isTranscribing: Boolean = false,
    val isAnalyzingScenes: Boolean = false,
    val isMatching: Boolean = false,
    val regeneratingSuggestionId: String? = null,
    val previewingSuggestionId: String? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class AiStudioViewModel(
    private val projectRepository: ProjectRepository,
    preferencesRepository: StudioPreferencesRepository,
    private val mediaInspector: MediaMetadataInspector,
    private val localMediaAnalyzer: LocalMediaAnalyzer,
    private val smartCutAiProvider: SmartCutAiProvider,
    private val appContext: Context
) : ViewModel() {

    private val work = MutableStateFlow(AiWorkingState())

    val uiState: StateFlow<AiStudioUiState> = combine(
        projectRepository.observeAllProjects(),
        preferencesRepository.preferencesFlow,
        work
    ) { projects, prefs, w ->
        val activeProj = projects.firstOrNull { it.id == w.selectedProjectId } ?: projects.firstOrNull()
        val resolvedMovie = w.movieAsset ?: activeProj?.mediaAssets?.lastOrNull { it.mediaType == MediaAssetType.VIDEO }
        val resolvedVoice = w.voiceoverAsset ?: activeProj?.mediaAssets?.lastOrNull { it.mediaType == MediaAssetType.AUDIO }

        AiStudioUiState(
            projects = projects,
            selectedProjectId = activeProj?.id,
            preferences = prefs,
            movieAsset = resolvedMovie,
            voiceoverAsset = resolvedVoice,
            narrationSegments = w.narrationSegments,
            scenes = w.scenes,
            sceneSearchQuery = w.sceneSearchQuery,
            suggestions = w.suggestions,
            isImportingMovie = w.isImportingMovie,
            isImportingVoiceover = w.isImportingVoiceover,
            isTranscribing = w.isTranscribing,
            isAnalyzingScenes = w.isAnalyzingScenes,
            isMatching = w.isMatching,
            regeneratingSuggestionId = w.regeneratingSuggestionId,
            previewingSuggestionId = w.previewingSuggestionId,
            errorMessage = w.errorMessage,
            statusMessage = w.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AiStudioUiState()
    )

    fun selectProject(projectId: String) {
        work.value = work.value.copy(
            selectedProjectId = projectId,
            movieAsset = null,
            voiceoverAsset = null,
            narrationSegments = emptyList(),
            scenes = emptyList(),
            suggestions = emptyList(),
            errorMessage = null
        )
    }

    private suspend fun ensureActiveProjectId(): String {
        val current = uiState.value.selectedProject
        if (current != null) return current.id
        val prefs = uiState.value.preferences
        val created = projectRepository.createProject(
            title = "AI Smart Cut",
            aspectRatio = prefs.defaultAspectRatio,
            targetFps = prefs.defaultFps
        )
        work.value = work.value.copy(selectedProjectId = created.id)
        return created.id
    }

    // --- Step 1: Import Movie ---

    fun importMovie(uri: Uri) {
        viewModelScope.launch {
            work.value = work.value.copy(isImportingMovie = true, errorMessage = null)
            try {
                val projectId = ensureActiveProjectId()
                val lowMem = uiState.value.preferences.lowMemoryMode
                val asset = mediaInspector.inspectAndCacheAsset(
                    projectId = projectId,
                    uri = uri,
                    expectedType = MediaAssetType.VIDEO,
                    lowMemoryMode = lowMem
                )
                projectRepository.addMediaAssetAndAppendClip(projectId, asset, appendToTimeline = false)
                work.value = work.value.copy(
                    movieAsset = asset,
                    scenes = emptyList(),
                    suggestions = emptyList(),
                    statusMessage = "Loaded movie: ${asset.displayName}"
                )
            } catch (e: Exception) {
                work.value = work.value.copy(errorMessage = "Movie import failed: ${e.localizedMessage ?: "Unsupported file"}")
            } finally {
                work.value = work.value.copy(isImportingMovie = false)
            }
        }
    }

    // --- Step 2: Import Voiceover + Local Speech/Silence + Gemini Transcription ---

    fun importVoiceover(uri: Uri) {
        viewModelScope.launch {
            work.value = work.value.copy(isImportingVoiceover = true, errorMessage = null)
            try {
                val projectId = ensureActiveProjectId()
                val lowMem = uiState.value.preferences.lowMemoryMode
                val asset = mediaInspector.inspectAndCacheAsset(
                    projectId = projectId,
                    uri = uri,
                    expectedType = MediaAssetType.AUDIO,
                    lowMemoryMode = lowMem
                )
                projectRepository.addMediaAssetAndAppendClip(projectId, asset, appendToTimeline = false)
                val segments = localMediaAnalyzer.detectSpeechSegments(uri, asset.durationMs)
                work.value = work.value.copy(
                    voiceoverAsset = asset,
                    narrationSegments = segments,
                    suggestions = emptyList(),
                    statusMessage = "Detected ${segments.size} speech interval(s) in ${asset.displayName}"
                )
            } catch (e: Exception) {
                work.value = work.value.copy(errorMessage = "Voiceover import failed: ${e.localizedMessage ?: "Error"}")
            } finally {
                work.value = work.value.copy(isImportingVoiceover = false)
            }
        }
    }

    fun analyzeExistingVoiceoverSpeech() {
        val asset = uiState.value.voiceoverAsset ?: return
        viewModelScope.launch {
            work.value = work.value.copy(isImportingVoiceover = true, errorMessage = null)
            try {
                val segments = localMediaAnalyzer.detectSpeechSegments(Uri.parse(asset.uri), asset.durationMs)
                work.value = work.value.copy(
                    narrationSegments = segments,
                    statusMessage = "Detected ${segments.size} speech segment(s)"
                )
            } catch (e: Exception) {
                work.value = work.value.copy(errorMessage = "Speech detection failed: ${e.localizedMessage ?: "Error"}")
            } finally {
                work.value = work.value.copy(isImportingVoiceover = false)
            }
        }
    }

    fun transcribeVoiceoverWithGemini() {
        val asset = uiState.value.voiceoverAsset ?: run {
            work.value = work.value.copy(errorMessage = "Import a voiceover file first.")
            return
        }
        viewModelScope.launch {
            work.value = work.value.copy(isTranscribing = true, errorMessage = null)
            val baseSegments = work.value.narrationSegments.ifEmpty {
                localMediaAnalyzer.detectSpeechSegments(Uri.parse(asset.uri), asset.durationMs)
            }
            val result = smartCutAiProvider.transcribeVoiceover(
                audioUri = Uri.parse(asset.uri),
                mimeType = asset.mimeType,
                detectedSegments = baseSegments
            )
            result.onSuccess { transcribed ->
                work.value = work.value.copy(
                    narrationSegments = transcribed,
                    isTranscribing = false,
                    statusMessage = "Gemini transcribed ${transcribed.size} narration sentence(s)"
                )
            }.onFailure { err ->
                work.value = work.value.copy(
                    narrationSegments = baseSegments,
                    isTranscribing = false,
                    errorMessage = "Gemini Transcription Error: ${err.localizedMessage ?: "Request failed"}"
                )
            }
        }
    }

    fun updateNarrationSegmentText(segmentId: String, newText: String) {
        work.value = work.value.copy(
            narrationSegments = work.value.narrationSegments.map {
                if (it.id == segmentId) it.copy(text = newText) else it
            }
        )
    }

    // --- Step 3: Analyze Movie Scenes ---

    fun analyzeMovieScenes(enrichWithGemini: Boolean = true) {
        val asset = uiState.value.movieAsset ?: run {
            work.value = work.value.copy(errorMessage = "Import a movie file first.")
            return
        }
        viewModelScope.launch {
            work.value = work.value.copy(isAnalyzingScenes = true, errorMessage = null)
            val localScenes = localMediaAnalyzer.analyzeMovieScenes(
                videoUri = Uri.parse(asset.uri),
                totalDurationMs = asset.durationMs,
                lowMemoryMode = uiState.value.preferences.lowMemoryMode
            )
            work.value = work.value.copy(scenes = localScenes)

            if (enrichWithGemini) {
                val aiResult = smartCutAiProvider.describeMovieScenes(localScenes)
                aiResult.onSuccess { described ->
                    work.value = work.value.copy(
                        scenes = described,
                        isAnalyzingScenes = false,
                        statusMessage = "Indexed & described ${described.size} scenes with Gemini"
                    )
                }.onFailure { err ->
                    work.value = work.value.copy(
                        isAnalyzingScenes = false,
                        errorMessage = "Local scene index ready (${localScenes.size} scenes), but Gemini Vision analysis failed: ${err.localizedMessage ?: "Error"}"
                    )
                }
            } else {
                work.value = work.value.copy(
                    isAnalyzingScenes = false,
                    statusMessage = "Indexed ${localScenes.size} local scenes"
                )
            }
        }
    }

    fun updateSceneSearchQuery(query: String) {
        work.value = work.value.copy(sceneSearchQuery = query)
    }

    // --- Step 4 & 5: Semantic Matching & Smart Cut Proposal ---

    fun generateSmartCutProposals() {
        val movie = uiState.value.movieAsset ?: run {
            work.value = work.value.copy(errorMessage = "Import a movie before matching.")
            return
        }
        val segments = work.value.narrationSegments
        val scenes = work.value.scenes
        if (segments.isEmpty()) {
            work.value = work.value.copy(errorMessage = "Run voiceover analysis / transcription first.")
            return
        }
        if (scenes.isEmpty()) {
            work.value = work.value.copy(errorMessage = "Analyze movie scenes first.")
            return
        }

        viewModelScope.launch {
            work.value = work.value.copy(isMatching = true, errorMessage = null)
            val result = smartCutAiProvider.matchNarrationToScenes(
                videoUri = movie.uri,
                narrationSegments = segments,
                scenes = scenes
            )
            result.onSuccess { proposed ->
                work.value = work.value.copy(
                    suggestions = proposed,
                    isMatching = false,
                    statusMessage = "Generated ${proposed.size} Smart Cut clip proposals"
                )
            }.onFailure { err ->
                work.value = work.value.copy(
                    isMatching = false,
                    errorMessage = "Gemini Semantic Match failed: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    // --- Step 6: Review Controls ---

    fun setSuggestionStatus(suggestionId: String, status: SuggestionStatus) {
        work.value = work.value.copy(
            suggestions = work.value.suggestions.map {
                if (it.id == suggestionId) it.copy(status = status) else it
            }
        )
    }

    fun acceptAllSuggestions() {
        work.value = work.value.copy(
            suggestions = work.value.suggestions.map { it.copy(status = SuggestionStatus.ACCEPTED) },
            statusMessage = "Accepted all proposed clips"
        )
    }

    fun adjustSuggestionTiming(suggestionId: String, newStartMs: Long, newEndMs: Long) {
        val maxDur = uiState.value.movieAsset?.durationMs ?: Long.MAX_VALUE
        val safeStart = newStartMs.coerceIn(0L, (maxDur - 500L).coerceAtLeast(0L))
        val safeEnd = newEndMs.coerceIn(safeStart + 500L, maxDur.coerceAtLeast(safeStart + 500L))
        work.value = work.value.copy(
            suggestions = work.value.suggestions.map {
                if (it.id == suggestionId) it.copy(sourceStartMs = safeStart, sourceEndMs = safeEnd) else it
            }
        )
    }

    fun replaceSuggestionWithScene(suggestionId: String, scene: MovieSceneIndexItem) {
        work.value = work.value.copy(
            suggestions = work.value.suggestions.map { item ->
                if (item.id == suggestionId) {
                    val targetSpan = item.suggestedDurationMs.coerceIn(1500L, scene.durationMs)
                    item.copy(
                        sceneId = scene.id,
                        sourceStartMs = scene.startMs,
                        sourceEndMs = (scene.startMs + targetSpan).coerceAtMost(scene.endMs),
                        sceneDescription = scene.description,
                        thumbnailPath = scene.thumbnailPath,
                        reason = "Manually replaced with Scene ${scene.index + 1}",
                        status = SuggestionStatus.ACCEPTED
                    )
                } else item
            },
            statusMessage = "Replaced clip with Scene ${scene.index + 1}"
        )
    }

    fun regenerateSuggestion(suggestionId: String) {
        val movie = uiState.value.movieAsset ?: return
        val current = work.value.suggestions.firstOrNull { it.id == suggestionId } ?: return
        val segment = work.value.narrationSegments.firstOrNull { it.id == current.narrationSegmentId } ?: return
        val scenes = work.value.scenes
        if (scenes.isEmpty()) return

        viewModelScope.launch {
            work.value = work.value.copy(regeneratingSuggestionId = suggestionId, errorMessage = null)
            val result = smartCutAiProvider.regenerateSuggestion(
                videoUri = movie.uri,
                segment = segment,
                scenes = scenes,
                excludedSceneIds = setOf(current.sceneId)
            )
            result.onSuccess { replacement ->
                work.value = work.value.copy(
                    suggestions = work.value.suggestions.map {
                        if (it.id == suggestionId) replacement.copy(id = current.id, status = SuggestionStatus.PENDING) else it
                    },
                    regeneratingSuggestionId = null,
                    statusMessage = "Regenerated alternative scene match"
                )
            }.onFailure { err ->
                work.value = work.value.copy(
                    regeneratingSuggestionId = null,
                    errorMessage = "Regenerate failed: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun togglePreviewSuggestion(suggestionId: String?) {
        work.value = work.value.copy(
            previewingSuggestionId = if (work.value.previewingSuggestionId == suggestionId) null else suggestionId
        )
    }

    // --- Step 7: Assemble Accepted Clips into Timeline ---

    fun assembleAcceptedIntoTimeline(onAssembled: (projectId: String) -> Unit) {
        val project = uiState.value.selectedProject ?: return
        val movie = uiState.value.movieAsset ?: return
        val accepted = uiState.value.acceptedSuggestions
        if (accepted.isEmpty()) {
            work.value = work.value.copy(errorMessage = "Accept at least one Smart Cut suggestion to assemble onto the timeline.")
            return
        }

        viewModelScope.launch {
            val videoClips = accepted.mapIndexed { idx, sug ->
                TimelineClip(
                    id = UUID.randomUUID().toString(),
                    trackId = "track_v1",
                    mediaId = movie.id,
                    displayName = "AI Cut ${idx + 1}: ${sug.sceneId}",
                    sourceUri = sug.sourceVideoUri,
                    sourceDurationMs = movie.durationMs.coerceAtLeast(sug.sourceEndMs),
                    trimStartMs = sug.sourceStartMs,
                    trimEndMs = sug.sourceEndMs,
                    volume = 0f, // Mute movie dialog beneath voiceover by default; user can adjust in Editor
                    thumbnailPath = sug.thumbnailPath ?: movie.thumbnailPath
                )
            }
            val packedVideo = TimelineMath.packSequentialMainTrack(videoClips)

            val voiceAsset = uiState.value.voiceoverAsset
            val updatedAudio = if (voiceAsset != null) {
                val existingOther = project.audioClips.filterNot { it.mediaId == voiceAsset.id && it.trackId == "track_a1" }
                val syncedVoice = AudioClip(
                    id = UUID.randomUUID().toString(),
                    trackId = "track_a1",
                    mediaId = voiceAsset.id,
                    displayName = voiceAsset.displayName,
                    sourceUri = voiceAsset.uri,
                    sourceDurationMs = voiceAsset.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = voiceAsset.durationMs,
                    timelineStartMs = 0L,
                    waveformPeaks = voiceAsset.waveformPeaks
                )
                existingOther + syncedVoice
            } else {
                project.audioClips
            }

            val updatedProject = project.copy(
                videoClips = packedVideo,
                audioClips = updatedAudio,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            projectRepository.saveProject(updatedProject)
            work.value = work.value.copy(statusMessage = "Assembled ${packedVideo.size} AI Smart Cuts into timeline")
            onAssembled(updatedProject.id)
        }
    }

    fun clearMessages() {
        work.value = work.value.copy(errorMessage = null, statusMessage = null)
    }

    class Factory(
        private val projectRepository: ProjectRepository,
        private val preferencesRepository: StudioPreferencesRepository,
        private val mediaInspector: MediaMetadataInspector,
        private val localMediaAnalyzer: LocalMediaAnalyzer,
        private val smartCutAiProvider: SmartCutAiProvider,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiStudioViewModel(
                projectRepository = projectRepository,
                preferencesRepository = preferencesRepository,
                mediaInspector = mediaInspector,
                localMediaAnalyzer = localMediaAnalyzer,
                smartCutAiProvider = smartCutAiProvider,
                appContext = appContext
            ) as T
        }
    }
}
