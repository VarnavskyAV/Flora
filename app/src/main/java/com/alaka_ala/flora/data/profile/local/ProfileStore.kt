package com.alaka_ala.flora.data.profile.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import com.alaka_ala.flora.data.profile.local.LocalDatabase
import com.alaka_ala.flora.data.profile.local.dao.ActivityEventDao
import com.alaka_ala.flora.data.profile.local.dao.AppSessionDao
import com.alaka_ala.flora.data.profile.local.dao.FavoriteItemDao
import com.alaka_ala.flora.data.profile.local.dao.SettingsDao
import com.alaka_ala.flora.data.profile.local.dao.UserProfileDao
import com.alaka_ala.flora.data.profile.local.dao.WatchHistoryDao
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressDao
import java.io.File

/**
 * Абстракция локального источника данных профиля. Репозитории не знают о Room:
 * это позволяет подменить источник в тестах и позже добавить remote + sync.
 */
interface ProfileStore {
    val userProfileDao: UserProfileDao
    val favoriteItemDao: FavoriteItemDao
    val watchHistoryDao: WatchHistoryDao
    val appSessionDao: AppSessionDao
    val activityEventDao: ActivityEventDao
    val settingsDao: SettingsDao
    val playbackProgressDao: PlaybackProgressDao

    suspend fun <T> transaction(block: suspend () -> T): T

    /** Удаляет legacy-закладки, которые после миграции больше не являются источником истины. */
    suspend fun clearLegacyBookmarks()

    suspend fun databaseSizeBytes(): Long
}

class RoomProfileStore(
    private val database: LocalDatabase,
    private val databaseFiles: () -> List<File>,
) : ProfileStore {

    override val userProfileDao: UserProfileDao get() = database.userProfileDao()
    override val favoriteItemDao: FavoriteItemDao get() = database.favoriteItemDao()
    override val watchHistoryDao: WatchHistoryDao get() = database.watchHistoryDao()
    override val appSessionDao: AppSessionDao get() = database.appSessionDao()
    override val activityEventDao: ActivityEventDao get() = database.activityEventDao()
    override val settingsDao: SettingsDao get() = database.settingsDao()
    override val playbackProgressDao: PlaybackProgressDao get() = database.playbackProgressDao()

    override suspend fun <T> transaction(block: suspend () -> T): T =
        database.withTransaction { block() }

    override suspend fun clearLegacyBookmarks() {
        database.bookmarkDao().clearAll()
    }

    override suspend fun databaseSizeBytes(): Long =
        databaseFiles().sumOf { file -> if (file.exists()) file.length() else 0L }
}
