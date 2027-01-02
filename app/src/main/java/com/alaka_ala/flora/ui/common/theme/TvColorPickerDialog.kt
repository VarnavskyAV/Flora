package com.alaka_ala.flora.ui.common.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import kotlin.math.abs

@Composable
fun TvColorPickerDialog(
    initial: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit,
) {
    val initialHsl = remember(initial) { initial.toHsl() }
    var hue by remember(initial) { mutableStateOf(initialHsl[0]) }
    var saturation by remember(initial) { mutableStateOf(initialHsl[1]) }
    var lightness by remember(initial) { mutableStateOf(initialHsl[2]) }

    val current = remember(hue, saturation, lightness) {
        hslToColor(hue, saturation, lightness)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(current) }) {
                Text(stringResource(R.string.action_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        title = { Text(stringResource(R.string.color_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Превью
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(current)
                            .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    )
                    Text(
                        text = "#%08X".format(current.toArgb()),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                // Оттенок
                ChannelRow(
                    label = stringResource(R.string.color_picker_hue),
                    value = hue,
                    range = 0f..360f,
                    step = 5f,
                    onChange = { hue = it }
                )

                // Насыщенность
                ChannelRow(
                    label = stringResource(R.string.color_picker_saturation),
                    value = saturation,
                    range = 0f..1f,
                    step = 0.02f,
                    onChange = { saturation = it }
                )

                // Яркость
                ChannelRow(
                    label = stringResource(R.string.color_picker_brightness),
                    value = lightness,
                    range = 0f..1f,
                    step = 0.02f,
                    onChange = { lightness = it }
                )
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun ChannelRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(
            text = "$label: ${"%.0f".format(value * if (range.endInclusive > 1f) 1f else 100f)}",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvStepButton(
                text = "−",
                onClick = {
                    val next = (value - step).coerceIn(range.start, range.endInclusive)
                    onChange(next)
                }
            )
            TvStepButton(
                text = "+",
                onClick = {
                    val next = (value + step).coerceIn(range.start, range.endInclusive)
                    onChange(next)
                }
            )
        }
    }
}

@Composable
private fun TvStepButton(
    text: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(44.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (focused) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge
        )
    }
}
