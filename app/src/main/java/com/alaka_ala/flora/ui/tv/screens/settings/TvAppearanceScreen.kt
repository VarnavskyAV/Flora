package com.alaka_ala.flora.ui.tv.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface as TvSurface
import androidx.tv.material3.Text
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.common.theme.ThemeMode
import com.alaka_ala.flora.ui.common.theme.ThemePrimaryPresets
import com.alaka_ala.flora.ui.common.theme.ThemeSecondaryPresets
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.common.theme.TvColorPickerDialog
import com.alaka_ala.flora.ui.common.theme.backgroundPresetsFor
import java.util.Locale

/**
 * Оформление приложения для ТВ.
 *
 * Экран разделён на две колонки: слева — компактные настройки с крупным ТВ-фокусом,
 * справа — предпросмотр телевизионного интерфейса. Все элементы управления используют
 * общую ТВ-стилистику приложения; превью не содержит декоративных кнопок.
 */
@Composable
fun TvAppearanceScreen(
    viewModel: ThemeViewModel,
    onBack: () -> Unit,
    onOpenUpdates: () -> Unit = {},
    onOpenPlayerStyle: () -> Unit = {},
) {
    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }
    val firstFocus = remember { FocusRequester() }

    val applyConfig: (ThemeConfig) -> Unit = { config ->
        local = config
        viewModel.setConfig(config)
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 52.dp, end = 56.dp, top = 28.dp, bottom = 28.dp)
    ) {
        SettingsHeader(onBack = onBack, onOpenUpdates = onOpenUpdates)

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            SettingsControlsPanel(
                config = local,
                firstFocus = firstFocus,
                onConfigChange = applyConfig,
                onPickColor = { pickerTarget = it },
                onOpenPlayerStyle = onOpenPlayerStyle,
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight()
            )

            ThemePreviewPane(
                config = local,
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxHeight()
            )
        }
    }

    pickerTarget?.let { target ->
        val initial = when (target) {
            PickerTarget.PRIMARY -> local.customPrimary
            PickerTarget.SECONDARY -> local.customSecondary
            PickerTarget.BACKGROUND -> local.customBackground
        }
        TvColorPickerDialog(
            initial = initial,
            onDismiss = { pickerTarget = null },
            onConfirm = { picked ->
                val updated = when (target) {
                    PickerTarget.PRIMARY -> local.copy(customPrimary = picked)
                    PickerTarget.SECONDARY -> local.copy(customSecondary = picked)
                    PickerTarget.BACKGROUND -> local.copy(customBackground = picked)
                }
                applyConfig(updated)
                pickerTarget = null
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Шапка
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsHeader(
    onBack: () -> Unit,
    onOpenUpdates: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvBackButton(onClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_tv_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Text(
                text = stringResource(R.string.theme_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        TvUpdatesHeaderButton(onClick = onOpenUpdates)
    }
}

@Composable
private fun TvUpdatesHeaderButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    TvSurface(
        onClick = onClick,
        modifier = Modifier.height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                ),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.72f)),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.updates_title),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TvBackButton(onClick: () -> Unit) {
    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = CircleShape
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Левая колонка: настройки
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsControlsPanel(
    config: ThemeConfig,
    firstFocus: FocusRequester,
    onConfigChange: (ThemeConfig) -> Unit,
    onPickColor: (PickerTarget) -> Unit,
    onOpenPlayerStyle: () -> Unit,
    modifier: Modifier = Modifier
) {
    M3Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                ThemeModeSection(
                    selectedMode = config.mode,
                    firstFocus = firstFocus,
                    onSelect = { mode -> onConfigChange(config.copy(mode = mode)) }
                )
            }

            if (config.mode == ThemeMode.CUSTOM) {
                item {
                    CustomColorsSection(
                        config = config,
                        onConfigChange = onConfigChange,
                        onPickColor = onPickColor
                    )
                }
            }

            item {
                PlayerStyleSection(onClick = onOpenPlayerStyle)
            }

            item {
                NavigationBackgroundSection(
                    checked = config.navSameAsBackground,
                    onCheckedChange = { checked ->
                        onConfigChange(config.copy(navSameAsBackground = checked))
                    }
                )
            }
        }
    }
}

@Composable
private fun PlayerStyleSection(onClick: () -> Unit) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_player_section_title),
            caption = stringResource(R.string.theme_player_section_caption)
        )

        Spacer(Modifier.height(12.dp))

        TvSurface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(16.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                focusedContainerColor = MaterialTheme.colorScheme.primary,
                focusedContentColor = MaterialTheme.colorScheme.onPrimary
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ),
                focusedBorder = Border(
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(16.dp)
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(LocalContentColor.current.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_player_entry_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.playerstyle_subtitle),
                        fontSize = 12.sp,
                        color = LocalContentColor.current.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeModeSection(
    selectedMode: ThemeMode,
    firstFocus: FocusRequester,
    onSelect: (ThemeMode) -> Unit
) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_section_title),
            caption = stringResource(R.string.theme_section_caption)
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                TvModeChip(
                    label = stringResource(mode.labelRes),
                    selected = mode == selectedMode,
                    onClick = { onSelect(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (mode == selectedMode) Modifier.focusRequester(firstFocus)
                            else Modifier
                        )
                )
            }
        }

        Spacer(Modifier.height(9.dp))

        Text(
            text = stringResource(selectedMode.descriptionRes),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvSurface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomColorsSection(
    config: ThemeConfig,
    onConfigChange: (ThemeConfig) -> Unit,
    onPickColor: (PickerTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader(
            title = stringResource(R.string.theme_colors_title),
            caption = stringResource(R.string.theme_colors_caption)
        )

        ColorSettingBlock(
            label = stringResource(R.string.theme_color_primary),
            presets = ThemePrimaryPresets,
            selected = config.customPrimary,
            onSelect = { color -> onConfigChange(config.copy(customPrimary = color)) },
            onOpenPicker = { onPickColor(PickerTarget.PRIMARY) }
        )

        ColorSettingBlock(
            label = stringResource(R.string.theme_color_secondary),
            presets = ThemeSecondaryPresets,
            selected = config.customSecondary,
            onSelect = { color -> onConfigChange(config.copy(customSecondary = color)) },
            onOpenPicker = { onPickColor(PickerTarget.SECONDARY) }
        )

        ColorSettingBlock(
            label = stringResource(R.string.theme_color_background),
            presets = backgroundPresetsFor(config.customBackground),
            selected = config.customBackground,
            onSelect = { color -> onConfigChange(config.copy(customBackground = color)) },
            onOpenPicker = { onPickColor(PickerTarget.BACKGROUND) }
        )
    }
}

@Composable
private fun ColorSettingBlock(
    label: String,
    presets: List<Color>,
    selected: Color,
    onSelect: (Color) -> Unit,
    onOpenPicker: () -> Unit
) {
    val customColor = presets.none { it.toArgb() == selected.toArgb() }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            PaletteChip(
                active = customColor,
                label = stringResource(R.string.color_picker_title),
                onClick = onOpenPicker
            )
        }

        Spacer(Modifier.height(4.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(
                items = presets,
                key = { color -> color.toArgb() }
            ) { color ->
                ColorSwatch(
                    color = color,
                    selected = color.toArgb() == selected.toArgb(),
                    onClick = { onSelect(color) }
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.14f else 1f,
        animationSpec = tween(140),
        label = "colorSwatchScale"
    )

    Box(
        modifier = Modifier
            .size(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = stringResource(R.string.content_desc_selected_color),
                    tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun PaletteChip(
    active: Boolean,
    label: String,
    onClick: () -> Unit
) {
    TvSurface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            },
            contentColor = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(50)
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun NavigationBackgroundSection(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_nav_title),
            caption = stringResource(R.string.theme_nav_caption)
        )

        Spacer(Modifier.height(12.dp))

        TvToggleRow(
            title = stringResource(R.string.theme_nav_same_bg_title),
            description = stringResource(R.string.theme_nav_same_bg_desc),
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun TvToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    TvSurface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (checked) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            },
            contentColor = if (checked) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = 1.dp,
                    color = if (checked) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    }
                ),
                shape = RoundedCornerShape(16.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(16.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            SettingsSwitch(checked = checked)
        }
    }
}

@Composable
private fun SettingsSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val contentColor = LocalContentColor.current

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(160),
        label = "settingsSwitchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) contentColor else Color.Transparent,
        animationSpec = tween(160),
        label = "settingsSwitchTrack"
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (checked) Color.Transparent else contentColor.copy(alpha = 0.45f),
        animationSpec = tween(160),
        label = "settingsSwitchBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else contentColor,
        animationSpec = tween(160),
        label = "settingsSwitchThumbColor"
    )

    Box(
        modifier = modifier
            .width(44.dp)
            .height(24.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .border(1.dp, trackBorderColor, RoundedCornerShape(50))
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Правая колонка: предпросмотр
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ThemePreviewPane(
    config: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.theme_preview_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.theme_preview_tv_caption),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        TvThemePreview(
            config = config,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PreviewColorCard(
                label = stringResource(R.string.theme_preview_primary_short),
                color = colors.primary,
                modifier = Modifier.weight(1f)
            )
            PreviewColorCard(
                label = stringResource(R.string.theme_preview_accent_short),
                color = colors.secondary,
                modifier = Modifier.weight(1f)
            )
            PreviewColorCard(
                label = stringResource(R.string.theme_preview_background_short),
                color = colors.background,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TvThemePreview(
    config: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val navBackground = if (config.navSameAsBackground) colors.background else colors.surface

    M3Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = colors.background,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            PreviewNavRail(
                background = navBackground,
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(colors.outlineVariant.copy(alpha = 0.4f))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FLORA",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.home_continue_watching),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceVariant)
                            .border(1.dp, colors.outlineVariant, CircleShape)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PreviewPoster(
                        gradient = Brush.verticalGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.95f),
                                colors.primary.copy(alpha = 0.35f),
                                colors.surfaceVariant
                            )
                        ),
                        focused = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    PreviewPoster(
                        gradient = Brush.verticalGradient(
                            listOf(
                                colors.secondary.copy(alpha = 0.9f),
                                colors.secondary.copy(alpha = 0.3f),
                                colors.surfaceVariant
                            )
                        ),
                        focused = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    PreviewPoster(
                        gradient = Brush.linearGradient(
                            listOf(
                                colors.primaryContainer,
                                colors.surfaceVariant,
                                colors.surface
                            )
                        ),
                        focused = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewNavRail(
    background: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .background(background)
            .padding(top = 14.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        PreviewNavIcon(Icons.Default.Home, selected = true)
        PreviewNavIcon(Icons.Default.Search, selected = false)
        PreviewNavIcon(Icons.Default.Favorite, selected = false)
        PreviewNavIcon(Icons.Default.Settings, selected = false)
    }
}

@Composable
private fun PreviewNavIcon(
    icon: ImageVector,
    selected: Boolean
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) colors.primary.copy(alpha = 0.22f)
                else Color.Transparent
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun PreviewPoster(
    gradient: Brush,
    focused: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(gradient)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.72f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.9f))
            )
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.46f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.48f))
            )
        }

        if (focused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, colors.primary, shape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(colors.primary)
            )
        }
    }
}

@Composable
private fun PreviewColorCard(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    M3Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = color.toHexLabel(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Общие элементы и подписи
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(
    title: String,
    caption: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private enum class PickerTarget { PRIMARY, SECONDARY, BACKGROUND }

private fun Color.toHexLabel(): String =
    String.format(Locale.ROOT, "#%06X", 0xFFFFFF and toArgb())
