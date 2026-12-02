package com.example.core.data.repository

import com.example.core.data.db.MediaAssetDao
import com.example.core.data.db.MediaAssetEntity
import com.example.core.data.db.ProjectDao
import com.example.core.data.db.ProjectEntity
import com.example.core.data.db.ProjectWithMedia
import com.example.core.model.AudioClip
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.MediaAssetType
import com.example.core.model.ProjectAspectRatio
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.model.TimelinePayload
import com.example.core.model.VideoProject
import com.example.core.model.defaultPhaseOneTracks
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface ProjectRepository {
    fun observeAllProjects(): Flow<List<VideoProject>>
    fun observeProject(projectId: String): Flow<VideoProject?>
    suspend fun getProject(projectId: String): VideoProject?
    suspend fun createProject(
        title: String,
        aspectRatio: ProjectAspectRatio = ProjectAspectRatio.LANDSCAPE_16_9,
        targetFps: Int = 30,
        description: String = "",
        sourceRightsNote: String = "User-owned / licensed source media"
    ): VideoProject

    suspend fun saveProject(project: VideoProject)
    suspend fun renameProject(projectId: String, newTitle: String)
    suspend fun updateRightsNote(projectId: String, rightsNote: String)
    suspend fun duplicateProject(projectId: String): VideoProject?
    suspend fun deleteProject(projectId: String)
    suspend fun addMediaAssetAndAppendClip(
        projectId: String,
        asset: ImportedMediaAsset,
        appendToTimeline: Boolean = true
    ): VideoProject?
}

class RoomProjectRepository(
    private val projectDao: ProjectDao,
    private val mediaAssetDao: MediaAssetDao
) : ProjectRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observeAllProjects(): Flow<List<VideoProject>> =
        projectDao.observeAllProjectsWithMedia().map { rows ->
            rows.map { it.toDomain() }
        }

    override fun observeProject(projectId: String): Flow<VideoProject?> =
        projectDao.observeProjectWithMedia(projectId).map { it?.toDomain() }

    override suspend fun getProject(projectId: String): VideoProject? =
        projectDao.getProjectWithMedia(projectId)?.toDomain()

    override suspend fun createProject(
        title: String,
        aspectRatio: ProjectAspectRatio,
        targetFps: Int,
        description: String,
        sourceRightsNote: String
    ): VideoProject {
        val now = System.currentTimeMillis()
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Untitled Cut" },
            description = description.trim(),
            aspectRatio = aspectRatio,
            targetFps = targetFps,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            totalDurationMs = 0L,
            thumbnailPath = null,
            sourceRightsNote = sourceRightsNote.trim().ifEmpty { "User-owned / licensed source media" },
            tracks = defaultPhaseOneTracks(),
            videoClips = emptyList(),
            audioClips = emptyList(),
            mediaAssets = emptyList()
        )
        projectDao.insertProject(project.toEntity())
        return project
    }

    override suspend fun saveProject(project: VideoProject) {
        val recalculatedDuration = TimelineMath.recalculateDurationMs(
            videoClips = project.videoClips,
            audioClips = project.audioClips,
            textOverlays = project.textOverlays,
            mediaOverlays = project.mediaOverlays
        )
        val firstThumb = project.videoClips.firstOrNull { !it.thumbnailPath.isNullOrBlank() }?.thumbnailPath
            ?: project.thumbnailPath
            ?: project.mediaAssets.firstOrNull { !it.thumbnailPath.isNullOrBlank() }?.thumbnailPath

        val updated = project.copy(
            updatedAtEpochMs = System.currentTimeMillis(),
            totalDurationMs = recalculatedDuration,
            thumbnailPath = firstThumb
        )
        projectDao.insertProject(updated.toEntity())
    }

    override suspend fun renameProject(projectId: String, newTitle: String) {
        val sanitized = newTitle.trim()
        if (sanitized.isNotEmpty()) {
            projectDao.renameProject(projectId, sanitized, System.currentTimeMillis())
        }
    }

    override suspend fun updateRightsNote(projectId: String, rightsNote: String) {
        projectDao.updateRightsNote(projectId, rightsNote.trim(), System.currentTimeMillis())
    }

    override suspend fun duplicateProject(projectId: String): VideoProject? {
        val original = getProject(projectId) ?: return null
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val clonedAssets = original.mediaAssets.map { asset ->
            asset.copy(
                id = UUID.randomUUID().toString(),
                projectId = newId,
                importedAtEpochMs = now
            )
        }
        val mediaIdMap = original.mediaAssets.mapIndexed { idx, old ->
            old.id to clonedAssets[idx].id
        }.toMap()

        val clonedVideoClips = original.videoClips.map { clip ->
            clip.copy(
                id = UUID.randomUUID().toString(),
                mediaId = mediaIdMap[clip.mediaId] ?: clip.mediaId
            )
        }
        val clonedAudioClips = original.audioClips.map { clip ->
            clip.copy(
                id = UUID.randomUUID().toString(),
                mediaId = mediaIdMap[clip.mediaId] ?: clip.mediaId
            )
        }
        val clonedTexts = original.textOverlays.map { it.copy(id = UUID.randomUUID().toString()) }
        val clonedOverlays = original.mediaOverlays.map { it.copy(id = UUID.randomUUID().toString()) }

        val duplicate = original.copy(
            id = newId,
            title = "${original.title} (Copy)",
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            videoClips = clonedVideoClips,
            audioClips = clonedAudioClips,
            textOverlays = clonedTexts,
            mediaOverlays = clonedOverlays,
            mediaAssets = clonedAssets
        )
        projectDao.insertProject(duplicate.toEntity())
        if (clonedAssets.isNotEmpty()) {
            mediaAssetDao.insertMediaAssets(clonedAssets.map { it.toEntity() })
        }
        return duplicate
    }

    override suspend fun deleteProject(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }

    override suspend fun addMediaAssetAndAppendClip(
        projectId: String,
        asset: ImportedMediaAsset,
        appendToTimeline: Boolean
    ): VideoProject? {
        val current = getProject(projectId) ?: return null
        val scopedAsset = asset.copy(projectId = projectId)
        mediaAssetDao.insertMediaAsset(scopedAsset.toEntity())

        var nextVideoClips = current.videoClips
        var nextAudioClips = current.audioClips

        if (appendToTimeline) {
            when (scopedAsset.mediaType) {
                MediaAssetType.VIDEO -> {
                    val safeDuration = scopedAsset.durationMs.coerceAtLeast(1000L)
                    val newClip = TimelineClip(
                        id = UUID.randomUUID().toString(),
                        trackId = "track_v1",
                        mediaId = scopedAsset.id,
                        displayName = scopedAsset.displayName,
                        sourceUri = scopedAsset.uri,
                        sourceDurationMs = safeDuration,
                        trimStartMs = 0L,
                        trimEndMs = safeDuration,
                        timelineStartMs = 0L,
                        thumbnailPath = scopedAsset.thumbnailPath
                    )
                    nextVideoClips = TimelineMath.packSequentialMainTrack(current.videoClips + newClip)
                }

                MediaAssetType.AUDIO -> {
                    val safeDuration = scopedAsset.durationMs.coerceAtLeast(1000L)
                    val targetTrackId = if (current.audioClips.none { it.trackId == "track_a1" }) {
                        "track_a1"
                    } else {
                        "track_a2"
                    }
                    val startMs = current.audioClips
                        .filter { it.trackId == targetTrackId }
                        .maxOfOrNull { it.timelineEndMs } ?: 0L
                    val newAudio = AudioClip(
                        id = UUID.randomUUID().toString(),
                        trackId = targetTrackId,
                        mediaId = scopedAsset.id,
                        displayName = scopedAsset.displayName,
                        sourceUri = scopedAsset.uri,
                        sourceDurationMs = safeDuration,
                        trimStartMs = 0L,
                        trimEndMs = safeDuration,
                        timelineStartMs = startMs,
                        waveformPeaks = scopedAsset.waveformPeaks
                    )
                    nextAudioClips = current.audioClips + newAudio
                }

                MediaAssetType.IMAGE -> Unit
            }
        }

        val updated = current.copy(
            videoClips = nextVideoClips,
            audioClips = nextAudioClips,
            mediaAssets = current.mediaAssets + scopedAsset
        )
        saveProject(updated)
        return getProject(projectId)
    }

    private fun ProjectWithMedia.toDomain(): VideoProject {
        val payload = runCatching {
            json.decodeFromString<TimelinePayload>(project.timelinePayloadJson)
        }.getOrElse { TimelinePayload() }

        val aspect = runCatching {
            ProjectAspectRatio.valueOf(project.aspectRatioName)
        }.getOrDefault(ProjectAspectRatio.LANDSCAPE_16_9)

        return VideoProject(
            id = project.id,
            title = project.title,
            description = project.description,
            aspectRatio = aspect,
            targetFps = project.targetFps,
            createdAtEpochMs = project.createdAtEpochMs,
            updatedAtEpochMs = project.updatedAtEpochMs,
            totalDurationMs = project.totalDurationMs,
            thumbnailPath = project.thumbnailPath,
            sourceRightsNote = project.sourceRightsNote,
            tracks = TimelineMath.ensureAllStudioTracks(payload.tracks),
            videoClips = payload.videoClips,
            audioClips = payload.audioClips,
            textOverlays = payload.textOverlays,
            mediaOverlays = payload.mediaOverlays,
            mediaAssets = mediaAssets.map { it.toDomain(json) }
        )
    }

    private fun VideoProject.toEntity(): ProjectEntity {
        val payload = TimelinePayload(
            tracks = tracks,
            videoClips = videoClips,
            audioClips = audioClips,
            textOverlays = textOverlays,
            mediaOverlays = mediaOverlays
        )
        return ProjectEntity(
            id = id,
            title = title,
            description = description,
            aspectRatioName = aspectRatio.name,
            targetFps = targetFps,
            createdAtEpochMs = createdAtEpochMs,
            updatedAtEpochMs = updatedAtEpochMs,
            totalDurationMs = totalDurationMs,
            thumbnailPath = thumbnailPath,
            sourceRightsNote = sourceRightsNote,
            timelinePayloadJson = json.encodeToString(payload)
        )
    }

    private fun MediaAssetEntity.toDomain(json: Json): ImportedMediaAsset {
        val type = runCatching { MediaAssetType.valueOf(mediaTypeName) }
            .getOrDefault(MediaAssetType.VIDEO)
        val peaks = runCatching { json.decodeFromString<List<Float>>(waveformPeaksJson) }
            .getOrDefault(emptyList())
        return ImportedMediaAsset(
            id = id,
            projectId = projectId,
            mediaType = type,
            uri = uri,
            displayName = displayName,
            mimeType = mimeType,
            durationMs = durationMs,
            width = width,
            height = height,
            frameRate = frameRate,
            fileSizeBytes = fileSizeBytes,
            thumbnailPath = thumbnailPath,
            waveformPeaks = peaks,
            importedAtEpochMs = importedAtEpochMs
        )
    }

    private fun ImportedMediaAsset.toEntity(): MediaAssetEntity {
        return MediaAssetEntity(
            id = id,
            projectId = projectId,
            mediaTypeName = mediaType.name,
            uri = uri,
            displayName = displayName,
            mimeType = mimeType,
            durationMs = durationMs,
            width = width,
            height = height,
            frameRate = frameRate,
            fileSizeBytes = fileSizeBytes,
            thumbnailPath = thumbnailPath,
            waveformPeaksJson = json.encodeToString(waveformPeaks),
            importedAtEpochMs = importedAtEpochMs
        )
    }
}
