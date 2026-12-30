package com.alaka_ala.flora.ui.common.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance

/** Переводит доменное оформление профиля в Compose-конфигурацию темы. */
fun ProfileAppearance.toThemeConfig(): ThemeConfig = ThemeConfig(
    mode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.DARK),
    customPrimary = Color(primaryArgb.toInt()),
    customSecondary = Color(secondaryArgb.toInt()),
    customBackground = Color(backgroundArgb.toInt()),
    navSameAsBackground = navSameAsBackground,
    playerStyle = PlayerStyleConfig(
        controlStyle = runCatching { PlayerControlStyle.valueOf(playerControlStyle) }
            .getOrDefault(PlayerControlStyle.GLASS),
        focusColor = playerFocusArgb?.let { Color(it.toInt()) },
        selectedColor = playerSelectedArgb?.let { Color(it.toInt()) },
        inactiveColor = playerInactiveArgb?.let { Color(it.toInt()) },
    ),
)

fun ThemeConfig.toProfileAppearance(): ProfileAppearance = ProfileAppearance(
    themeMode = mode.name,
    primaryArgb = customPrimary.toArgb().toLong() and 0xFFFFFFFFL,
    secondaryArgb = customSecondary.toArgb().toLong() and 0xFFFFFFFFL,
    backgroundArgb = customBackground.toArgb().toLong() and 0xFFFFFFFFL,
    navSameAsBackground = navSameAsBackground,
    playerControlStyle = playerStyle.controlStyle.name,
    playerFocusArgb = playerStyle.focusColor?.let { it.toArgb().toLong() and 0xFFFFFFFFL },
    playerSelectedArgb = playerStyle.selectedColor?.let { it.toArgb().toLong() and 0xFFFFFFFFL },
    playerInactiveArgb = playerStyle.inactiveColor?.let { it.toArgb().toLong() and 0xFFFFFFFFL },
)
