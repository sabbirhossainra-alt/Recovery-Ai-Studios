package com.example.core.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.model.VideoProject
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ExportResolution(val label: String, val heightPx: Int) {
    HD_720P("720p HD", 720),
    FHD_1080P("1080p Full HD", 1080),
    UHD_4K("4K UHD", 2160)
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int, val outputPath: String) : ExportState
    data class Completed(val outputFile: File, val fileSizeBytes: Long) : ExportState
    data class Failed(val message: String) : ExportState
}

@OptIn(UnstableApi::class)
class VideoExportManager(private val context: Context) {

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun startExport(
        project: VideoProject,
        resolution: ExportResolution
    ) {
        val mainClips = project.videoClips.filter { it.trackId == "track_v1" }
        if (mainClips.isEmpty()) {
            _exportState.value = ExportState.Failed("Add at least one video clip on V1 before exporting.")
            return
        }

        cancelExport()

        val exportDir = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }
        val safeTitle = project.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "export" }
        val outputFile = File(exportDir, "${safeTitle}_${UUID.randomUUID().toString().take(6)}.mp4")

        val v1Muted = project.tracks.firstOrNull { it.id == "track_v1" }?.isMuted == true

        val editedVideoItems = mainClips.map { clip ->
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 100L))
                        .build()
                )
                .build()

            val videoEffects = mutableListOf<Effect>().apply {
                addAll(MediaEffectsBuilder.buildVideoEffectsForClip(clip))
                add(Presentation.createForHeight(resolution.heightPx))
            }

            EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(v1Muted || clip.volume <= 0.01f)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(editedVideoItems))

        val unmutedAudioClips = project.audioClips.filter { audio ->
            project.tracks.firstOrNull { it.id == audio.trackId }?.isMuted != true
        }
        if (unmutedAudioClips.isNotEmpty()) {
            val editedAudioItems = unmutedAudioClips.map { audio ->
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(audio.sourceUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audio.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(audio.trimEndMs.coerceAtLeast(audio.trimStartMs + 100L))
                            .build()
                    )
                    .build()
                EditedMediaItem.Builder(item).setRemoveVideo(true).build()
            }
            sequences.add(EditedMediaItemSequence.withAudioFrom(editedAudioItems))
        }

        val composition = Composition.Builder(sequences).build()

        val transformer = Transformer.Builder(context.applicationContext)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    activeTransformer = null
                    _exportState.value = ExportState.Completed(
                        outputFile = outputFile,
                        fileSizeBytes = outputFile.length()
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null
                    _exportState.value = ExportState.Failed(
                        exportException.localizedMessage ?: "Export failed on this device codec."
                    )
                }
            })
            .build()

        activeTransformer = transformer
        _exportState.value = ExportState.Exporting(0, outputFile.absolutePath)
        transformer.start(composition, outputFile.absolutePath)
        startProgressPolling(transformer, outputFile.absolutePath)
    }

    fun copyExportToDocumentUri(sourceFile: File, targetUri: Uri): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return Result.failure(IllegalStateException("Unable to open destination file"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun cancelExport() {
        stopProgressPolling()
        activeTransformer?.cancel()
        activeTransformer = null
        if (_exportState.value is ExportState.Exporting) {
            _exportState.value = ExportState.Idle
        }
    }

    fun resetState() {
        if (_exportState.value !is ExportState.Exporting) {
            _exportState.value = ExportState.Idle
        }
    }

    private fun startProgressPolling(transformer: Transformer, outputPath: String) {
        stopProgressPolling()
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.value = ExportState.Exporting(holder.progress, outputPath)
                }
                if (activeTransformer != null) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }
}
