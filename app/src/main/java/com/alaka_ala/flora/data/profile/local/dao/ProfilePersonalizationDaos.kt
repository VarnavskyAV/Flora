package com.alaka_ala.flora.data.profile.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.alaka_ala.flora.data.profile.local.entity.AppearanceEntity
import com.alaka_ala.flora.data.profile.local.entity.OnboardingEntity
import com.alaka_ala.flora.data.profile.local.entity.SearchHistoryEntity
import com.alaka_ala.flora.data.profile.local.entity.UpdatePreferencesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {
    @Query(
        "SELECT * FROM search_history WHERE userId = :userId " +
            "ORDER BY lastUsedAt DESC, normalizedQuery ASC"
    )
    fun observeAll(userId: String): Flow<List<SearchHistoryEntity>>

    @Query(
        "SELECT * FROM search_history WHERE userId = :userId " +
            "ORDER BY lastUsedAt DESC, normalizedQuery ASC"
    )
    suspend fun getAll(userId: String): List<SearchHistoryEntity>

    @Upsert
    suspend fun upsert(entry: SearchHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<SearchHistoryEntity>)

    @Query(
        "DELETE FROM search_history WHERE userId = :userId AND normalizedQuery = :normalizedQuery"
    )
    suspend fun delete(userId: String, normalizedQuery: String)

    @Query("DELETE FROM search_history WHERE userId = :userId")
    suspend fun deleteAll(userId: String)
}

@Dao
interface AppearanceDao {
    @Query("SELECT * FROM profile_appearance WHERE userId = :userId LIMIT 1")
    fun observe(userId: String): Flow<AppearanceEntity?>

    @Query("SELECT * FROM profile_appearance WHERE userId = :userId LIMIT 1")
    suspend fun get(userId: String): AppearanceEntity?

    @Upsert
    suspend fun upsert(entity: AppearanceEntity)

    @Query("DELETE FROM profile_appearance WHERE userId = :userId")
    suspend fun delete(userId: String)
}

@Dao
interface OnboardingDao {
    @Query("SELECT * FROM profile_onboarding WHERE userId = :userId LIMIT 1")
    fun observe(userId: String): Flow<OnboardingEntity?>

    @Query("SELECT * FROM profile_onboarding WHERE userId = :userId LIMIT 1")
    suspend fun get(userId: String): OnboardingEntity?

    @Upsert
    suspend fun upsert(entity: OnboardingEntity)

    @Query("DELETE FROM profile_onboarding WHERE userId = :userId")
    suspend fun delete(userId: String)
}

@Dao
interface UpdatePreferencesDao {
    @Query("SELECT * FROM profile_update_preferences WHERE userId = :userId LIMIT 1")
    fun observe(userId: String): Flow<UpdatePreferencesEntity?>

    @Query("SELECT * FROM profile_update_preferences WHERE userId = :userId LIMIT 1")
    suspend fun get(userId: String): UpdatePreferencesEntity?

    @Upsert
    suspend fun upsert(entity: UpdatePreferencesEntity)

    @Query("DELETE FROM profile_update_preferences WHERE userId = :userId")
    suspend fun delete(userId: String)
}
