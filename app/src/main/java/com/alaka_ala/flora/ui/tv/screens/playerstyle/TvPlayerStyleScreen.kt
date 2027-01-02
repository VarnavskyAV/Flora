package com.alaka_ala.flora.ui.tv.screens.playerstyle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface as TvSurface
import androidx.tv.material3.Text
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.common.theme.PlayerColorPresets
import com.alaka_ala.flora.ui.common.theme.PlayerControlStyle
import com.alaka_ala.flora.ui.common.theme.PlayerPalette
import com.alaka_ala.flora.ui.common.theme.PlayerStyleConfig
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.common.theme.TvColorPickerDialog
import com.alaka_ala.flora.ui.common.theme.resolvePlayerPalette
import java.util.Locale

/**
 * Оформление ТВ-плеера: стиль неактивных кнопок и цвета фокуса/выбора.
 * Превью справа использует ту же палитру, что и настоящий плеер.
 */
@Composable
fun TvPlayerStyleScreen(
    viewModel: ThemeViewModel,
    onBack: () -> Unit,
) {
    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PlayerColorTarget?>(null) }
    val firstFocus = remember { FocusRequester() }

    val applyConfig: (ThemeConfig) -> Unit = { config ->
        local = config
        viewModel.setConfig(config)
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 52.dp, end = 56.dp, top = 28.dp, bottom = 28.dp)
    ) {
        PlayerStyleHeader(
            customized = local.playerStyle != PlayerStyleConfig(),
            onBack = onBack,
            onReset = { applyConfig(local.copy(playerStyle = PlayerStyleConfig())) },
        )

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            PlayerStyleControls(
                style = local.playerStyle,
                firstFocus = firstFocus,
                onChange = { style -> applyConfig(local.copy(playerStyle = style)) },
                onPickColor = { target -> pickerTarget = target },
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
            )

            PlayerStylePreview(
                style = local.playerStyle,
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
            )
        }
    }

    pickerTarget?.let { target ->
        val colors = MaterialTheme.colorScheme
        val initial = when (target) {
            PlayerColorTarget.FOCUS -> local.playerStyle.focusColor ?: colors.secondary
            PlayerColorTarget.SELECTED -> local.playerStyle.selectedColor ?: colors.primary
            PlayerColorTarget.INACTIVE -> local.playerStyle.inactiveColor ?: colors.surface
        }
        TvColorPickerDialog(
            initial = initial,
            onDismiss = { pickerTarget = null },
            onConfirm = { picked ->
                val style = local.playerStyle
                val updated = when (target) {
                    PlayerColorTarget.FOCUS -> style.copy(focusColor = picked)
                    PlayerColorTarget.SELECTED -> style.copy(selectedColor = picked)
                    PlayerColorTarget.INACTIVE -> style.copy(inactiveColor = picked)
                }
                applyConfig(local.copy(playerStyle = updated))
                pickerTarget = null
            },
        )
    }
}

private enum class PlayerColorTarget { FOCUS, SELECTED, INACTIVE }

// ─────────────────────────────────────────────────────────────────────────────
// Шапка
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerStyleHeader(
    customized: Boolean,
    onBack: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerBackButton(onClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_tv_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Text(
                text = stringResource(R.string.playerstyle_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onBackground
            )
        }

        if (customized) {
            HeaderPillButton(
                icon = Icons.Filled.Refresh,
                label = stringResource(R.string.action_reset),
                onClick = onReset,
            )
        }
    }
}

@Composable
private fun PlayerBackButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface.copy(alpha = 0.75f),
            contentColor = colors.onSurface,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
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

@Composable
private fun HeaderPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)

    TvSurface(
        onClick = onClick,
        modifier = Modifier.height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface.copy(alpha = 0.78f),
            contentColor = colors.onSurface,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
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
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Левая колонка: настройки
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerStyleControls(
    style: PlayerStyleConfig,
    firstFocus: FocusRequester,
    onChange: (PlayerStyleConfig) -> Unit,
    onPickColor: (PlayerColorTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    M3Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = colors.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.playerstyle_style_title),
                        caption = stringResource(R.string.playerstyle_style_caption)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerControlStyle.entries.forEach { option ->
                            StyleChip(
                                label = stringResource(option.labelRes),
                                selected = option == style.controlStyle,
                                onClick = { onChange(style.copy(controlStyle = option)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (option == style.controlStyle) {
                                            Modifier.focusRequester(firstFocus)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = stringResource(style.controlStyle.captionRes),
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.playerstyle_colors_title),
                        caption = stringResource(R.string.playerstyle_colors_caption_tv)
                    )

                    PlayerColorBlock(
                        label = stringResource(R.string.playerstyle_accent_label),
                        caption = stringResource(R.string.playerstyle_accent_caption_tv),
                        resolved = style.focusColor ?: colors.secondary,
                        fromTheme = style.focusColor == null,
                        onUseTheme = { onChange(style.copy(focusColor = null)) },
                        onPickPreset = { color -> onChange(style.copy(focusColor = color)) },
                        onOpenPicker = { onPickColor(PlayerColorTarget.FOCUS) },
                    )

                    PlayerColorBlock(
                        label = stringResource(R.string.playerstyle_selected_label),
                        caption = stringResource(R.string.playerstyle_selected_caption),
                        resolved = style.selectedColor ?: colors.primary,
                        fromTheme = style.selectedColor == null,
                        onUseTheme = { onChange(style.copy(selectedColor = null)) },
                        onPickPreset = { color -> onChange(style.copy(selectedColor = color)) },
                        onOpenPicker = { onPickColor(PlayerColorTarget.SELECTED) },
                    )

                    PlayerColorBlock(
                        label = stringResource(R.string.playerstyle_inactive_label),
                        caption = stringResource(R.string.playerstyle_inactive_caption_tv),
                        resolved = style.inactiveColor ?: colors.surface,
                        fromTheme = style.inactiveColor == null,
                        onUseTheme = { onChange(style.copy(inactiveColor = null)) },
                        onPickPreset = { color -> onChange(style.copy(inactiveColor = color)) },
                        onOpenPicker = { onPickColor(PlayerColorTarget.INACTIVE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    TvSurface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                colors.primaryContainer
            } else {
                colors.surfaceVariant.copy(alpha = 0.55f)
            },
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(colors.primary.copy(alpha = 0.35f), 8.dp)
        ),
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
private fun PlayerColorBlock(
    label: String,
    caption: String,
    resolved: Color,
    fromTheme: Boolean,
    onUseTheme: () -> Unit,
    onPickPreset: (Color) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = caption,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(resolved)
                        .border(1.dp, colors.outlineVariant, CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (fromTheme) {
                        stringResource(R.string.playerstyle_from_theme)
                    } else {
                        colorHex(resolved)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "$label-theme") {
                ThemeColorOption(
                    color = resolved,
                    active = fromTheme,
                    onClick = onUseTheme
                )
            }
            item(key = "$label-custom") {
                PlayerCustomColorChip(
                    active = !fromTheme,
                    onClick = onOpenPicker
                )
            }
            items(
                items = PlayerColorPresets,
                key = { color -> color.toArgb() }
            ) { color ->
                PlayerColorSwatch(
                    color = color,
                    selected = !fromTheme && color.toArgb() == resolved.toArgb(),
                    onClick = { onPickPreset(color) }
                )
            }
        }
    }
}

@Composable
private fun ThemeColorOption(
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    TvSurface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) {
                colors.primaryContainer
            } else {
                colors.surfaceVariant.copy(alpha = 0.55f)
            },
            contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.theme_section_title),
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PlayerColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = tween(140),
        label = "playerColorSwatchScale"
    )
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) colors.primary else Color.Transparent,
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
                    color = if (selected) colors.onBackground else colors.outlineVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = stringResource(R.string.content_desc_selected_color),
                    tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayerCustomColorChip(
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    TvSurface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) {
                colors.primaryContainer
            } else {
                colors.surfaceVariant.copy(alpha = 0.55f)
            },
            contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.color_picker_title),
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    caption: String,
) {
    val colors = MaterialTheme.colorScheme

    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = colors.onSurfaceVariant
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Правая колонка: живой предпросмотр
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerStylePreview(
    style: PlayerStyleConfig,
    modifier: Modifier = Modifier,
) {
    val palette = resolvePlayerPalette(style)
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
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.playerstyle_preview_tv_caption),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        PlayerMock(
            palette = palette,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                colors.background,
                                colors.primary.copy(alpha = 0.28f),
                                colors.secondary.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatePreviewChip(
                    label = stringResource(R.string.playerstyle_selected_label),
                    container = palette.selectedContainer,
                    content = palette.selectedContent,
                    modifier = Modifier.weight(1f)
                )
                StatePreviewChip(
                    label = stringResource(R.string.playerstyle_focus_label),
                    container = palette.focusContainer,
                    content = palette.focusContent,
                    modifier = Modifier.weight(1f)
                )
                StatePreviewChip(
                    label = stringResource(R.string.playerstyle_inactive_label),
                    container = palette.inactiveContainer,
                    content = palette.inactiveContent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatePreviewChip(
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .border(1.dp, content.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayerMock(
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = palette.focusContainer.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.5f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.background,
                        colors.primary.copy(alpha = 0.30f),
                        colors.secondary.copy(alpha = 0.22f),
                        colors.surfaceVariant
                    )
                )
            )
    ) {
        // Блик «кадра», чтобы поверхность не была плоской.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.82f)
                .height(86.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.22f),
                            colors.secondary.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MockRoundButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    size = 28.dp,
                    palette = palette,
                    focused = false
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.playerstyle_demo_title),
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(palette.focusContainer)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.playerstyle_demo_source),
                            color = Color.White.copy(alpha = 0.74f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                MockLabelButton(
                    icon = Icons.Filled.FitScreen,
                    label = stringResource(R.string.video_resize_fit),
                    palette = palette
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MockRoundButton(
                    icon = Icons.Filled.Replay10,
                    contentDescription = null,
                    size = 34.dp,
                    palette = palette,
                    focused = false
                )
                Spacer(Modifier.width(12.dp))
                MockRoundButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.content_desc_play),
                    size = 56.dp,
                    palette = palette,
                    focused = true
                )
                Spacer(Modifier.width(12.dp))
                MockRoundButton(
                    icon = Icons.Filled.Forward10,
                    contentDescription = null,
                    size = 34.dp,
                    palette = palette,
                    focused = false
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "01:24",
                    color = Color.White,
                    fontSize = 9.sp,
                    modifier = Modifier.width(26.dp)
                )
                Spacer(Modifier.width(6.dp))
                MockSeekBar(
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "02:15",
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 9.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(26.dp)
                )
                Spacer(Modifier.width(8.dp))
                MockChip(
                    icon = Icons.Filled.Tune,
                    label = stringResource(R.string.playerstyle_settings_label),
                    palette = palette
                )
            }
        }
    }
}

@Composable
private fun MockRoundButton(
    icon: ImageVector,
    contentDescription: String?,
    size: Dp,
    palette: PlayerPalette,
    focused: Boolean,
) {
    val container = if (focused) palette.focusContainer else palette.inactiveContainer
    val content = if (focused) palette.focusContent else palette.inactiveContent
    val borderColor = if (focused) palette.focusBorder else palette.inactiveBorder
    val elevation = if (focused) 12.dp else 4.dp

    Box(
        modifier = Modifier
            .size(size)
            .then(
                // Под полупрозрачной заливкой тень просвечивает как лишний
                // круг внутри кнопки — оставляем её только для непрозрачной.
                if (container.alpha >= 0.99f) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = CircleShape,
                        ambientColor = palette.focusContainer.copy(
                            alpha = if (focused) 0.5f else 0f
                        ),
                        spotColor = Color.Black.copy(alpha = 0.42f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(container)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(size * 0.45f)
        )
    }
}

@Composable
private fun MockLabelButton(
    icon: ImageVector,
    label: String,
    palette: PlayerPalette,
) {
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .height(24.dp)
            .clip(shape)
            .background(palette.inactiveContainer)
            .border(1.dp, palette.inactiveBorder, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.inactiveContent,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = palette.inactiveContent,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MockSeekBar(
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val fraction = 0.58f
    val thumbSize = 8.dp

    BoxWithConstraints(
        modifier = modifier.height(16.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.progressTrack)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(fraction)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.selectedContainer)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth - thumbSize) * fraction)
                .size(thumbSize)
                .clip(CircleShape)
                .background(palette.focusContainer)
        )
    }
}

@Composable
private fun MockChip(
    icon: ImageVector,
    label: String,
    palette: PlayerPalette,
) {
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .height(24.dp)
            .clip(shape)
            .background(palette.panelInactiveContainer)
            .border(1.dp, palette.panelInactiveBorder, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.panelInactiveContent,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = palette.panelInactiveContent,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

private fun colorHex(color: Color): String =
    String.format(Locale.ROOT, "#%06X", 0xFFFFFF and color.toArgb())
