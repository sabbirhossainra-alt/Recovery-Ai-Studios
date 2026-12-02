package com.example.core.di

import android.app.Application
import android.content.Context
import com.example.core.ai.FirebaseGeminiSmartCutProvider
import com.example.core.ai.LocalMediaAnalyzer
import com.example.core.ai.SmartCutAiProvider
import com.example.core.data.db.RecoveryDatabase
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.data.repository.ProjectRepository
import com.example.core.data.repository.RoomProjectRepository
import com.example.core.media.AudioRecorderManager
import com.example.core.media.MediaMetadataInspector
import com.example.core.media.VideoExportManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: RecoveryDatabase by lazy {
        RecoveryDatabase.getInstance(appContext)
    }

    val projectRepository: ProjectRepository by lazy {
        RoomProjectRepository(
            projectDao = database.projectDao(),
            mediaAssetDao = database.mediaAssetDao()
        )
    }

    val preferencesRepository: StudioPreferencesRepository by lazy {
        StudioPreferencesRepository(appContext)
    }

    val mediaInspector: MediaMetadataInspector by lazy {
        MediaMetadataInspector(appContext)
    }

    val localMediaAnalyzer: LocalMediaAnalyzer by lazy {
        LocalMediaAnalyzer(appContext)
    }

    val smartCutAiProvider: SmartCutAiProvider by lazy {
        FirebaseGeminiSmartCutProvider(appContext)
    }

    fun createAudioRecorderManager(): AudioRecorderManager = AudioRecorderManager(appContext)

    fun createVideoExportManager(): VideoExportManager = VideoExportManager(appContext)
}

class RecoveryApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
