package com.alaka_ala.flora.data.profile.local.migration

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileAppearanceDefaults
import com.alaka_ala.flora.domain.profile.model.ProfileOnboarding
import com.alaka_ala.flora.domain.profile.model.ProfileUpdatePreferences
import com.alaka_ala.flora.domain.profile.model.SearchHistoryEntry
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import java.io.File
import kotlinx.coroutines.flow.first

private val Context.legacySearchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "search_history_prefs"
)
private val Context.legacyThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "theme_prefs"
)
private val Context.legacyOnboardingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "onboarding_prefs"
)
private val Context.legacyUpdateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "update_prefs"
)

internal data class LegacyProfilePreferences(
    val searchHistory: List<SearchHistoryEntry> = emptyList(),
    val appearance: ProfileAppearance? = null,
    val onboarding: ProfileOnboarding? = null,
    val updatePreferences: ProfileUpdatePreferences? = null,
)

/**
 * Одноразовое чтение старых DataStore-файлов при миграции схемы профиля
 * 4 -> 5. После переноса в Room приложение больше не обращается к этим файлам.
 */
internal class LegacyProfilePreferencesReader(
    private val context: Context,
) {
    suspend fun read(): LegacyProfilePreferences = LegacyProfilePreferences(
        searchHistory = readSearchHistory(),
        appearance = readAppearance(),
        onboarding = readOnboarding(),
        updatePreferences = readUpdatePreferences(),
    )

    private suspend fun readSearchHistory(): List<SearchHistoryEntry> {
        val prefs = runCatching { context.legacySearchHistoryDataStore.data.first() }.getOrNull()
            ?: return emptyList()
        val raw = prefs[stringPreferencesKey(KEY_SEARCH_QUERIES)] ?: return emptyList()
        val updatedAt = legacyFileTimestamp("search_history_prefs")
        return raw.split('\n')
            .mapNotNull(SearchHistoryRules::normalize)
            .distinctBy(SearchHistoryRules::key)
            .take(SearchHistoryRules.MAX_ITEMS)
            .mapIndexed { index, query ->
                SearchHistoryEntry(
                    query = query,
                    lastUsedAt = (updatedAt - index * 1_000L).coerceAtLeast(0L),
                )
            }
    }

    private suspend fun readAppearance(): ProfileAppearance? {
        val prefs = runCatching { context.legacyThemeDataStore.data.first() }.getOrNull()
            ?: return null
        if (prefs.asMap().isEmpty()) return null
        val mode = prefs[stringPreferencesKey(KEY_THEME_MODE)]
            ?.takeIf { it in ProfileAppearanceDefaults.themeModes }
            ?: ProfileAppearanceDefaults.THEME_MODE
        val style = prefs[stringPreferencesKey(KEY_PLAYER_CONTROL_STYLE)]
            ?.takeIf { it in ProfileAppearanceDefaults.playerControlStyles }
            ?: ProfileAppearanceDefaults.PLAYER_CONTROL_STYLE
        return ProfileAppearance(
            themeMode = mode,
            primaryArgb = prefs[longPreferencesKey(KEY_THEME_PRIMARY)]
                ?.toUnsignedArgb()
                ?: ProfileAppearanceDefaults.PRIMARY_ARGB,
            secondaryArgb = prefs[longPreferencesKey(KEY_THEME_SECONDARY)]
                ?.toUnsignedArgb()
                ?: ProfileAppearanceDefaults.SECONDARY_ARGB,
            backgroundArgb = prefs[longPreferencesKey(KEY_THEME_BACKGROUND)]
                ?.toUnsignedArgb()
                ?: ProfileAppearanceDefaults.BACKGROUND_ARGB,
            navSameAsBackground = prefs[booleanPreferencesKey(KEY_NAV_SAME_BG)] ?: false,
            playerControlStyle = style,
            playerFocusArgb = prefs[longPreferencesKey(KEY_PLAYER_FOCUS)]?.toUnsignedArgb(),
            playerSelectedArgb = prefs[longPreferencesKey(KEY_PLAYER_SELECTED)]?.toUnsignedArgb(),
            playerInactiveArgb = prefs[longPreferencesKey(KEY_PLAYER_INACTIVE)]?.toUnsignedArgb(),
            updatedAt = legacyFileTimestamp("theme_prefs"),
        )
    }

    private suspend fun readOnboarding(): ProfileOnboarding? {
        val prefs = runCatching { context.legacyOnboardingDataStore.data.first() }.getOrNull()
            ?: return null
        val shown = prefs[booleanPreferencesKey(KEY_ONBOARDING_SHOWN)] ?: return null
        if (!shown) return null
        return ProfileOnboarding(
            permissionsOnboardingShown = true,
            updatedAt = legacyFileTimestamp("onboarding_prefs"),
        )
    }

    private suspend fun readUpdatePreferences(): ProfileUpdatePreferences? {
        val prefs = runCatching { context.legacyUpdateDataStore.data.first() }.getOrNull()
            ?: return null
        val version = prefs[longPreferencesKey(KEY_DISMISSED_VERSION)] ?: return null
        if (version <= 0L) return null
        return ProfileUpdatePreferences(
            dismissedVersionCode = version,
            updatedAt = legacyFileTimestamp("update_prefs"),
        )
    }

    private fun legacyFileTimestamp(name: String): Long {
        val file = File(context.filesDir, "datastore/$name.preferences_pb")
        return file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
    }

    private fun Long.toUnsignedArgb(): Long = this and 0xFFFFFFFFL

    private companion object {
        const val KEY_SEARCH_QUERIES = "recent_queries"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_PRIMARY = "theme_primary"
        const val KEY_THEME_SECONDARY = "theme_secondary"
        const val KEY_THEME_BACKGROUND = "theme_background"
        const val KEY_NAV_SAME_BG = "nav_same_bg"
        const val KEY_PLAYER_CONTROL_STYLE = "player_control_style"
        const val KEY_PLAYER_FOCUS = "player_focus_color"
        const val KEY_PLAYER_SELECTED = "player_selected_color"
        const val KEY_PLAYER_INACTIVE = "player_inactive_color"
        const val KEY_ONBOARDING_SHOWN = "permissions_onboarding_shown"
        const val KEY_DISMISSED_VERSION = "dismissed_version_code"
    }
}
