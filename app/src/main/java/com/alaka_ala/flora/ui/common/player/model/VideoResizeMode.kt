package com.alaka_ala.flora.ui.common.player.model

import androidx.annotation.StringRes
import androidx.annotation.OptIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.alaka_ala.flora.R

/** Режимы отображения видео. */
enum class VideoResizeMode(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Fit(R.string.video_resize_fit, Icons.Default.FitScreen),
    Fill(R.string.video_resize_fill, Icons.Default.AspectRatio),
    Zoom(R.string.video_resize_zoom, Icons.Default.ZoomOutMap),
    Fixed16x9(R.string.video_resize_16_9, Icons.Default.Crop169);

    /** Соответствие для media3 PlayerView. */
    @OptIn(UnstableApi::class)
    fun toAspectRatio(): Int = when (this) {
        Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        Fill -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        Zoom -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        Fixed16x9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    }
}
