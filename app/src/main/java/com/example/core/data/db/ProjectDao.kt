package com.example.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Transaction
    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMs DESC")
    fun observeAllProjectsWithMedia(): Flow<List<ProjectWithMedia>>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProjectWithMedia(projectId: String): Flow<ProjectWithMedia?>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectWithMedia(projectId: String): ProjectWithMedia?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :newTitle, updatedAtEpochMs = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, newTitle: String, updatedAt: Long)

    @Query("UPDATE projects SET sourceRightsNote = :rightsNote, updatedAtEpochMs = :updatedAt WHERE id = :projectId")
    suspend fun updateRightsNote(projectId: String, rightsNote: String, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)
}

@Dao
interface MediaAssetDao {
    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY importedAtEpochMs ASC")
    fun observeAssetsForProject(projectId: String): Flow<List<MediaAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaAsset(asset: MediaAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaAssets(assets: List<MediaAssetEntity>)

    @Query("DELETE FROM media_assets WHERE id = :assetId")
    suspend fun deleteAssetById(assetId: String)
}
