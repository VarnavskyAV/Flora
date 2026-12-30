package com.alaka_ala.flora.data.profile.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.alaka_ala.flora.data.profile.local.bookmark.BookmarkDao
import com.alaka_ala.flora.data.profile.local.bookmark.BookmarkEntity
import com.alaka_ala.flora.data.profile.local.dao.ActivityEventDao
import com.alaka_ala.flora.data.profile.local.dao.AppearanceDao
import com.alaka_ala.flora.data.profile.local.dao.AppSessionDao
import com.alaka_ala.flora.data.profile.local.dao.FavoriteItemDao
import com.alaka_ala.flora.data.profile.local.dao.OnboardingDao
import com.alaka_ala.flora.data.profile.local.dao.SearchHistoryDao
import com.alaka_ala.flora.data.profile.local.dao.SettingsDao
import com.alaka_ala.flora.data.profile.local.dao.UpdatePreferencesDao
import com.alaka_ala.flora.data.profile.local.dao.UserProfileDao
import com.alaka_ala.flora.data.profile.local.dao.WatchHistoryDao
import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppearanceEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.entity.OnboardingEntity
import com.alaka_ala.flora.data.profile.local.entity.SearchHistoryEntity
import com.alaka_ala.flora.data.profile.local.entity.SettingsEntity
import com.alaka_ala.flora.data.profile.local.entity.UpdatePreferencesEntity
import com.alaka_ala.flora.data.profile.local.entity.UserProfileEntity
import com.alaka_ala.flora.data.profile.local.entity.WatchHistoryEntity
import com.alaka_ala.flora.data.profile.local.migration.LegacyProfileDataCleanup
import com.alaka_ala.flora.data.profile.local.migration.ProfilePreferencesMigration
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressDao
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressEntity

@Database(
    entities = [
        BookmarkEntity::class,
        PlaybackProgressEntity::class,
        UserProfileEntity::class,
        FavoriteItemEntity::class,
        WatchHistoryEntity::class,
        AppSessionEntity::class,
        ActivityEventEntity::class,
        SettingsEntity::class,
        SearchHistoryEntity::class,
        AppearanceEntity::class,
        OnboardingEntity::class,
        UpdatePreferencesEntity::class,
    ],
    version = 5,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {

    abstract fun bookmarkDao(): BookmarkDao
    abstract fun playbackProgressDao(): PlaybackProgressDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun favoriteItemDao(): FavoriteItemDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun appSessionDao(): AppSessionDao
    abstract fun activityEventDao(): ActivityEventDao
    abstract fun settingsDao(): SettingsDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun appearanceDao(): AppearanceDao
    abstract fun onboardingDao(): OnboardingDao
    abstract fun updatePreferencesDao(): UpdatePreferencesDao

    companion object {
        @Volatile
        private var INSTANCE: LocalDatabase? = null

        fun getInstance(context: Context): LocalDatabase {
            return INSTANCE ?: synchronized(this) {
                val databaseExisted = context.getDatabasePath("flora.db").exists()
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalDatabase::class.java,
                    "flora.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        ProfilePreferencesMigration(context.applicationContext),
                    )
                    .addCallback(
                        LegacyProfileDataCleanup(
                            context = context.applicationContext,
                            databaseExistedAtStartup = databaseExisted,
                        )
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /** Добавляет позиции просмотра, сохраняя уже существующие закладки. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playback_progress` (
                        `movieId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `sourceId` TEXT NOT NULL,
                        `sourceTitle` TEXT NOT NULL,
                        `translation` TEXT,
                        `translationIndex` INTEGER NOT NULL,
                        `seasonNumber` INTEGER,
                        `episodeNumber` INTEGER,
                        `seasonIndex` INTEGER NOT NULL,
                        `episodeIndex` INTEGER NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `subtitleKey` TEXT,
                        `audioTrackIndex` INTEGER,
                        `wasPlaying` INTEGER NOT NULL,
                        `isFinished` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`movieId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Добавляет профиль, избранное, историю, сессии, события и настройки.
         * Существующие закладки и точки просмотра переносятся в новые таблицы,
         * поэтому обновление приложения не обнуляет данные пользователя.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profiles` (
                        `id` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `avatarUri` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `lastLoginAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `schemaVersion` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_items` (
                        `userId` TEXT NOT NULL,
                        `filmId` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `addedAt` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `genresJson` TEXT,
                        PRIMARY KEY(`userId`, `filmId`, `type`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_items_userId` ON `favorite_items` (`userId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history` (
                        `userId` TEXT NOT NULL,
                        `filmId` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `progressSeconds` INTEGER NOT NULL,
                        `totalDurationSeconds` INTEGER NOT NULL,
                        `lastWatchedAt` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `genresJson` TEXT,
                        PRIMARY KEY(`userId`, `filmId`, `type`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_history_userId` ON `watch_history` (`userId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_sessions` (
                        `userId` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER,
                        `durationSeconds` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`, `sessionId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_sessions_userId` ON `app_sessions` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_sessions_startedAt` ON `app_sessions` (`startedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_events` (
                        `eventId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `metadataJson` TEXT NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_events_userId` ON `activity_events` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_events_timestamp` ON `activity_events` (`timestamp`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `profile_settings` (
                        `userId` TEXT NOT NULL,
                        `theme` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `autoDeleteHistoryDays` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )

                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO `user_profiles` " +
                        "(`id`, `nickname`, `avatarUri`, `createdAt`, `lastLoginAt`, `updatedAt`, `schemaVersion`) " +
                        "VALUES ('local-default', 'Зритель', NULL, $now, $now, $now, 1)"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `profile_settings` " +
                        "(`userId`, `theme`, `language`, `autoDeleteHistoryDays`, `updatedAt`) " +
                        "VALUES ('local-default', 'system', 'ru', 0, $now)"
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `favorite_items`
                        (`userId`, `filmId`, `type`, `title`, `posterUrl`, `addedAt`, `isFavorite`, `genresJson`)
                    SELECT 'local-default', `kinopoiskId`, 'movie', `title`, NULLIF(`posterUrl`, ''), $now, 1, NULL
                    FROM `bookmarks`
                    WHERE `isBookmarked` = 1
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `watch_history`
                        (`userId`, `filmId`, `type`, `title`, `posterUrl`, `progressSeconds`,
                         `totalDurationSeconds`, `lastWatchedAt`, `status`, `genresJson`)
                    SELECT 'local-default',
                           CAST(`movieId` AS INTEGER),
                           CASE WHEN LOWER(`type`) LIKE '%series%' THEN 'series' ELSE 'movie' END,
                           `title`,
                           NULLIF(`posterUrl`, ''),
                           CAST(`positionMs` / 1000 AS INTEGER),
                           CAST(`durationMs` / 1000 AS INTEGER),
                           `updatedAt`,
                           CASE WHEN `isFinished` = 1 THEN 'completed' ELSE 'started' END,
                           NULL
                    FROM `playback_progress`
                    WHERE CAST(`movieId` AS INTEGER) > 0
                    """.trimIndent()
                )
            }
        }

        /**
         * Фильмы, просмотренные больше чем на 95%, становятся «просмотренными»
         * без ожидания финальных титров. Сериалы не трогаем: для них отметка
         * завершения по-прежнему означает просмотр последней серии.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE `watch_history`
                    SET `status` = 'completed'
                    WHERE `type` = 'movie'
                      AND `totalDurationSeconds` > 0
                      AND `progressSeconds` * 100 > `totalDurationSeconds` * 95
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `playback_progress`
                    SET `isFinished` = 1
                    WHERE `durationMs` > 0
                      AND `positionMs` * 100 > `durationMs` * 95
                      AND LOWER(`type`) NOT LIKE '%series%'
                      AND LOWER(`type`) NOT LIKE '%serial%'
                      AND LOWER(`type`) != 'tv'
                    """.trimIndent()
                )
            }
        }
    }
}
