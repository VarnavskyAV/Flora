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
    private val KEY_PLAYER_CONTROL_STYLE = stringPreferencesKey("player_control_style")
    private val KEY_PLAYER_FOCUS = longPreferencesKey("player_focus_color")
    private val KEY_PLAYER_SELECTED = longPreferencesKey("player_selected_color")
    private val KEY_PLAYER_INACTIVE = longPreferencesKey("player_inactive_color")

    val config: Flow<ThemeConfig> = context.themeDataStore.data.map { prefs ->
        ThemeConfig(
            mode = prefs[KEY_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            customPrimary = prefs[KEY_PRIMARY]?.let { Color(it) } ?: AccentYellow,
            customSecondary = prefs[KEY_SECONDARY]?.let { Color(it) } ?: AccentYellow,
            customBackground = prefs[KEY_BACKGROUND]?.let { Color(it) } ?: MatteBlack,
            navSameAsBackground = prefs[KEY_NAV_SAME_BG] ?: false,
            playerStyle = PlayerStyleConfig(
                controlStyle = prefs[KEY_PLAYER_CONTROL_STYLE]?.let { stored ->
                    runCatching { PlayerControlStyle.valueOf(stored) }.getOrNull()
                } ?: PlayerControlStyle.GLASS,
                focusColor = prefs[KEY_PLAYER_FOCUS]?.let { Color(it) },
                selectedColor = prefs[KEY_PLAYER_SELECTED]?.let { Color(it) },
                inactiveColor = prefs[KEY_PLAYER_INACTIVE]?.let { Color(it) },
            ),
        )
    }

    suspend fun setConfig(config: ThemeConfig) {
        context.themeDataStore.edit { prefs ->
            prefs[KEY_MODE] = config.mode.name
            prefs[KEY_PRIMARY] = config.customPrimary.toArgb().toLong()
            prefs[KEY_SECONDARY] = config.customSecondary.toArgb().toLong()
            prefs[KEY_BACKGROUND] = config.customBackground.toArgb().toLong()
            prefs[KEY_NAV_SAME_BG] = config.navSameAsBackground

            prefs[KEY_PLAYER_CONTROL_STYLE] = config.playerStyle.controlStyle.name
            writeOptionalColor(prefs, KEY_PLAYER_FOCUS, config.playerStyle.focusColor)
            writeOptionalColor(prefs, KEY_PLAYER_SELECTED, config.playerStyle.selectedColor)
            writeOptionalColor(prefs, KEY_PLAYER_INACTIVE, config.playerStyle.inactiveColor)
        }
    }

    private fun writeOptionalColor(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<Long>,
        color: Color?,
    ) {
        if (color != null) {
            prefs[key] = color.toArgb().toLong()
        } else {
            prefs.remove(key)
        }
    }
}
