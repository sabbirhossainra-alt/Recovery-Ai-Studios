package com.example.core.media

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

class ThumbnailCacheWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val sourceUri = inputData.getString(KEY_SOURCE_URI) ?: return Result.failure()
        val trimStart = inputData.getLong(KEY_TRIM_START_MS, 0L)
        val trimEnd = inputData.getLong(KEY_TRIM_END_MS, 1000L)
        val lowMemory = inputData.getBoolean(KEY_LOW_MEMORY, false)

        val inspector = MediaMetadataInspector(applicationContext)
        val frames = inspector.extractFilmstripForClip(
            mediaId = mediaId,
            sourceUri = sourceUri,
            trimStartMs = trimStart,
            trimEndMs = trimEnd,
            frameCount = if (lowMemory) 4 else 6,
            lowMemoryMode = lowMemory
        )
        return if (frames.isNotEmpty()) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_SOURCE_URI = "source_uri"
        const val KEY_TRIM_START_MS = "trim_start_ms"
        const val KEY_TRIM_END_MS = "trim_end_ms"
        const val KEY_LOW_MEMORY = "low_memory"

        fun enqueue(
            context: Context,
            mediaId: String,
            sourceUri: String,
            trimStartMs: Long,
            trimEndMs: Long,
            lowMemoryMode: Boolean
        ) {
            val request = OneTimeWorkRequestBuilder<ThumbnailCacheWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_MEDIA_ID, mediaId)
                        .putString(KEY_SOURCE_URI, sourceUri)
                        .putLong(KEY_TRIM_START_MS, trimStartMs)
                        .putLong(KEY_TRIM_END_MS, trimEndMs)
                        .putBoolean(KEY_LOW_MEMORY, lowMemoryMode)
                        .build()
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
