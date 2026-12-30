package com.alaka_ala.flora.ui.common.theme

import androidx.compose.ui.graphics.Color

val ThemePrimaryPresets = listOf(
    Color(0xFFFFC107), // жёлтый
    Color(0xFF2196F3), // синий
    Color(0xFF4CAF50), // зелёный
    Color(0xFFE91E63), // розовый
    Color(0xFF9C27B0), // фиолетовый
    Color(0xFFFF5722), // оранжевый
    Color(0xFF00BCD4), // циан
)

val ThemeSecondaryPresets = listOf(
    Color(0xFFFFC107),
    Color(0xFF64B5F6),
    Color(0xFF81C784),
    Color(0xFFF06292),
    Color(0xFFBA68C8),
    Color(0xFFFF8A65),
    Color(0xFF4DD0E1),
    Color(0xFFBDBDBD),
)

val ThemeBackgroundPresetsDark = listOf(
    Color(0xFF0D0D0D),
    Color(0xFF121212),
    Color(0xFF1A1A1A),
    Color(0xFF1C1B1F),
    Color(0xFF101820),
    Color(0xFF1A1410),
)

val ThemeBackgroundPresetsLight = listOf(
    Color(0xFFFAFAFA),
    Color(0xFFFFFFFF),
    Color(0xFFF5F5F5),
    Color(0xFFF0F4F8),
    Color(0xFFF8F4E8),
)

/**
 * Выбирает набор фоновых пресетов по яркости текущего фона:
 * тёмный фон → тёмные пресеты, светлый → светлые.
 */
fun backgroundPresetsFor(color: Color): List<Color> {
    val sum = color.red + color.green + color.blue
    return if (sum < 1.5f) ThemeBackgroundPresetsDark else ThemeBackgroundPresetsLight
}