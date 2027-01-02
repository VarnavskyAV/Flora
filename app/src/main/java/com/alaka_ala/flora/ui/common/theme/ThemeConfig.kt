package com.alaka_ala.flora.ui.common.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.alaka_ala.flora.R

enum class ThemeMode(
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    SYSTEM(R.string.theme_mode_system, R.string.theme_mode_desc_system),
    LIGHT(R.string.theme_mode_light, R.string.theme_mode_desc_light),
    DARK(R.string.theme_mode_dark, R.string.theme_mode_desc_dark),
    CUSTOM(R.string.theme_mode_custom, R.string.theme_mode_desc_custom),
}

data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.DARK,
    val customPrimary: Color = AccentYellow,
    val customSecondary: Color = AccentYellow,
    val customBackground: Color = MatteBlack,
    val navSameAsBackground: Boolean = false,
    val playerStyle: PlayerStyleConfig = PlayerStyleConfig(),
)
