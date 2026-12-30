package com.alaka_ala.flora.ui.common.player.model

import androidx.annotation.OptIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout

/** Режимы отображения видео. */
enum class VideoResizeMode(
    val label: String,
    val icon: ImageVector,
) {
    Fit("Вписать", Icons.Default.FitScreen),
    Fill("Растянуть", Icons.Default.AspectRatio),
    Zoom("Обрезка", Icons.Default.ZoomOutMap),
    Fixed16x9("16:9", Icons.Default.Crop169);

    /** Соответствие для media3 PlayerView. */
    @OptIn(UnstableApi::class)
    fun toAspectRatio(): Int = when (this) {
        Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        Fill -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        Zoom -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        Fixed16x9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    }
}
