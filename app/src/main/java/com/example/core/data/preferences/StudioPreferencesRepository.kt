package com.example.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.ProjectAspectRatio
import com.example.core.model.StudioPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "recovery_studio_preferences"
)

class StudioPreferencesRepository(private val context: Context) {

    private object Keys {
        val LOW_MEMORY_MODE = booleanPreferencesKey("low_memory_mode")
        val AUTOSAVE_INTERVAL = intPreferencesKey("autosave_interval_seconds")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val SHOW_TIMECODE_FRAMES = booleanPreferencesKey("show_timecode_frames")
        val PREFERRED_AI_PROVIDER = stringPreferencesKey("preferred_ai_provider")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        val aspectName = prefs[Keys.DEFAULT_ASPECT_RATIO] ?: ProjectAspectRatio.LANDSCAPE_16_9.name
        val aspect = runCatching { ProjectAspectRatio.valueOf(aspectName) }
            .getOrDefault(ProjectAspectRatio.LANDSCAPE_16_9)
        StudioPreferences(
            lowMemoryMode = prefs[Keys.LOW_MEMORY_MODE] ?: false,
            autosaveIntervalSeconds = prefs[Keys.AUTOSAVE_INTERVAL] ?: 30,
            defaultAspectRatio = aspect,
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            showTimecodeFrames = prefs[Keys.SHOW_TIMECODE_FRAMES] ?: true,
            preferredAiProvider = prefs[Keys.PREFERRED_AI_PROVIDER] ?: "On-Device + Gemini (Phase 4)"
        )
    }

    suspend fun setLowMemoryMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.LOW_MEMORY_MODE] = enabled }
    }

    suspend fun setAutosaveIntervalSeconds(seconds: Int) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE_INTERVAL] = seconds }
    }

    suspend fun setDefaultAspectRatio(aspectRatio: ProjectAspectRatio) {
        context.studioDataStore.edit { it[Keys.DEFAULT_ASPECT_RATIO] = aspectRatio.name }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
    }

    suspend fun setShowTimecodeFrames(showFrames: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_TIMECODE_FRAMES] = showFrames }
    }
}
