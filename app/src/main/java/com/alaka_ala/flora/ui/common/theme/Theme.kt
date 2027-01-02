package com.alaka_ala.flora.ui.common.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class ExtendedColors(
    val ratingGold: Color,
)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(ratingGold = RatingGold)
}

// ===== Готовые схемы (SYSTEM / LIGHT / DARK) =====

private val DarkAppColorScheme = darkColorScheme(
    primary            = AccentGreen,
    onPrimary          = OnAccent,
    primaryContainer   = AccentGreenDim,
    onPrimaryContainer = TextPrimary,

    secondary            = AccentGreen,
    onSecondary          = OnAccent,
    secondaryContainer   = AccentGreenDim,
    onSecondaryContainer = TextPrimary,

    background   = MatteBlack,
    onBackground = TextPrimary,

    surface          = SurfaceDark,
    onSurface        = TextPrimary,
    surfaceVariant   = SurfaceElevated,
    onSurfaceVariant = TextSecondary,

    outline        = Divider,
    outlineVariant = Divider,

    error   = ErrorRed,
    onError = OnError,

    scrim = Color.Black,
)

private val LightAppColorScheme = lightColorScheme(
    primary            = LightAccent,
    onPrimary          = OnLightAccent,
    primaryContainer   = LightAccentContainer,
    onPrimaryContainer = OnLightAccentContainer,

    secondary            = LightAccent,
    onSecondary          = OnLightAccent,
    secondaryContainer   = LightAccentContainer,
    onSecondaryContainer = OnLightAccentContainer,

    background   = LightBackground,
    onBackground = LightTextPrimary,

    surface          = LightSurface,
    onSurface        = LightTextPrimary,
    surfaceVariant   = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,

    outline        = LightOutline,
    outlineVariant = LightOutline,

    error   = LightError,
    onError = OnLightError,

    scrim = Color.Black,
)

// ===== Хелперы для генерации =====

private fun Color.contrastOn(): Color =
    if (luminance() > 0.5f) Color.Black else Color.White

private fun Color.lighten(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = alpha,
)

private fun Color.darken(amount: Float): Color = Color(
    red = (red * (1f - amount)).coerceIn(0f, 1f),
    green = (green * (1f - amount)).coerceIn(0f, 1f),
    blue = (blue * (1f - amount)).coerceIn(0f, 1f),
    alpha = alpha,
)

private fun Color.mix(other: Color, factor: Float): Color = Color(
    red = red + (other.red - red) * factor,
    green = green + (other.green - green) * factor,
    blue = blue + (other.blue - blue) * factor,
    alpha = alpha + (other.alpha - alpha) * factor,
)

/**
 * Строит схему из трёх пользовательских цветов.
 * surface/surfaceVariant/onBackground/outline и т.д. — производные от background.
 */
private fun buildCustomScheme(
    primary: Color,
    secondary: Color,
    background: Color,
    isDark: Boolean,
): ColorScheme {
    // Определяем, тёмный ли фон фактически (независимо от isDark из режима)
    val bgIsDark = background.luminance() < 0.5f

    val onBg = if (bgIsDark) Color(0xFFF2F2F2) else Color(0xFF1C1B1F)
    val onBgSecondary = if (bgIsDark) Color(0xFFB0B0B0) else Color(0xFF6B6B6B)

    // surface чуть отличается от background для «слоёности»
    val surface = if (bgIsDark) background.lighten(0.08f) else background.lighten(0.5f)
    val surfaceVariant = if (bgIsDark) background.lighten(0.14f) else background.darken(0.06f)
    val outline = if (bgIsDark) background.lighten(0.25f) else background.darken(0.15f)

    val primaryContainer = if (bgIsDark) primary.darken(0.55f) else primary.lighten(0.6f)
    val onPrimaryContainer = if (bgIsDark) primary.lighten(0.7f) else primary.darken(0.5f)

    val secondaryContainer = if (bgIsDark) secondary.darken(0.55f) else secondary.lighten(0.6f)
    val onSecondaryContainer = if (bgIsDark) secondary.lighten(0.7f) else secondary.darken(0.5f)

    val base = if (bgIsDark) darkColorScheme() else lightColorScheme()

    return base.copy(
        primary = primary,
        onPrimary = primary.contrastOn(),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = secondary.contrastOn(),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        background = background,
        onBackground = onBg,
        surface = surface,
        onSurface = onBg,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onBgSecondary,
        outline = outline,
        outlineVariant = outline,
        error = ErrorRed,
        onError = Color.White,
        scrim = Color.Black,
    )
}

// ===== Сам composable =====

@Composable
fun FloraTheme(
    config: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()

    val colorScheme = remember(config, systemDark) {
        when (config.mode) {
            ThemeMode.LIGHT -> LightAppColorScheme
            ThemeMode.DARK -> DarkAppColorScheme
            ThemeMode.SYSTEM -> if (systemDark) DarkAppColorScheme else LightAppColorScheme
            ThemeMode.CUSTOM -> buildCustomScheme(
                primary = config.customPrimary,
                secondary = config.customSecondary,
                background = config.customBackground,
                isDark = systemDark,
            )
        }
    }

    // Для статус-бара ориентируемся на фактическую яркость фона
    val isDarkBg = colorScheme.background.luminance() < 0.5f

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = !isDarkBg
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides ExtendedColors(ratingGold = RatingGold)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
