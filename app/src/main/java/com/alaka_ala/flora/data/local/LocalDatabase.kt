package com.alaka_ala.flora.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.alaka_ala.flora.data.local.bookmark.BookmarkDao
import com.alaka_ala.flora.data.local.bookmark.BookmarkEntity
import com.alaka_ala.flora.data.local.progress.PlaybackProgressDao
import com.alaka_ala.flora.data.local.progress.PlaybackProgressEntity

@Database(
    entities = [BookmarkEntity::class, PlaybackProgressEntity::class],
    version = 2,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {

    abstract fun bookmarkDao(): BookmarkDao
    abstract fun playbackProgressDao(): PlaybackProgressDao

    companion object {
        @Volatile
        private var INSTANCE: LocalDatabase? = null

        fun getInstance(context: Context): LocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalDatabase::class.java,
                    "flora.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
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
    }
}
