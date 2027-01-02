package com.alaka_ala.flora.data.profile.local.progress

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackProgressDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: PlaybackProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(progress: List<PlaybackProgressEntity>)

    @Query("SELECT * FROM playback_progress WHERE movieId = :movieId LIMIT 1")
    suspend fun getById(movieId: String): PlaybackProgressEntity?

    @Query("SELECT * FROM playback_progress WHERE movieId = :movieId LIMIT 1")
    fun observeById(movieId: String): Flow<PlaybackProgressEntity?>

    @Query(
        "SELECT * FROM playback_progress " +
            "WHERE isFinished = 0 " +
            "ORDER BY updatedAt DESC LIMIT :limit"
    )
    fun observeRecent(limit: Int): Flow<List<PlaybackProgressEntity>>

    @Query("DELETE FROM playback_progress WHERE movieId = :movieId")
    suspend fun delete(movieId: String)

    @Query("SELECT * FROM playback_progress ORDER BY updatedAt DESC")
    suspend fun getAll(): List<PlaybackProgressEntity>

    @Query("SELECT * FROM playback_progress ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PlaybackProgressEntity>>

    @Query("DELETE FROM playback_progress")
    suspend fun clearAll()
}
