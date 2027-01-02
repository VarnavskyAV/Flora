package com.alaka_ala.flora.ui.phone.screens.playerstyle

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.common.theme.ColorPickerDialog
import com.alaka_ala.flora.ui.common.theme.PlayerColorPresets
import com.alaka_ala.flora.ui.common.theme.PlayerControlStyle
import com.alaka_ala.flora.ui.common.theme.PlayerPalette
import com.alaka_ala.flora.ui.common.theme.PlayerStyleConfig
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.common.theme.resolvePlayerPalette
import java.util.Locale

/**
 * Оформление плеера на телефоне.
 *
 * На ТВ те же цвета означают фокус, выбор и неактивные кнопки. На телефоне
 * «акцент» красит кнопку воспроизведения и активную часть шкалы, «выбрано» —
 * выбранные чипы, а «фон кнопок» — неактивные элементы управления.
 */
@Composable
fun PhonePlayerStyleScreen(
    viewModel: ThemeViewModel,
    onBack: () -> Unit,
) {
    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PhonePlayerColorTarget?>(null) }

    val applyConfig: (ThemeConfig) -> Unit = { config ->
        local = config
        viewModel.setConfig(config)
    }

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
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
            PhonePlayerStyleTopBar(
                customized = local.playerStyle != PlayerStyleConfig(),
                onBack = onBack,
                onReset = { applyConfig(local.copy(playerStyle = PlayerStyleConfig())) },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(6.dp))

                PlayerPreviewSection(style = local.playerStyle)

                Spacer(Modifier.height(26.dp))

                ControlStyleSection(
                    style = local.playerStyle,
                    onChange = { style -> applyConfig(local.copy(playerStyle = style)) },
                )

                Spacer(Modifier.height(26.dp))

                PlayerColorsSection(
                    style = local.playerStyle,
                    onChange = { style -> applyConfig(local.copy(playerStyle = style)) },
                    onPickColor = { target -> pickerTarget = target },
                )

                Spacer(Modifier.height(24.dp))

                SavingHint()

                Spacer(Modifier.height(28.dp))
            }
        }
    }

    pickerTarget?.let { target ->
        val colors = MaterialTheme.colorScheme
        val initial = when (target) {
            PhonePlayerColorTarget.ACCENT -> local.playerStyle.focusColor ?: colors.secondary
            PhonePlayerColorTarget.SELECTED -> local.playerStyle.selectedColor ?: colors.primary
            PhonePlayerColorTarget.INACTIVE -> local.playerStyle.inactiveColor ?: colors.surface
        }
        ColorPickerDialog(
            initial = initial,
            onDismiss = { pickerTarget = null },
            onConfirm = { picked ->
                val style = local.playerStyle
                val updated = when (target) {
                    PhonePlayerColorTarget.ACCENT -> style.copy(focusColor = picked)
                    PhonePlayerColorTarget.SELECTED -> style.copy(selectedColor = picked)
                    PhonePlayerColorTarget.INACTIVE -> style.copy(inactiveColor = picked)
                }
                applyConfig(local.copy(playerStyle = updated))
                pickerTarget = null
            },
        )
    }
}

private enum class PhonePlayerColorTarget { ACCENT, SELECTED, INACTIVE }

// ─────────────────────────────────────────────────────────────────────────────
// Шапка
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PhonePlayerStyleTopBar(
    customized: Boolean,
    onBack: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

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
            color = colors.surfaceVariant.copy(alpha = 0.55f),
            contentColor = colors.onBackground,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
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
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.playerstyle_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.playerstyle_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (customized) {
            Surface(
                onClick = onReset,
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = colors.surfaceVariant.copy(alpha = 0.55f),
                contentColor = colors.onBackground,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.playerstyle_reset_desc),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Предпросмотр
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerPreviewSection(style: PlayerStyleConfig) {
    val palette = resolvePlayerPalette(style)
    val colors = MaterialTheme.colorScheme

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
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.theme_preview_live),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        PhonePlayerMock(palette)

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PreviewStatePill(
                label = stringResource(R.string.playerstyle_accent_label),
                container = palette.focusContainer,
                content = palette.focusContent,
                modifier = Modifier.weight(1f)
            )
            PreviewStatePill(
                label = stringResource(R.string.playerstyle_selected_label),
                container = palette.selectedContainer,
                content = palette.selectedContent,
                modifier = Modifier.weight(1f)
            )
            PreviewStatePill(
                label = stringResource(R.string.playerstyle_inactive_label),
                container = palette.inactiveContainer,
                content = palette.inactiveContent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PreviewStatePill(
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(34.dp)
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
private fun PhonePlayerMock(palette: PlayerPalette) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(208.dp)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = colors.primary.copy(alpha = 0.20f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.background,
                        colors.primary.copy(alpha = 0.34f),
                        colors.secondary.copy(alpha = 0.24f),
                        colors.surfaceVariant
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.80f)
                .height(72.dp)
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
                .height(60.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MockCircleButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    size = 26.dp,
                    palette = palette,
                    emphasized = false
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = stringResource(R.string.playerstyle_demo_title),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                MockCircleButton(
                    icon = Icons.Filled.FitScreen,
                    contentDescription = null,
                    size = 26.dp,
                    palette = palette,
                    emphasized = false
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MockCircleButton(
                    icon = Icons.Filled.Replay10,
                    contentDescription = null,
                    size = 32.dp,
                    palette = palette,
                    emphasized = false
                )
                MockCircleButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    size = 52.dp,
                    palette = palette,
                    emphasized = true
                )
                MockCircleButton(
                    icon = Icons.Filled.Forward10,
                    contentDescription = null,
                    size = 32.dp,
                    palette = palette,
                    emphasized = false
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
                    fontSize = 8.sp,
                    modifier = Modifier.width(22.dp)
                )
                Spacer(Modifier.width(4.dp))
                MockSeekBar(
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "02:15",
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 8.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(22.dp)
                )
            }

            Spacer(Modifier.height(5.dp))

            MockSourcesPill(palette)
        }
    }
}

@Composable
private fun MockCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    size: Dp,
    palette: PlayerPalette,
    emphasized: Boolean,
) {
    val container = if (emphasized) palette.focusContainer else palette.inactiveContainer
    val content = if (emphasized) palette.focusContent else palette.inactiveContent
    val borderColor = if (emphasized) palette.focusBorder else palette.inactiveBorder

    Box(
        modifier = Modifier
            .size(size)
            .then(
                // Под полупрозрачной заливкой тень просвечивает как лишний
                // круг внутри кнопки — оставляем её только для непрозрачной.
                if (container.alpha >= 0.99f) {
                    Modifier.shadow(
                        elevation = if (emphasized) 7.dp else 1.dp,
                        shape = CircleShape,
                        ambientColor = palette.focusContainer.copy(
                            alpha = if (emphasized) 0.4f else 0f
                        ),
                        spotColor = Color.Black.copy(alpha = 0.35f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(container)
            .border(if (emphasized) 1.2.dp else 1.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
private fun MockSeekBar(
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val fraction = 0.58f
    val thumbSize = 6.dp

    BoxWithConstraints(
        modifier = modifier.height(12.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.24f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(fraction)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.focusContainer)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth - thumbSize) * fraction)
                .size(thumbSize)
                .clip(CircleShape)
                .background(palette.focusContent)
        )
    }
}

@Composable
private fun MockSourcesPill(palette: PlayerPalette) {
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .height(22.dp)
            .clip(shape)
            .background(palette.inactiveContainer)
            .border(1.dp, palette.inactiveBorder, shape)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = null,
            tint = palette.inactiveContent,
            modifier = Modifier.size(10.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = stringResource(R.string.player_panel_sources),
            color = palette.inactiveContent,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Стиль кнопок
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ControlStyleSection(
    style: PlayerStyleConfig,
    onChange: (PlayerStyleConfig) -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column {
        SectionHeader(
            title = stringResource(R.string.playerstyle_style_title),
            caption = stringResource(R.string.playerstyle_style_caption)
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlayerControlStyle.entries.forEach { option ->
                val selected = option == style.controlStyle
                Surface(
                    onClick = { onChange(style.copy(controlStyle = option)) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) {
                        colors.primary.copy(alpha = 0.14f)
                    } else {
                        colors.surface.copy(alpha = 0.70f)
                    },
                    contentColor = if (selected) colors.primary else colors.onSurfaceVariant,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) {
                            colors.primary.copy(alpha = 0.70f)
                        } else {
                            colors.outlineVariant.copy(alpha = 0.50f)
                        }
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(option.labelRes),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(9.dp))

        Text(
            text = stringResource(style.controlStyle.captionRes),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = colors.onSurfaceVariant
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Цвета
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerColorsSection(
    style: PlayerStyleConfig,
    onChange: (PlayerStyleConfig) -> Unit,
    onPickColor: (PhonePlayerColorTarget) -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SectionHeader(
            title = stringResource(R.string.playerstyle_colors_title),
            caption = stringResource(R.string.playerstyle_colors_caption)
        )

        PlayerColorBlock(
            label = stringResource(R.string.playerstyle_accent_label),
            caption = stringResource(R.string.playerstyle_accent_caption),
            resolved = style.focusColor ?: colors.secondary,
            fromTheme = style.focusColor == null,
            onUseTheme = { onChange(style.copy(focusColor = null)) },
            onPickPreset = { color -> onChange(style.copy(focusColor = color)) },
            onPickCustom = { onPickColor(PhonePlayerColorTarget.ACCENT) },
        )

        PlayerColorBlock(
            label = stringResource(R.string.playerstyle_selected_label),
            caption = stringResource(R.string.playerstyle_selected_caption),
            resolved = style.selectedColor ?: colors.primary,
            fromTheme = style.selectedColor == null,
            onUseTheme = { onChange(style.copy(selectedColor = null)) },
            onPickPreset = { color -> onChange(style.copy(selectedColor = color)) },
            onPickCustom = { onPickColor(PhonePlayerColorTarget.SELECTED) },
        )

        PlayerColorBlock(
            label = stringResource(R.string.playerstyle_inactive_label),
            caption = stringResource(R.string.playerstyle_inactive_caption),
            resolved = style.inactiveColor ?: colors.surface,
            fromTheme = style.inactiveColor == null,
            onUseTheme = { onChange(style.copy(inactiveColor = null)) },
            onPickPreset = { color -> onChange(style.copy(inactiveColor = color)) },
            onPickCustom = { onPickColor(PhonePlayerColorTarget.INACTIVE) },
        )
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
    onPickCustom: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(resolved)
                    .border(1.dp, colors.outlineVariant, CircleShape)
            )

            Spacer(Modifier.width(10.dp))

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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = if (fromTheme) {
                    stringResource(R.string.theme_section_title)
                } else {
                    colorHex(resolved)
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeColorChip(
                color = resolved,
                active = fromTheme,
                onClick = onUseTheme
            )
            CustomColorChip(
                active = !fromTheme,
                onClick = onPickCustom
            )
        }

        Spacer(Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
private fun ThemeColorChip(
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) {
                colors.primary.copy(alpha = 0.45f)
            } else {
                colors.outlineVariant.copy(alpha = 0.50f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, colors.onSurface.copy(alpha = 0.35f), CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.theme_section_title),
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun CustomColorChip(
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) {
                colors.primary.copy(alpha = 0.45f)
            } else {
                colors.outlineVariant.copy(alpha = 0.50f)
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
                text = stringResource(R.string.color_picker_title),
                fontSize = 12.sp,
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
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.7f),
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
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Общие элементы
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(
    title: String,
    caption: String,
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

private fun colorHex(color: Color): String =
    String.format(Locale.ROOT, "#%06X", 0xFFFFFF and color.toArgb())
