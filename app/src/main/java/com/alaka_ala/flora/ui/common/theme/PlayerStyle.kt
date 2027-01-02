package com.alaka_ala.flora.ui.common.theme

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.alaka_ala.flora.R

/** Как выглядят неактивные кнопки в ТВ-плеере. */
enum class PlayerControlStyle(
    @StringRes val labelRes: Int,
    @StringRes val captionRes: Int,
) {
    GLASS(
        labelRes = R.string.playerstyle_style_glass,
        captionRes = R.string.playerstyle_style_glass_desc,
    ),
    SOLID(
        labelRes = R.string.playerstyle_style_solid,
        captionRes = R.string.playerstyle_style_solid_desc,
    ),
    OUTLINE(
        labelRes = R.string.playerstyle_style_outline,
        captionRes = R.string.playerstyle_style_outline_desc,
    ),
}

/**
 * Персональные цвета плеера. `null` означает «взять цвет из темы»:
 * акцент (фокус на ТВ и главные элементы на телефоне) — вторичный цвет темы,
 * выбранное — основной, неактивные кнопки — поверхность.
 */
@Immutable
data class PlayerStyleConfig(
    val controlStyle: PlayerControlStyle = PlayerControlStyle.GLASS,
    val focusColor: Color? = null,
    val selectedColor: Color? = null,
    val inactiveColor: Color? = null,
)

/** Готовая палитра для отрисовки элементов управления плеером. */
@Immutable
data class PlayerPalette(
    val focusContainer: Color,
    val focusContent: Color,
    val focusBorder: Color,
    val selectedContainer: Color,
    val selectedContent: Color,
    val inactiveContainer: Color,
    val inactiveContent: Color,
    val inactiveBorder: Color,
    val panelInactiveContainer: Color,
    val panelInactiveContent: Color,
    val panelInactiveBorder: Color,
    val panelSurface: Color,
    val panelBorder: Color,
    val progressTrack: Color,
)

/** Палитра по умолчанию берёт цвета из темы, поэтому подстраивается под любую тему. */
@Composable
fun resolvePlayerPalette(config: PlayerStyleConfig): PlayerPalette {
    val colors = MaterialTheme.colorScheme
    return remember(config, colors) { buildPlayerPalette(config, colors) }
}

private fun buildPlayerPalette(
    config: PlayerStyleConfig,
    colors: ColorScheme,
): PlayerPalette {
    val focus = config.focusColor ?: colors.secondary
    val selected = config.selectedColor ?: colors.primary
    val inactive = config.inactiveColor ?: colors.surface

    val inactiveAlpha = when (config.controlStyle) {
        PlayerControlStyle.GLASS -> 0.58f
        PlayerControlStyle.SOLID -> 0.94f
        PlayerControlStyle.OUTLINE -> 0.12f
    }
    val inactiveBorderAlpha = when (config.controlStyle) {
        PlayerControlStyle.GLASS -> 0.22f
        PlayerControlStyle.SOLID -> 0.18f
        PlayerControlStyle.OUTLINE -> 0.85f
    }

    val inactiveContainer = inactive.copy(alpha = inactiveAlpha)
    val focusContent = playerContentOn(focus)
    val selectedContent = playerContentOn(selected)
    val inactiveContent = playerContentOn(inactiveContainer)

    return PlayerPalette(
        focusContainer = focus,
        focusContent = focusContent,
        focusBorder = focusContent.copy(alpha = 0.9f),
        selectedContainer = selected,
        selectedContent = selectedContent,
        inactiveContainer = inactiveContainer,
        inactiveContent = inactiveContent,
        inactiveBorder = inactiveContent.copy(alpha = inactiveBorderAlpha),
        panelInactiveContainer = colors.surfaceVariant.copy(alpha = 0.85f),
        panelInactiveContent = colors.onSurface,
        panelInactiveBorder = colors.outlineVariant.copy(alpha = 0.6f),
        panelSurface = colors.surface.copy(alpha = 0.97f),
        panelBorder = colors.outlineVariant.copy(alpha = 0.65f),
        progressTrack = Color.White.copy(alpha = 0.24f),
    )
}

/**
 * Цвет значка/текста на заливке кнопки. Поверх видео элементы должны быть
 * белыми; на почти белых пользовательских цветах переключаемся на тёмный,
 * иначе контент просто потеряется.
 */
fun playerContentOn(container: Color): Color {
    val overVideo = container.compositeOver(Color.Black)
    return if (overVideo.luminance() > 0.72f) Color(0xFF141414) else Color.White
}

/** Пресеты для выбора цветов плеера в настройках. */
val PlayerColorPresets: List<Color> = ThemePrimaryPresets + listOf(
    Color(0xFFBDBDBD),
    Color(0xFF2E2E2E),
    Color(0xFF0B0B0B),
)
