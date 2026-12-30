package com.alaka_ala.flora.data.profile.local.migration

import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

/**
 * После успешного открытия базы версии 5 удаляет прежние DataStore-файлы,
 * данные из которых уже перенесены миграцией 4 -> 5. Это важно для полного
 * wipe: старые поисковые запросы и настройки не должны оставаться на диске.
 */
internal class LegacyProfileDataCleanup(
    context: Context,
    private val databaseExistedAtStartup: Boolean,
) : RoomDatabase.Callback() {

    private val filesDir = context.applicationContext.filesDir

    override fun onOpen(db: SupportSQLiteDatabase) {
        // Если базы ещё не было, старые файлы не были перенесены этой установкой.
        // Не удаляем их, чтобы не потерять данные в нестандартном сценарии.
        if (!databaseExistedAtStartup) return
        if (db.version < PROFILE_DATABASE_VERSION_WITH_PERSONALIZATION) return
        LEGACY_DATA_STORE_NAMES.forEach { name ->
            runCatching {
                val file = File(filesDir, "datastore/$name.preferences_pb")
                if (file.exists()) file.delete()
            }
        }
    }

    private companion object {
        const val PROFILE_DATABASE_VERSION_WITH_PERSONALIZATION = 5
        val LEGACY_DATA_STORE_NAMES = listOf(
            "search_history_prefs",
            "theme_prefs",
            "onboarding_prefs",
            "update_prefs",
        )
    }
}
