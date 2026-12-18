package com.alaka_ala.flora.ui.phone.screens.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.alaka_ala.flora.ui.theme.ColorPickerDialog
import com.alaka_ala.flora.ui.theme.ThemeMode
import com.alaka_ala.flora.ui.theme.ThemePrimaryPresets
import com.alaka_ala.flora.ui.theme.ThemeSecondaryPresets
import com.alaka_ala.flora.ui.theme.ThemeViewModel
import com.alaka_ala.flora.ui.theme.backgroundPresetsFor

@Composable
fun ThemeSettingsScreen(
    navController: NavHostController,
    viewModel: ThemeViewModel,
) {
    val density = LocalDensity.current
    val statusBarHeightDp = with(density) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    val headerHeightDp = statusBarHeightDp

    val saved by viewModel.config.collectAsState()
    var local by remember(saved) { mutableStateOf(saved) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = headerHeightDp, bottom = 8.dp, start = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = "Оформление",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Тема",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                ) {
                    Column {
                        ThemeModeRow("Системная", local.mode == ThemeMode.SYSTEM) {
                            local = local.copy(mode = ThemeMode.SYSTEM)
                            viewModel.setConfig(local)
                        }
                        ThemeModeRow("Светлая", local.mode == ThemeMode.LIGHT) {
                            local = local.copy(mode = ThemeMode.LIGHT)
                            viewModel.setConfig(local)
                        }
                        ThemeModeRow("Тёмная", local.mode == ThemeMode.DARK) {
                            local = local.copy(mode = ThemeMode.DARK)
                            viewModel.setConfig(local)
                        }
                        ThemeModeRow("Своя", local.mode == ThemeMode.CUSTOM) {
                            local = local.copy(mode = ThemeMode.CUSTOM)
                            viewModel.setConfig(local)
                        }
                    }
                }
            }

            if (local.mode == ThemeMode.CUSTOM) {
                item {
                    Text(
                        text = "Основной цвет",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item {
                    ColorPresetsRow(
                        presets = ThemePrimaryPresets,
                        selected = local.customPrimary,
                        onSelect = {
                            local = local.copy(customPrimary = it)
                            viewModel.setConfig(local)
                        },
                    )
                }
                item {
                    TextButton(onClick = { pickerTarget = PickerTarget.PRIMARY }) {
                        Text(
                            text = "Свой цвет…",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                item {
                    Text(
                        text = "Акцент",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item {
                    ColorPresetsRow(
                        presets = ThemeSecondaryPresets,
                        selected = local.customSecondary,
                        onSelect = {
                            local = local.copy(customSecondary = it)
                            viewModel.setConfig(local)
                        },
                    )
                }
                item {
                    TextButton(onClick = { pickerTarget = PickerTarget.SECONDARY }) {
                        Text(
                            text = "Свой цвет…",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                item {
                    Text(
                        text = "Фон",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item {
                    ColorPresetsRow(
                        presets = backgroundPresetsFor(local.customBackground),
                        selected = local.customBackground,
                        onSelect = {
                            local = local.copy(customBackground = it)
                            viewModel.setConfig(local)
                        },
                    )
                }
                item {
                    TextButton(onClick = { pickerTarget = PickerTarget.BACKGROUND }) {
                        Text(
                            text = "Свой цвет…",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            local = local.copy(
                                navSameAsBackground = !local.navSameAsBackground
                            )
                            viewModel.setConfig(local)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = local.navSameAsBackground,
                        onCheckedChange = {
                            local = local.copy(navSameAsBackground = it)
                            viewModel.setConfig(local)
                        }
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Фон навигации как у приложения",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            item {
                Text(
                    text = "Превью",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            item {
                ThemePreviewCard()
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

@Composable
private fun ThemeModeRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.size(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ColorPresetsRow(
    presets: List<Color>,
    selected: Color,
    onSelect: (Color) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        presets.forEach { color ->
            val isSelected = color.toArgb() == selected.toArgb()
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                width = 3.dp,
                                color = MaterialTheme.colorScheme.onBackground,
                                shape = CircleShape,
                            )
                        } else Modifier
                    )
                    .clickable { onSelect(color) },
            )
        }
    }
}

@Composable
private fun ThemePreviewCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Название фильма",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Описание и год",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Основная кнопка",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Акцентный элемент",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}