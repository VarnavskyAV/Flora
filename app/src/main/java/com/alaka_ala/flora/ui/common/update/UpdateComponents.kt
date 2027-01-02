package com.alaka_ala.flora.ui.common.update

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon as TvIcon
import androidx.tv.material3.Surface as TvSurface
import androidx.tv.material3.Text as TvText
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import kotlinx.coroutines.delay

/** Размер файла в человекочитаемом виде («6,0 МБ»). */
fun formatUpdateBytes(context: Context, bytes: Long): String =
    Formatter.formatShortFileSize(context, maxOf(bytes, 0L))

/** Доля загрузки 0..1 или null, если размер файла неизвестен. */
fun UpdateUiState.Downloading.progressFraction(): Float? =
    totalBytes
        ?.takeIf { it > 0L }
        ?.let { total -> (downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) }

@Composable
fun downloadProgressLabel(state: UpdateUiState.Downloading): String {
    val context = LocalContext.current
    val resources = LocalResources.current
    val total = state.totalBytes
    val downloaded = formatUpdateBytes(context, state.downloadedBytes)
    return if (total != null && total > 0L) {
        val percent = ((state.downloadedBytes * 100L) / total).coerceIn(0L, 100L)
        resources.getString(
            R.string.update_progress,
            percent.toInt(),
            downloaded,
            formatUpdateBytes(context, total),
        )
    } else {
        downloaded
    }
}

/**
 * FocusRequester.requestFocus бросает исключение, если узел ещё не добавлен
 * в дерево (например, кнопка только что появилась после смены состояния).
 * Ждём кадр и пробуем несколько раз, чтобы передача фокуса на ТВ не терялась.
 */
suspend fun FocusRequester.requestFocusWhenReady(attempts: Int = 8): Boolean {
    repeat(attempts.coerceAtLeast(1)) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return true
        delay(32)
    }
    return false
}

@Composable
fun UpdateStatusBadge(
    icon: ImageVector,
    tint: Color,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(if (isTv) 80.dp else 48.dp)
            .background(tint.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (isTv) 40.dp else 24.dp),
        )
    }
}

/**
 * Кнопка действия, адаптированная под телефон (Material 3) и ТВ (tv-material
 * с крупным фокусом). На ТВ цвета заданы явно для каждого состояния: фон
 * фокуса/нажатия — акцентный, текст — контрастный onPrimary. Это важно,
 * потому что tv-material вычисляет часть цветов через собственную тему,
 * которой в приложении нет, и иначе текст может стать белым на светлом фоне.
 */
@Composable
fun UpdateActionButton(
    label: String,
    primary: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    icon: ImageVector? = null,
) {
    if (isTv) {
        val colors = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(18.dp)
        val interactionSource = remember { MutableInteractionSource() }
        val focused by interactionSource.collectIsFocusedAsState()

        val normalContainer = if (primary) colors.primary else colors.surfaceVariant.copy(alpha = 0.6f)
        val normalContent = if (primary) colors.onPrimary else colors.onSurface
        val focusedContainer = colors.primary
        val focusedContent = colors.onPrimary
        val contentColor = if (focused) focusedContent else normalContent

        TvSurface(
            onClick = onClick,
            modifier = modifier
                .height(56.dp)
                .then(
                    if (focusRequester != null) Modifier.focusRequester(focusRequester)
                    else Modifier
                ),
            shape = ClickableSurfaceDefaults.shape(shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = normalContainer,
                contentColor = normalContent,
                focusedContainerColor = focusedContainer,
                focusedContentColor = focusedContent,
                pressedContainerColor = focusedContainer,
                pressedContentColor = focusedContent,
                disabledContainerColor = colors.surfaceVariant.copy(alpha = 0.35f),
                disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.5f),
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
            border = ClickableSurfaceDefaults.border(
                border = if (primary) {
                    Border.None
                } else {
                    Border(
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
                        shape = shape,
                    )
                },
                focusedBorder = Border(
                    border = BorderStroke(2.dp, colors.onPrimary.copy(alpha = 0.85f)),
                    shape = shape,
                ),
                pressedBorder = Border(
                    border = BorderStroke(2.dp, colors.onPrimary.copy(alpha = 0.85f)),
                    shape = shape,
                ),
            ),
            interactionSource = interactionSource,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    TvIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                TvText(
                    text = label,
                    color = contentColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            PhoneActionContent(label = label, icon = icon)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            ),
        ) {
            PhoneActionContent(label = label, icon = icon)
        }
    }
}

@Composable
private fun PhoneActionContent(
    label: String,
    icon: ImageVector?,
) {
    if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
    }
    Text(
        text = label,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
