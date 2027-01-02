package com.alaka_ala.flora.ui.tv.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface as TvSurface
import androidx.tv.material3.Text
import com.alaka_ala.flora.BuildConfig
import com.alaka_ala.flora.FloraApplication
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.AccountSyncFrequency
import com.alaka_ala.flora.domain.player.source.collapse.CollapsePlaybackPreferences
import com.alaka_ala.flora.domain.player.source.collapse.CollapseStreamPreference
import com.alaka_ala.flora.ui.common.account.titleRes
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel

/**
 * Хаб настроек ТВ. Экран больше не посвящён только оформлению: здесь собраны
 * все разделы приложения, а справа показано, что выбрано сейчас.
 */
@Composable
fun TvSettingsScreen(
    viewModel: ThemeViewModel,
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenPlayerStyle: () -> Unit,
    onOpenSource: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val config by viewModel.config.collectAsState()
    val context = LocalContext.current
    val preferences = remember { CollapsePlaybackPreferences(context) }
    val selectedStream = preferences.getPreferredStream()
    val accountController = remember {
        (context.applicationContext as FloraApplication).profileEnvironment.accountController
    }
    val accountState by accountController.state.collectAsState()
    val syncFrequency = accountState.syncFrequency
    val firstFocus = remember { FocusRequester() }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    val tiles = listOf(
        SettingsTileData(
            title = stringResource(R.string.profile_app_appearance),
            description = stringResource(R.string.profile_app_appearance_desc),
            badge = stringResource(config.mode.labelRes),
            icon = Icons.Outlined.Palette,
            onClick = onOpenAppearance,
        ),
        SettingsTileData(
            title = stringResource(R.string.theme_player_section_title),
            description = stringResource(R.string.settings_tv_tile_player_desc),
            badge = stringResource(config.playerStyle.controlStyle.labelRes),
            icon = Icons.Filled.PlayArrow,
            onClick = onOpenPlayerStyle,
        ),
        SettingsTileData(
            title = stringResource(R.string.settings_tv_overview_source),
            description = stringResource(R.string.settings_tv_tile_source_desc),
            badge = stringResource(selectedStream.titleRes),
            icon = Icons.Filled.Tune,
            onClick = onOpenSource,
        ),
        SettingsTileData(
            title = stringResource(R.string.settings_sync_title),
            description = stringResource(R.string.settings_sync_tv_tile_desc),
            badge = stringResource(syncFrequency.titleRes()),
            icon = Icons.Outlined.Sync,
            onClick = onOpenSync,
        ),
        SettingsTileData(
            title = stringResource(R.string.updates_title),
            description = stringResource(R.string.profile_app_update_desc),
            badge = null,
            icon = Icons.Outlined.SystemUpdate,
            onClick = onOpenUpdates,
        ),
        SettingsTileData(
            title = stringResource(R.string.profile_app_about),
            description = stringResource(R.string.tv_profile_about_desc),
            badge = null,
            icon = Icons.Outlined.Info,
            onClick = onOpenAbout,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 52.dp, end = 56.dp, top = 28.dp, bottom = 28.dp)
    ) {
        SettingsHubHeader(onBack = onBack)

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(tiles) { index, tile ->
                    SettingsTileCard(
                        tile = tile,
                        modifier = if (index == 0) {
                            Modifier.focusRequester(firstFocus)
                        } else {
                            Modifier
                        },
                    )
                }
            }

            SettingsOverviewPanel(
                config = config,
                stream = selectedStream,
                syncFrequency = syncFrequency,
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun SettingsHubHeader(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsBackButton(onClick = onBack)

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
                letterSpacing = 2.sp,
            )
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
            )
            Text(
                text = stringResource(R.string.settings_tv_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = colors.onSurfaceVariant,
            )
        }

        VersionBadge()
    }
}

@Composable
private fun VersionBadge() {
    M3Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Flora ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SettingsBackButton(onClick: () -> Unit) {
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
                border = BorderStroke(
                    1.dp,
                    colors.outlineVariant.copy(alpha = 0.6f),
                ),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = CircleShape,
            ),
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private data class SettingsTileData(
    val title: String,
    val description: String,
    val badge: String?,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun SettingsTileCard(
    tile: SettingsTileData,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = tween(140),
        label = "settingsTileScale",
    )
    val shape = RoundedCornerShape(20.dp)

    TvSurface(
        onClick = tile.onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.78f)),
                shape = shape,
            ),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LocalContentColor.current.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tile.title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!tile.badge.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        TileBadge(tile.badge)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tile.description,
                    fontSize = 13.sp,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = LocalContentColor.current.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TileBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(LocalContentColor.current.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsOverviewPanel(
    config: ThemeConfig,
    stream: CollapseStreamPreference,
    syncFrequency: AccountSyncFrequency,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_tv_overview_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        M3Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(28.dp),
            color = colors.surface.copy(alpha = 0.72f),
            border = BorderStroke(
                1.dp,
                colors.outlineVariant.copy(alpha = 0.45f),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(colors.primary, colors.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "F",
                            color = colors.onPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "FLORA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            letterSpacing = 2.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(
                                R.string.about_version,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                OverviewRow(
                    icon = Icons.Outlined.Palette,
                    label = stringResource(R.string.theme_section_title),
                    value = stringResource(config.mode.labelRes),
                )
                OverviewRow(
                    icon = Icons.Filled.PlayArrow,
                    label = stringResource(R.string.theme_player_section_title),
                    value = stringResource(config.playerStyle.controlStyle.labelRes),
                )
                OverviewRow(
                    icon = Icons.Filled.Tune,
                    label = stringResource(R.string.settings_tv_overview_source),
                    value = stringResource(stream.titleRes),
                )
                OverviewRow(
                    icon = Icons.Outlined.Sync,
                    label = stringResource(R.string.settings_sync_overview_label),
                    value = stringResource(syncFrequency.titleRes()),
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OverviewColorChip(
                        label = stringResource(R.string.theme_preview_primary_short),
                        color = colors.primary,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewColorChip(
                        label = stringResource(R.string.theme_preview_accent_short),
                        color = colors.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewColorChip(
                        label = stringResource(R.string.theme_preview_background_short),
                        color = colors.background,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.weight(1f))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.theme_auto_save),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.settings_tv_open_hint),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = colors.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun OverviewRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OverviewColorChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.7f), CircleShape)
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
