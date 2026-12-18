package com.alaka_ala.flora.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

class ThemePrefs(private val context: Context) {

    private val KEY_MODE = stringPreferencesKey("theme_mode")
    private val KEY_PRIMARY = longPreferencesKey("theme_primary")
    private val KEY_SECONDARY = longPreferencesKey("theme_secondary")
    private val KEY_BACKGROUND = longPreferencesKey("theme_background")
    private val KEY_NAV_SAME_BG = booleanPreferencesKey("nav_same_bg")

    val config: Flow<ThemeConfig> = context.themeDataStore.data.map { prefs ->
        ThemeConfig(
            mode = prefs[KEY_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            customPrimary = prefs[KEY_PRIMARY]?.let { Color(it) } ?: AccentYellow,
            customSecondary = prefs[KEY_SECONDARY]?.let { Color(it) } ?: AccentYellow,
            customBackground = prefs[KEY_BACKGROUND]?.let { Color(it) } ?: MatteBlack,
            navSameAsBackground = prefs[KEY_NAV_SAME_BG] ?: false,
        )
    }

    suspend fun setConfig(config: ThemeConfig) {
        context.themeDataStore.edit { prefs ->
            prefs[KEY_MODE] = config.mode.name
            prefs[KEY_PRIMARY] = config.customPrimary.toArgb().toLong()
            prefs[KEY_SECONDARY] = config.customSecondary.toArgb().toLong()
            prefs[KEY_BACKGROUND] = config.customBackground.toArgb().toLong()
            prefs[KEY_NAV_SAME_BG] = config.navSameAsBackground
        }
    }
}