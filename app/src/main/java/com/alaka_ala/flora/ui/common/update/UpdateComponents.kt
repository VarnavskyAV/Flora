package com.alaka_ala.flora.ui.common.update

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.tv.material3.Surface as TvSurface
import androidx.tv.material3.Text as TvText
import com.alaka_ala.flora.R
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState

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

@Composable
fun UpdateStatusBadge(
    icon: ImageVector,
    tint: Color,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(if (isTv) 80.dp else 62.dp)
            .background(tint.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (isTv) 40.dp else 30.dp),
        )
    }
}

/**
 * Кнопка действия, адаптированная под телефон (Material 3) и ТВ (tv-material
 * с крупным фокусом). На ТВ фокус подсвечивается рамкой и увеличением.
 */
@Composable
fun UpdateActionButton(
    label: String,
    primary: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    if (isTv) {
        val shape = RoundedCornerShape(18.dp)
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
                containerColor = if (primary) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                contentColor = if (primary) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                focusedContainerColor = if (primary) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                focusedContentColor = if (primary) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.75f)),
                    shape = shape,
                ),
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                TvText(
                    text = label,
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
            modifier = modifier.height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(52.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            ),
        ) {
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
