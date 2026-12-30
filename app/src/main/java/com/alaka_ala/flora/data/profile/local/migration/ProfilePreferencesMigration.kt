package com.alaka_ala.flora.data.profile.local.migration

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import kotlinx.coroutines.runBlocking

/**
 * Схема 5 добавляет к профилю историю поиска, оформление, онбординг и
 * отложенные обновления. Старые DataStore-значения переносятся один раз,
 * чтобы обновление приложения не сбрасывало выбор пользователя.
 */
class ProfilePreferencesMigration(
    context: Context,
) : Migration(4, 5) {

    private val appContext = context.applicationContext

    override fun migrate(db: SupportSQLiteDatabase) {
        createTables(db)
        val legacy = runCatching {
            runBlocking { LegacyProfilePreferencesReader(appContext).read() }
        }.getOrNull() ?: return

        legacy.searchHistory.forEach { entry ->
            db.execSQL(
                "INSERT OR REPLACE INTO `search_history` " +
                    "(`userId`, `normalizedQuery`, `query`, `lastUsedAt`) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>(
                    LOCAL_USER_ID,
                    SearchHistoryRules.key(entry.query),
                    entry.query,
                    entry.lastUsedAt,
                ),
            )
        }
        legacy.appearance?.let { insertAppearance(db, it) }
        legacy.onboarding?.let { onboarding ->
            db.execSQL(
                "INSERT OR REPLACE INTO `profile_onboarding` " +
                    "(`userId`, `permissionsOnboardingShown`, `updatedAt`) VALUES (?, ?, ?)",
                arrayOf<Any?>(
                    LOCAL_USER_ID,
                    if (onboarding.permissionsOnboardingShown) 1 else 0,
                    onboarding.updatedAt,
                ),
            )
        }
        legacy.updatePreferences?.let { update ->
            db.execSQL(
                "INSERT OR REPLACE INTO `profile_update_preferences` " +
                    "(`userId`, `dismissedVersionCode`, `updatedAt`) VALUES (?, ?, ?)",
                arrayOf<Any?>(LOCAL_USER_ID, update.dismissedVersionCode, update.updatedAt),
            )
        }
    }

    private fun insertAppearance(db: SupportSQLiteDatabase, appearance: ProfileAppearance) {
        db.execSQL(
            "INSERT OR REPLACE INTO `profile_appearance` " +
                "(`userId`, `themeMode`, `primaryArgb`, `secondaryArgb`, `backgroundArgb`, " +
                "`navSameAsBackground`, `playerControlStyle`, `playerFocusArgb`, " +
                "`playerSelectedArgb`, `playerInactiveArgb`, `updatedAt`) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(
                LOCAL_USER_ID,
                appearance.themeMode,
                appearance.primaryArgb,
                appearance.secondaryArgb,
                appearance.backgroundArgb,
                if (appearance.navSameAsBackground) 1 else 0,
                appearance.playerControlStyle,
                appearance.playerFocusArgb,
                appearance.playerSelectedArgb,
                appearance.playerInactiveArgb,
                appearance.updatedAt,
            ),
        )
    }

    private fun createTables(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `search_history` (
                `userId` TEXT NOT NULL,
                `normalizedQuery` TEXT NOT NULL,
                `query` TEXT NOT NULL,
                `lastUsedAt` INTEGER NOT NULL,
                PRIMARY KEY(`userId`, `normalizedQuery`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_search_history_userId` " +
                "ON `search_history` (`userId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `profile_appearance` (
                `userId` TEXT NOT NULL,
                `themeMode` TEXT NOT NULL,
                `primaryArgb` INTEGER NOT NULL,
                `secondaryArgb` INTEGER NOT NULL,
                `backgroundArgb` INTEGER NOT NULL,
                `navSameAsBackground` INTEGER NOT NULL,
                `playerControlStyle` TEXT NOT NULL,
                `playerFocusArgb` INTEGER,
                `playerSelectedArgb` INTEGER,
                `playerInactiveArgb` INTEGER,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`userId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `profile_onboarding` (
                `userId` TEXT NOT NULL,
                `permissionsOnboardingShown` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`userId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `profile_update_preferences` (
                `userId` TEXT NOT NULL,
                `dismissedVersionCode` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`userId`)
            )
            """.trimIndent()
        )
    }
}
