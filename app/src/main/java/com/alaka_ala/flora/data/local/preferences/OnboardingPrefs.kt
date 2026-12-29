package com.alaka_ala.flora.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "onboarding_prefs"
)

/**
 * Локальные флаги первого запуска. Хранятся отдельно от темы и базы, чтобы
 * одноразовый онбординг не зависел от миграций Room и настроек интерфейса.
 */
class OnboardingPrefs(private val context: Context) {

    private val keyPermissionsShown = booleanPreferencesKey("permissions_onboarding_shown")

    val shouldShowPermissionsOnboarding: Flow<Boolean> =
        context.onboardingDataStore.data.map { prefs ->
            prefs[keyPermissionsShown] != true
        }

    suspend fun markPermissionsOnboardingShown() {
        context.onboardingDataStore.edit { prefs ->
            prefs[keyPermissionsShown] = true
        }
    }
}
