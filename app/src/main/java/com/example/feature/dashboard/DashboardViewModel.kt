package com.example.feature.dashboard

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.data.repository.ProjectRepository
import com.example.core.media.MediaMetadataInspector
import com.example.core.media.ThumbnailCacheWorker
import com.example.core.model.MediaAssetType
import com.example.core.model.ProjectAspectRatio
import com.example.core.model.StudioPreferences
import com.example.core.model.VideoProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val projects: List<VideoProject> = emptyList(),
    val preferences: StudioPreferences = StudioPreferences(),
    val isImporting: Boolean = false,
    val statusMessage: String? = null
)

class DashboardViewModel(
    private val projectRepository: ProjectRepository,
    preferencesRepository: StudioPreferencesRepository,
    private val mediaInspector: MediaMetadataInspector,
    private val appContext: Context
) : ViewModel() {

    private val isImporting = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        projectRepository.observeAllProjects(),
        preferencesRepository.preferencesFlow,
        isImporting,
        statusMessage
    ) { projects, prefs, importing, message ->
        DashboardUiState(
            projects = projects,
            preferences = prefs,
            isImporting = importing,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardUiState()
    )

    fun createProject(
        title: String,
        aspectRatio: ProjectAspectRatio,
        fps: Int,
        rightsNote: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val created = projectRepository.createProject(
                title = title,
                aspectRatio = aspectRatio,
                targetFps = fps,
                sourceRightsNote = rightsNote
            )
            onCreated(created.id)
        }
    }

    fun importMediaIntoNewProject(
        uri: Uri,
        mediaType: MediaAssetType,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            isImporting.value = true
            try {
                val prefs = uiState.value.preferences
                val initialTitle = when (mediaType) {
                    MediaAssetType.VIDEO -> "Video Sequence"
                    MediaAssetType.AUDIO -> "Narration Project"
                    MediaAssetType.IMAGE -> "Visual Cut"
                }
                val project = projectRepository.createProject(
                    title = initialTitle,
                    aspectRatio = prefs.defaultAspectRatio,
                    targetFps = prefs.defaultFps
                )
                val asset = mediaInspector.inspectAndCacheAsset(
                    projectId = project.id,
                    uri = uri,
                    expectedType = mediaType,
                    lowMemoryMode = prefs.lowMemoryMode
                )
                val cleanTitle = asset.displayName
                    .substringBeforeLast('.')
                    .take(28)
                    .ifBlank { initialTitle }
                projectRepository.renameProject(project.id, cleanTitle)
                projectRepository.addMediaAssetAndAppendClip(project.id, asset, appendToTimeline = true)

                if (mediaType == MediaAssetType.VIDEO) {
                    ThumbnailCacheWorker.enqueue(
                        context = appContext,
                        mediaId = asset.id,
                        sourceUri = asset.uri,
                        trimStartMs = 0L,
                        trimEndMs = asset.durationMs,
                        lowMemoryMode = prefs.lowMemoryMode
                    )
                }
                onReady(project.id)
            } catch (e: Exception) {
                statusMessage.value = "Import failed: ${e.localizedMessage ?: "Unsupported file"}"
            } finally {
                isImporting.value = false
            }
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        viewModelScope.launch {
            projectRepository.renameProject(projectId, newTitle)
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.duplicateProject(projectId)
            statusMessage.value = "Project duplicated"
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
            statusMessage.value = "Project removed"
        }
    }

    fun updateRightsNote(projectId: String, note: String) {
        viewModelScope.launch {
            projectRepository.updateRightsNote(projectId, note)
            statusMessage.value = "Source rights note updated"
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    class Factory(
        private val projectRepository: ProjectRepository,
        private val preferencesRepository: StudioPreferencesRepository,
        private val mediaInspector: MediaMetadataInspector,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                projectRepository = projectRepository,
                preferencesRepository = preferencesRepository,
                mediaInspector = mediaInspector,
                appContext = appContext
            ) as T
        }
    }
}
