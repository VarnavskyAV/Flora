package com.alaka_ala.flora.data.profile.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.entity.SettingsEntity
import com.alaka_ala.flora.data.profile.local.entity.UserProfileEntity
import com.alaka_ala.flora.data.profile.local.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE id = :userId LIMIT 1")
    fun observe(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :userId LIMIT 1")
    suspend fun get(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(profile: UserProfileEntity): Long

    @Update
    suspend fun update(profile: UserProfileEntity)

    @Query(
        "UPDATE user_profiles SET lastLoginAt = :now, schemaVersion = :schemaVersion " +
            "WHERE id = :userId"
    )
    suspend fun touchLogin(userId: String, now: Long, schemaVersion: Int)

    @Query("DELETE FROM user_profiles WHERE id = :userId")
    suspend fun delete(userId: String)
}

@Dao
interface FavoriteItemDao {
    @Query(
        "SELECT * FROM favorite_items WHERE userId = :userId AND isFavorite = 1 " +
            "ORDER BY addedAt DESC, filmId ASC"
    )
    fun observeActive(userId: String): Flow<List<FavoriteItemEntity>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM favorite_items WHERE userId = :userId " +
            "AND filmId = :filmId AND isFavorite = 1)"
    )
    fun observeIsFavorite(userId: String, filmId: Int): Flow<Boolean>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM favorite_items WHERE userId = :userId " +
            "AND filmId = :filmId AND isFavorite = 1)"
    )
    suspend fun isFavorite(userId: String, filmId: Int): Boolean

    @Query(
        "SELECT * FROM favorite_items WHERE userId = :userId AND filmId = :filmId " +
            "ORDER BY addedAt DESC LIMIT 1"
    )
    suspend fun getByFilm(userId: String, filmId: Int): FavoriteItemEntity?

    @Upsert
    suspend fun upsert(item: FavoriteItemEntity)

    @Upsert
    suspend fun upsertAll(items: List<FavoriteItemEntity>)

    @Query(
        "UPDATE favorite_items SET isFavorite = 0, addedAt = :now " +
            "WHERE userId = :userId AND filmId = :filmId AND isFavorite = 1"
    )
    suspend fun deactivateAllTypes(userId: String, filmId: Int, now: Long)

    @Query(
        "UPDATE favorite_items SET isFavorite = 0, addedAt = :now " +
            "WHERE userId = :userId AND filmId = :filmId AND type = :type AND isFavorite = 1"
    )
    suspend fun deactivate(userId: String, filmId: Int, type: String, now: Long)

    @Query(
        "UPDATE favorite_items SET isFavorite = 0, addedAt = :now " +
            "WHERE userId = :userId AND isFavorite = 1"
    )
    suspend fun clearActive(userId: String, now: Long)

    /** Включая мягко удалённые записи: они нужны для корректного merge и экспорта. */
    @Query(
        "SELECT * FROM favorite_items WHERE userId = :userId " +
            "ORDER BY filmId ASC, type ASC"
    )
    suspend fun getAll(userId: String): List<FavoriteItemEntity>

    @Query("DELETE FROM favorite_items WHERE userId = :userId")
    suspend fun deleteAll(userId: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE userId = :userId ORDER BY lastWatchedAt DESC, filmId ASC")
    fun observeAll(userId: String): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE userId = :userId ORDER BY lastWatchedAt DESC, filmId ASC")
    suspend fun getAll(userId: String): List<WatchHistoryEntity>

    @Query(
        "SELECT * FROM watch_history WHERE userId = :userId AND filmId = :filmId " +
            "AND type = :type LIMIT 1"
    )
    suspend fun get(userId: String, filmId: Int, type: String): WatchHistoryEntity?

    @Upsert
    suspend fun upsert(item: WatchHistoryEntity)

    @Upsert
    suspend fun upsertAll(items: List<WatchHistoryEntity>)

    @Query("DELETE FROM watch_history WHERE userId = :userId AND filmId = :filmId AND type = :type")
    suspend fun delete(userId: String, filmId: Int, type: String)

    @Query("DELETE FROM watch_history WHERE userId = :userId AND filmId = :filmId")
    suspend fun deleteAllTypes(userId: String, filmId: Int)

    @Query("DELETE FROM watch_history WHERE userId = :userId")
    suspend fun deleteAll(userId: String)

    @Query(
        "SELECT * FROM watch_history WHERE userId = :userId AND lastWatchedAt < :threshold " +
            "ORDER BY lastWatchedAt ASC"
    )
    suspend fun getOlderThan(userId: String, threshold: Long): List<WatchHistoryEntity>
}

@Dao
interface AppSessionDao {
    @Query("SELECT * FROM app_sessions WHERE userId = :userId ORDER BY startedAt ASC, sessionId ASC")
    fun observeAll(userId: String): Flow<List<AppSessionEntity>>

    @Query("SELECT * FROM app_sessions WHERE userId = :userId ORDER BY startedAt ASC, sessionId ASC")
    suspend fun getAll(userId: String): List<AppSessionEntity>

    @Query("SELECT * FROM app_sessions WHERE userId = :userId AND sessionId = :sessionId LIMIT 1")
    suspend fun get(userId: String, sessionId: String): AppSessionEntity?

    @Query("SELECT * FROM app_sessions WHERE userId = :userId AND endedAt IS NULL ORDER BY startedAt ASC")
    suspend fun getOpen(userId: String): List<AppSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: AppSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<AppSessionEntity>)

    @Query(
        "UPDATE app_sessions SET endedAt = :endedAt, durationSeconds = :durationSeconds " +
            "WHERE userId = :userId AND sessionId = :sessionId"
    )
    suspend fun updateSession(
        userId: String,
        sessionId: String,
        endedAt: Long?,
        durationSeconds: Long,
    )

    @Query("DELETE FROM app_sessions WHERE userId = :userId")
    suspend fun deleteAll(userId: String)
}

@Dao
interface ActivityEventDao {
    @Query(
        "SELECT * FROM activity_events WHERE userId = :userId " +
            "ORDER BY timestamp ASC, eventId ASC"
    )
    suspend fun getAll(userId: String): List<ActivityEventEntity>

    @Query(
        "SELECT * FROM activity_events WHERE userId = :userId " +
            "ORDER BY timestamp ASC, eventId ASC"
    )
    fun observeAll(userId: String): Flow<List<ActivityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ActivityEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<ActivityEventEntity>)

    @Query("DELETE FROM activity_events WHERE userId = :userId")
    suspend fun deleteAll(userId: String)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM profile_settings WHERE userId = :userId LIMIT 1")
    fun observe(userId: String): Flow<SettingsEntity?>

    @Query("SELECT * FROM profile_settings WHERE userId = :userId LIMIT 1")
    suspend fun get(userId: String): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)

    @Upsert
    suspend fun upsertAll(settings: List<SettingsEntity>)

    @Query("DELETE FROM profile_settings WHERE userId = :userId")
    suspend fun delete(userId: String)
}
