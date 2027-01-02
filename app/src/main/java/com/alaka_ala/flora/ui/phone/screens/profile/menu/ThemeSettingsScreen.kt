package com.alaka_ala.flora.ui.phone.screens.profile.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SpaceBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.ColorPickerDialog
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.common.theme.ThemeMode
import com.alaka_ala.flora.ui.common.theme.ThemePrimaryPresets
import com.alaka_ala.flora.ui.common.theme.ThemeSecondaryPresets
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.common.theme.backgroundPresetsFor
import java.util.Locale

/**
 * Настройки оформления на телефоне.
 *
 * Вверху — компактный предпросмотр реального мобильного интерфейса, ниже — крупные
 * элементы управления. Цвета применяются сразу и сохраняются через [ThemeViewModel].
 */
@Composable
fun ThemeSettingsScreen(
    navController: NavHostController,
    viewModel: ThemeViewModel,
) {
    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

    val applyConfig: (ThemeConfig) -> Unit = { config ->
        local = config
        viewModel.setConfig(config)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Мягкое цветовое пятно в шапке связывает экран с выбранным акцентом.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            SettingsTopBar(onBack = { navController.popBackStack() })

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(6.dp))

                PreviewSection(config = local)

                Spacer(Modifier.height(24.dp))

                ThemeModeSection(
                    selectedMode = local.mode,
                    onSelect = { mode -> applyConfig(local.copy(mode = mode)) }
                )

                AnimatedVisibility(
                    visible = local.mode == ThemeMode.CUSTOM,
                    enter = expandVertically(animationSpec = tween(260)) + fadeIn(tween(200)),
                    exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(tween(150))
                ) {
                    Column {
                        Spacer(Modifier.height(24.dp))
                        CustomColorsSection(
                            config = local,
                            onConfigChange = applyConfig,
                            onPickColor = { pickerTarget = it }
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                NavigationSection(
                    checked = local.navSameAsBackground,
                    onCheckedChange = { checked ->
                        applyConfig(local.copy(navSameAsBackground = checked))
                    }
                )

                Spacer(Modifier.height(24.dp))

                PlayerStyleEntry(
                    onClick = { navController.navigate(Screen.PlayerStyle.route) }
                )

                Spacer(Modifier.height(22.dp))

                SavingHint()

                Spacer(Modifier.height(28.dp))
            }
        }
    }

    pickerTarget?.let { target ->
        val initial = when (target) {
            PickerTarget.PRIMARY -> local.customPrimary
            PickerTarget.SECONDARY -> local.customSecondary
            PickerTarget.BACKGROUND -> local.customBackground
        }
        ColorPickerDialog(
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
private fun SettingsTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            contentColor = MaterialTheme.colorScheme.onBackground,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.theme_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlayerStyleEntry(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Column {
        SectionHeader(
            title = stringResource(R.string.theme_player_section_title),
            caption = stringResource(R.string.theme_player_section_caption)
        )

        Spacer(Modifier.height(14.dp))

        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(22.dp),
            color = colors.surface.copy(alpha = 0.72f),
            contentColor = colors.onSurface,
            border = BorderStroke(
                width = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_player_entry_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.theme_player_entry_caption),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Предпросмотр
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PreviewSection(config: ThemeConfig) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.theme_preview_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.theme_preview_live),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        PhoneThemePreview(config = config)
    }
}

@Composable
private fun PhoneThemePreview(config: ThemeConfig) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp),
        shape = RoundedCornerShape(28.dp),
        color = colors.background,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            PreviewTopBar()

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PreviewPoster(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                )
                PreviewContinueCard(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight()
                )
            }

            Spacer(Modifier.height(10.dp))

            PreviewBottomNav(
                navSameAsBackground = config.navSameAsBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            )
        }
    }
}

@Composable
private fun PreviewTopBar() {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "F",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = colors.onPrimary
            )
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = "FLORA",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(colors.primary)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "LIVE",
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun PreviewPoster(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.primary,
                        colors.secondary.copy(alpha = 0.85f),
                        colors.surfaceVariant
                    )
                )
            )
    ) {
        // Декоративные окружности добавляют постеру глубину без растровых картинок.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 26.dp, y = (-30).dp)
                .size(96.dp)
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 10.dp, y = (-16).dp)
                .size(62.dp)
                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-22).dp, y = 22.dp)
                .size(72.dp)
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.62f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 12.dp)
        ) {
            Text(
                text = "FLORA ORIGINAL",
                fontSize = 7.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.75f),
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.theme_demo_title),
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.8f))
            )
        }
    }
}

@Composable
private fun PreviewContinueCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_demo_continue),
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                letterSpacing = 1.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.theme_demo_title),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.theme_demo_episode),
                fontSize = 10.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.onSurface.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary)
                )
            }
        }
    }
}

@Composable
private fun PreviewBottomNav(
    navSameAsBackground: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val navBackground = if (navSameAsBackground) colors.background else colors.surface

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = navBackground,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewNavIcon(Icons.Filled.Home, selected = true)
            PreviewNavIcon(Icons.Filled.Search, selected = false)
            PreviewNavIcon(Icons.Filled.Favorite, selected = false)
            PreviewNavIcon(Icons.Filled.Person, selected = false)
        }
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
            .size(26.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) colors.primary.copy(alpha = 0.18f)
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

// ─────────────────────────────────────────────────────────────────────────────
// Тема
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ThemeModeSection(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_section_title),
            caption = stringResource(R.string.theme_section_caption)
        )

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeTile(
                    mode = ThemeMode.SYSTEM,
                    isSelected = selectedMode == ThemeMode.SYSTEM,
                    onClick = { onSelect(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                ModeTile(
                    mode = ThemeMode.LIGHT,
                    isSelected = selectedMode == ThemeMode.LIGHT,
                    onClick = { onSelect(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeTile(
                    mode = ThemeMode.DARK,
                    isSelected = selectedMode == ThemeMode.DARK,
                    onClick = { onSelect(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
                ModeTile(
                    mode = ThemeMode.CUSTOM,
                    isSelected = selectedMode == ThemeMode.CUSTOM,
                    onClick = { onSelect(ThemeMode.CUSTOM) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ModeTile(
    mode: ThemeMode,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(64.dp)
            .semantics { selected = isSelected },
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) colors.primary.copy(alpha = 0.14f) else colors.surface.copy(alpha = 0.7f),
        contentColor = colors.onSurface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.primary.copy(alpha = 0.7f) else colors.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) colors.primary else colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = modeIcon(mode),
                    contentDescription = null,
                    tint = if (isSelected) colors.onPrimary else colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = stringResource(mode.labelRes),
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Свои цвета
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CustomColorsSection(
    config: ThemeConfig,
    onConfigChange: (ThemeConfig) -> Unit,
    onPickColor: (PickerTarget) -> Unit
) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_colors_title),
            caption = stringResource(R.string.theme_colors_caption)
        )

        Spacer(Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                ColorSettingBlock(
                    label = stringResource(R.string.theme_color_primary),
                    presets = ThemePrimaryPresets,
                    selected = config.customPrimary,
                    onSelect = { color -> onConfigChange(config.copy(customPrimary = color)) },
                    onOpenPicker = { onPickColor(PickerTarget.PRIMARY) }
                )

                ColorBlockDivider()

                ColorSettingBlock(
                    label = stringResource(R.string.theme_color_secondary),
                    presets = ThemeSecondaryPresets,
                    selected = config.customSecondary,
                    onSelect = { color -> onConfigChange(config.copy(customSecondary = color)) },
                    onOpenPicker = { onPickColor(PickerTarget.SECONDARY) }
                )

                ColorBlockDivider()

                ColorSettingBlock(
                    label = stringResource(R.string.theme_color_background),
                    presets = backgroundPresetsFor(config.customBackground),
                    selected = config.customBackground,
                    onSelect = { color -> onConfigChange(config.copy(customBackground = color)) },
                    onOpenPicker = { onPickColor(PickerTarget.BACKGROUND) }
                )
            }
        }
    }
}

@Composable
private fun ColorBlockDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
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

    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(selected)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
            )

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = selected.toHexLabel(),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(8.dp))

            PaletteChip(
                active = customColor,
                label = stringResource(R.string.color_picker_title),
                onClick = onOpenPicker
            )
        }

        Spacer(Modifier.height(6.dp))

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
    val outlineColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                onClick = onClick
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = outlineColor,
                shape = CircleShape
            )
            .padding(4.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = stringResource(R.string.content_desc_selected_color),
                tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PaletteChip(
    active: Boolean,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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

// ─────────────────────────────────────────────────────────────────────────────
// Навигация
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun NavigationSection(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column {
        SectionHeader(
            title = stringResource(R.string.theme_nav_title),
            caption = stringResource(R.string.theme_nav_caption)
        )

        Spacer(Modifier.height(14.dp))

        Surface(
            onClick = { onCheckedChange(!checked) },
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SpaceBar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_nav_same_bg_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.theme_nav_same_bg_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(10.dp))

                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedBorderColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Общие элементы
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(
    title: String,
    caption: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SavingHint() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.theme_auto_save),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private enum class PickerTarget { PRIMARY, SECONDARY, BACKGROUND }

private fun modeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Outlined.LightMode
    ThemeMode.DARK -> Icons.Outlined.DarkMode
    ThemeMode.CUSTOM -> Icons.Outlined.Palette
}

private fun Color.toHexLabel(): String =
    String.format(Locale.ROOT, "#%06X", 0xFFFFFF and toArgb())
