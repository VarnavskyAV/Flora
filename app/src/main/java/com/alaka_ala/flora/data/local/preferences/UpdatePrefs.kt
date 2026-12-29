package com.alaka_ala.flora.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "update_prefs"
)

/**
 * Настройки обновлений. Сейчас здесь хранится только версия, которую
 * пользователь отложил («Позже»), чтобы приложение не показывало один и тот
 * же диалог при каждом запуске.
 */
class UpdatePrefs(private val context: Context) {

    private val keyDismissedVersion = longPreferencesKey("dismissed_version_code")

    val dismissedVersionCode: Flow<Long> =
        context.updateDataStore.data.map { prefs ->
            prefs[keyDismissedVersion] ?: 0L
        }

    suspend fun setDismissedVersionCode(versionCode: Long) {
        context.updateDataStore.edit { prefs ->
            val previous = prefs[keyDismissedVersion] ?: 0L
            prefs[keyDismissedVersion] = maxOf(previous, versionCode)
        }
    }
}
