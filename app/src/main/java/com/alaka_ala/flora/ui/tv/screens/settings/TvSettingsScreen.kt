package com.alaka_ala.flora.ui.tv.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.ui.theme.ThemeMode
import com.alaka_ala.flora.ui.theme.ThemePrimaryPresets
import com.alaka_ala.flora.ui.theme.ThemeSecondaryPresets
import com.alaka_ala.flora.ui.theme.ThemeViewModel
import com.alaka_ala.flora.ui.theme.TvColorPickerDialog
import com.alaka_ala.flora.ui.theme.backgroundPresetsFor

@Composable
fun TvSettingsScreen(
    viewModel: ThemeViewModel,
    onBack: () -> Unit
) {
    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

    val firstFocus = remember { FocusRequester() }

    BackHandler {
        onBack()
    }

    LaunchedEffect(Unit) {
        firstFocus.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 64.dp, vertical = 36.dp)
    ) {

        // HEADER

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TvBackButton(onClick = onBack)

            Column(
                modifier = Modifier.padding(start = 22.dp)
            ) {
                Text(
                    text = "Оформление",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "Настройте внешний вид приложения под себя",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // SETTINGS

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(
                top = 16.dp,
                bottom = 40.dp
            ),
            verticalArrangement = Arrangement.spacedBy(30.dp)
        ) {

            // THEME MODE

            item {
                SettingsSection(
                    title = "Режим оформления",
                    subtitle = "Выберите предпочитаемый режим"
                ) {
                    Column {
                        TvThemeModeRow(
                            title = "Системная",
                            description = "Следовать настройкам устройства",
                            selected = local.mode == ThemeMode.SYSTEM,
                            modifier = Modifier.focusRequester(firstFocus),
                            onSelect = {
                                local = local.copy(mode = ThemeMode.SYSTEM)
                                viewModel.setConfig(local)
                            }
                        )

                        TvThemeModeRow(
                            title = "Светлая",
                            description = "Светлое оформление приложения",
                            selected = local.mode == ThemeMode.LIGHT,
                            onSelect = {
                                local = local.copy(mode = ThemeMode.LIGHT)
                                viewModel.setConfig(local)
                            }
                        )

                        TvThemeModeRow(
                            title = "Тёмная",
                            description = "Тёмное оформление приложения",
                            selected = local.mode == ThemeMode.DARK,
                            onSelect = {
                                local = local.copy(mode = ThemeMode.DARK)
                                viewModel.setConfig(local)
                            }
                        )

                        TvThemeModeRow(
                            title = "Своя",
                            description = "Настроить цвета самостоятельно",
                            selected = local.mode == ThemeMode.CUSTOM,
                            onSelect = {
                                local = local.copy(mode = ThemeMode.CUSTOM)
                                viewModel.setConfig(local)
                            }
                        )
                    }
                }
            }

            // CUSTOM COLORS

            if (local.mode == ThemeMode.CUSTOM) {

                item {
                    SettingsSection(
                        title = "Основной цвет",
                        subtitle = "Главный цвет интерфейса"
                    ) {
                        Column {
                            TvColorPresetsRow(
                                presets = ThemePrimaryPresets,
                                selected = local.customPrimary,
                                onSelect = {
                                    local = local.copy(customPrimary = it)
                                    viewModel.setConfig(local)
                                }
                            )

                            TvTextButton(
                                text = "Свой цвет…",
                                onClick = { pickerTarget = PickerTarget.PRIMARY }
                            )
                        }
                    }
                }

                item {
                    SettingsSection(
                        title = "Акцентный цвет",
                        subtitle = "Дополнительные элементы интерфейса"
                    ) {
                        Column {
                            TvColorPresetsRow(
                                presets = ThemeSecondaryPresets,
                                selected = local.customSecondary,
                                onSelect = {
                                    local = local.copy(customSecondary = it)
                                    viewModel.setConfig(local)
                                }
                            )

                            TvTextButton(
                                text = "Свой цвет…",
                                onClick = { pickerTarget = PickerTarget.SECONDARY }
                            )
                        }
                    }
                }

                item {
                    SettingsSection(
                        title = "Цвет фона",
                        subtitle = "Фоновая поверхность приложения"
                    ) {
                        Column {
                            TvColorPresetsRow(
                                presets = backgroundPresetsFor(local.customBackground),
                                selected = local.customBackground,
                                onSelect = {
                                    local = local.copy(customBackground = it)
                                    viewModel.setConfig(local)
                                }
                            )

                            TvTextButton(
                                text = "Свой цвет…",
                                onClick = { pickerTarget = PickerTarget.BACKGROUND }
                            )
                        }
                    }
                }
            }

            // NAVIGATION BACKGROUND

            item {
                SettingsSection(
                    title = "Фон навигации",
                    subtitle = "Использовать фон приложения для панели навигации"
                ) {
                    TvCheckboxRow(
                        title = "Фон навигации как у приложения",
                        checked = local.navSameAsBackground,
                        onCheckedChange = {
                            local = local.copy(navSameAsBackground = it)
                            viewModel.setConfig(local)
                        }
                    )
                }
            }

            // PREVIEW

            item {
                SettingsSection(
                    title = "Предпросмотр",
                    subtitle = "Так будет выглядеть интерфейс Flora"
                ) {
                    TvThemePreviewCard()
                }
            }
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
                local = when (target) {
                    PickerTarget.PRIMARY -> local.copy(customPrimary = picked)
                    PickerTarget.SECONDARY -> local.copy(customSecondary = picked)
                    PickerTarget.BACKGROUND -> local.copy(customBackground = picked)
                }
                viewModel.setConfig(local)
                pickerTarget = null
            }
        )
    }
}

private enum class PickerTarget { PRIMARY, SECONDARY, BACKGROUND }

// -----------------------------------------------------
// BACK BUTTON
// -----------------------------------------------------

@Composable
private fun TvBackButton(
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "backScale"
    )

    Row(
        modifier = Modifier
            .padding(8.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
            }
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (focused)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.surfaceContainer
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "←",
            style = MaterialTheme.typography.titleLarge,
            color = if (focused)
                MaterialTheme.colorScheme.onPrimaryContainer
            else
                MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "Назад",
            modifier = Modifier.padding(start = 10.dp),
            style = MaterialTheme.typography.titleMedium,
            color = if (focused)
                MaterialTheme.colorScheme.onPrimaryContainer
            else
                MaterialTheme.colorScheme.onSurface
        )
    }
}

// -----------------------------------------------------
// SECTION
// -----------------------------------------------------

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(16.dp))

        content()
    }
}

// -----------------------------------------------------
// THEME MODE
// -----------------------------------------------------

@Composable
private fun TvThemeModeRow(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.025f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "modeScale"
    )

    val backgroundColor = when {
        focused -> MaterialTheme.colorScheme.primaryContainer
        selected -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    val borderColor = when {
        focused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.outlineVariant
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 9.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
            }
            .clip(RoundedCornerShape(18.dp))
            .background(backgroundColor)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 24.dp, vertical = 19.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (focused)
                    MaterialTheme.colorScheme.onPrimaryContainer
                else
                    MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (focused)
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        RadioButton(
            selected = selected,
            onClick = null
        )
    }
}

// -----------------------------------------------------
// CHECKBOX ROW
// -----------------------------------------------------

@Composable
private fun TvCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.025f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "checkboxScale"
    )

    val backgroundColor = when {
        focused -> MaterialTheme.colorScheme.primaryContainer
        checked -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    val borderColor = when {
        focused -> MaterialTheme.colorScheme.primary
        checked -> MaterialTheme.colorScheme.outlineVariant
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 9.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
            }
            .clip(RoundedCornerShape(18.dp))
            .background(backgroundColor)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 19.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (focused)
                    MaterialTheme.colorScheme.onPrimaryContainer
                else
                    MaterialTheme.colorScheme.onSurface
            )
        }

        androidx.compose.material3.Checkbox(
            checked = checked,
            onCheckedChange = null
        )
    }
}

// -----------------------------------------------------
// COLOR PRESETS
// -----------------------------------------------------

@Composable
private fun TvColorPresetsRow(
    presets: List<Color>,
    selected: Color,
    onSelect: (Color) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { color ->
            TvColorPreset(
                color = color,
                selected = color.toArgb() == selected.toArgb(),
                onClick = { onSelect(color) }
            )
        }
    }
}

@Composable
private fun TvColorPreset(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "colorScale"
    )

    Box(
        modifier = Modifier
            .padding(10.dp)
            .size(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
            }
            .clip(CircleShape)
            .background(color)
            .border(
                width = when {
                    focused -> 4.dp
                    selected -> 3.dp
                    else -> 1.dp
                },
                color = when {
                    focused -> MaterialTheme.colorScheme.primary
                    selected -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Выбранный цвет",
                tint = if (color.luminance() > 0.5f)
                    Color.Black
                else
                    Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

// -----------------------------------------------------
// TEXT BUTTON (TV)
// -----------------------------------------------------

@Composable
private fun TvTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "textButtonScale"
    )

    Row(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
            }
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (focused)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    Color.Transparent
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused)
                    MaterialTheme.colorScheme.primary
                else
                    Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused)
                MaterialTheme.colorScheme.onPrimaryContainer
            else
                MaterialTheme.colorScheme.primary
        )
    }
}

// -----------------------------------------------------
// PREVIEW (focusable)
// -----------------------------------------------------

@Composable
private fun TvThemePreviewCard(
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "previewScale"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 9.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(24.dp)
            )
            .focusable(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalArrangement = Arrangement.spacedBy(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            // POSTER

            Box(
                modifier = Modifier
                    .size(width = 190.dp, height = 260.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "FLORA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "CINEMA",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }

            // MOVIE INFORMATION

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Рекомендуем посмотреть",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "За гранью времени",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Фантастика  •  2026  •  2 ч. 15 мин.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "Путешествие сквозь пространство и время. " +
                            "История о выборе, надежде и будущем человечества.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(26.dp))

                // PRIMARY ACTION

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 17.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "▶   Смотреть",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // SECONDARY ACTION

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 17.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Подробнее",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}