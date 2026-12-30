package com.alaka_ala.flora.ui.common.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM, LIGHT, DARK, CUSTOM
}

data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.DARK,
    val customPrimary: Color = AccentYellow,
    val customSecondary: Color = AccentYellow,
    val customBackground: Color = MatteBlack,
    val navSameAsBackground: Boolean = false,
    val playerStyle: PlayerStyleConfig = PlayerStyleConfig(),
)
