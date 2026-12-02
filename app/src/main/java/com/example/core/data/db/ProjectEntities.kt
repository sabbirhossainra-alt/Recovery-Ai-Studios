package com.example.core.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val aspectRatioName: String,
    val targetFps: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val totalDurationMs: Long,
    val thumbnailPath: String?,
    val sourceRightsNote: String,
    val timelinePayloadJson: String
)

@Entity(
    tableName = "media_assets",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class MediaAssetEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val mediaTypeName: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Float?,
    val fileSizeBytes: Long,
    val thumbnailPath: String?,
    val waveformPeaksJson: String,
    val importedAtEpochMs: Long
)

data class ProjectWithMedia(
    @Embedded val project: ProjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val mediaAssets: List<MediaAssetEntity>
)
