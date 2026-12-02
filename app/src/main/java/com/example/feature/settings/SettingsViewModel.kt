package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.media.MediaMetadataInspector
import com.example.core.model.ProjectAspectRatio
import com.example.core.model.StudioPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val preferences: StudioPreferences = StudioPreferences(),
    val cacheSizeBytes: Long = 0L,
    val lastFeedback: String? = null
)

class SettingsViewModel(
    private val preferencesRepository: StudioPreferencesRepository,
    private val mediaInspector: MediaMetadataInspector
) : ViewModel() {

    private val cacheSizeBytes = MutableStateFlow(0L)
    private val lastFeedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        cacheSizeBytes,
        lastFeedback
    ) { prefs, cacheBytes, feedback ->
        SettingsUiState(
            preferences = prefs,
            cacheSizeBytes = cacheBytes,
            lastFeedback = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SettingsUiState()
    )

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            cacheSizeBytes.value = withContext(Dispatchers.IO) {
                mediaInspector.getThumbnailCacheSizeBytes()
            }
        }
    }

    fun setLowMemoryMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLowMemoryMode(enabled) }
    }

    fun setAutosaveIntervalSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setAutosaveIntervalSeconds(seconds) }
    }

    fun setDefaultAspectRatio(ratio: ProjectAspectRatio) {
        viewModelScope.launch { preferencesRepository.setDefaultAspectRatio(ratio) }
    }

    fun setDefaultFps(fps: Int) {
        viewModelScope.launch { preferencesRepository.setDefaultFps(fps) }
    }

    fun setShowTimecodeFrames(showFrames: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowTimecodeFrames(showFrames) }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                mediaInspector.clearThumbnailCache()
            }
            cacheSizeBytes.value = 0L
            lastFeedback.value = "Cleared ${com.example.core.ui.TimecodeFormatter.formatFileSize(freed)} of thumbnail cache"
        }
    }

    class Factory(
        private val preferencesRepository: StudioPreferencesRepository,
        private val mediaInspector: MediaMetadataInspector
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(preferencesRepository, mediaInspector) as T
        }
    }
}
