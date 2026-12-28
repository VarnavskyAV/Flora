package com.alaka_ala.flora.ui.tv.screens.player

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.alaka_ala.flora.domain.player.util.normalizeSubtitleName
import com.alaka_ala.flora.ui.player.PlayerViewModel
import com.alaka_ala.flora.ui.player.formatTime
import com.alaka_ala.flora.ui.player.model.PlayerPanel
import com.alaka_ala.flora.ui.player.model.PlayerUiState
import com.alaka_ala.flora.ui.player.model.SeasonInfo
import com.alaka_ala.flora.ui.player.model.TypeContent
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════════════════════
//                          ЭКРАН ПЛЕЕРА ДЛЯ ТВ
// ═══════════════════════════════════════════════════════════════════════════════
//
// Управление пультом:
//   контролы скрыты  — Left/Right: перемотка ±10с, Center/Up/Down: показать контролы;
//   контролы видны   — D-pad: навигация по кнопкам, Center: нажать;
//   панель открыта   — D-pad: навигация по чипам, Back: закрыть панель;
//   Back             — закрыть панель или выйти из плеера.

@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    activity: ComponentActivity,
) {
    val exoPlayer = vm.player
    val panelOpen = state.openPanel != PlayerPanel.None

    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }

    BackHandler {
        if (panelOpen) vm.closePanel() else activity.finish()
    }

    // Автоскрытие контролов
    LaunchedEffect(state.isControlsVisible, state.isPlaying, panelOpen) {
        if (state.isControlsVisible && state.isPlaying && !panelOpen) {
            delay(4000)
            vm.setControlsVisible(false)
        }
    }

    // Фокус: панель → выбранный чип, контролы → play/pause, иначе → корень (перехват клавиш)
    LaunchedEffect(state.isControlsVisible, panelOpen) {
        runCatching {
            when {
                panelOpen -> panelFocus.requestFocus()
                state.isControlsVisible -> playPauseFocus.requestFocus()
                else -> rootFocus.requestFocus()
            }
        }
    }

    // HUD перемотки гаснет сам
    LaunchedEffect(state.gestureHint) {
        if (state.gestureHint != null) {
            delay(1500)
            vm.setGestureHint(null)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.MediaPlayPause -> {
                        vm.togglePlayPause()
                        true
                    }
                    Key.MediaRewind -> {
                        vm.seekBy(-10_000)
                        true
                    }
                    Key.MediaFastForward -> {
                        vm.seekBy(10_000)
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (!state.isControlsVisible && !panelOpen) {
                            vm.seekBy(if (event.key == Key.DirectionLeft) -10_000 else 10_000)
                            vm.setGestureHint(
                                "⏩ ${formatTime(exoPlayer.currentPosition)} / ${formatTime(exoPlayer.duration)}"
                            )
                            true
                        } else false
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter,
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!state.isControlsVisible && !panelOpen) {
                            vm.setControlsVisible(true)
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        // 1) Плеер
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    keepScreenOn = true
                    resizeMode = state.resizeMode.toAspectRatio()
                }
            },
            update = { pv ->
                pv.player = exoPlayer
                pv.useController = false
                val newMode = state.resizeMode.toAspectRatio()
                if (pv.resizeMode != newMode) pv.resizeMode = newMode
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.player = null }
        )

        // 2) HUD перемотки
        state.gestureHint?.let { hint ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(hint, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 3) Контролы
        AnimatedVisibility(
            visible = state.isControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                // Верхняя панель: назад + название + масштаб
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        onClick = { activity.finish() },
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        state.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TvIconButton(
                        icon = state.resizeMode.icon,
                        contentDescription = state.resizeMode.label,
                        onClick = vm::cycleResizeMode,
                    )
                }

                // Центр: перемотка / play-pause / серии
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.type == TypeContent.SERIES.name) {
                        TvIconButton(
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = "Предыдущая серия",
                            onClick = vm::prevEpisode,
                        )
                    }
                    TvIconButton(
                        icon = Icons.Default.Replay10,
                        contentDescription = "Назад 10 секунд",
                        onClick = { vm.seekBy(-10_000) },
                    )
                    TvIconButton(
                        icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Пауза" else "Играть",
                        onClick = vm::togglePlayPause,
                        size = 72,
                        modifier = Modifier.focusRequester(playPauseFocus),
                    )
                    TvIconButton(
                        icon = Icons.Default.Forward10,
                        contentDescription = "Вперёд 10 секунд",
                        onClick = { vm.seekBy(10_000) },
                    )
                    if (state.type == TypeContent.SERIES.name) {
                        TvIconButton(
                            icon = Icons.Default.SkipNext,
                            contentDescription = "Следующая серия",
                            onClick = vm::nextEpisode,
                        )
                    }
                }

                // Нижняя панель: позиция + прогресс + источники
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatTime(state.positionMs), color = Color.White, fontSize = 14.sp)
                        LinearProgressIndicator(
                            progress = {
                                if (state.durationMs > 0) {
                                    (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
                                } else 0f
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                                .height(4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.25f),
                        )
                        Text(formatTime(state.durationMs), color = Color.White, fontSize = 14.sp)
                    }
                    if (state.translations.isNotEmpty() || state.subtitles.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            onClick = { vm.setPanel(PlayerPanel.Sources) },
                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = Color.White.copy(alpha = 0.12f),
                                contentColor = Color.White,
                                focusedContainerColor = MaterialTheme.colorScheme.primary,
                                focusedContentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Источники", fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        // 4) Панель источников
        TvPanelHost(visible = panelOpen) {
            TvSourcesPanel(
                translations = state.translations,
                translationIndex = state.translationIndex,
                seasons = state.seasons,
                seasonIndex = state.seasonIndex,
                episodes = state.currentSeasonEpisodes,
                episodeIndex = state.episodeIndex,
                subtitles = state.subtitles,
                subtitleKey = state.subtitleKey,
                onSelectTranslation = vm::selectTranslation,
                onSelectSeason = vm::selectSeason,
                onSelectEpisode = {
                    vm.selectEpisode(it)
                    vm.closePanel()
                },
                onSelectSubtitle = vm::selectSubtitle,
                onDismiss = vm::closePanel,
                selectedChipFocus = panelFocus,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 5) Буферизация
        if (state.isBuffering) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // 6) Ошибка
        state.error?.let { err ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(err, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//                              UI КОМПОНЕНТЫ
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun TvIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 48,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.12f),
            contentColor = Color.White,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shape = CircleShape,
            )
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, modifier = Modifier.size((size / 2).dp))
        }
    }
}

@Composable
private fun TvPanelHost(
    visible: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(200))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(280)
        ) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(240)
        ) + fadeOut(animationSpec = tween(160)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
private fun TvSourcesPanel(
    translations: List<String>,
    translationIndex: Int,
    seasons: List<SeasonInfo>,
    seasonIndex: Int,
    episodes: List<Int>,
    episodeIndex: Int,
    subtitles: List<String>,
    subtitleKey: String?,
    onSelectTranslation: (Int) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onSelectSubtitle: (String?) -> Unit,
    onDismiss: () -> Unit,
    selectedChipFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.95f))
            .padding(vertical = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Источники", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TvIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Закрыть",
                onClick = onDismiss,
                size = 40,
            )
        }

        if (translations.isNotEmpty()) {
            TvPanelLabel("Озвучка")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(translations) { idx, name ->
                    TvChip(
                        text = name,
                        selected = idx == translationIndex,
                        onClick = { onSelectTranslation(idx) },
                        modifier = if (idx == translationIndex) {
                            Modifier.focusRequester(selectedChipFocus)
                        } else Modifier,
                    )
                }
            }
        }

        if (seasons.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TvPanelLabel("Сезон")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(seasons) { idx, s ->
                    TvChip(
                        text = "Сезон ${s.number}",
                        selected = idx == seasonIndex,
                        onClick = { onSelectSeason(idx) },
                    )
                }
            }
        }

        if (episodes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TvPanelLabel("Серия")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(episodes) { idx, epNum ->
                    TvChip(
                        text = epNum.toString(),
                        selected = idx == episodeIndex,
                        onClick = { onSelectEpisode(idx) },
                    )
                }
            }
        }

        if (subtitles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TvPanelLabel("Субтитры")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    TvChip(
                        text = "Выкл",
                        selected = subtitleKey == null,
                        onClick = { onSelectSubtitle(null) },
                    )
                }
                itemsIndexed(subtitles) { _, name ->
                    val key = normalizeSubtitleName(name)
                    TvChip(
                        text = name,
                        selected = key == subtitleKey,
                        onClick = { onSelectSubtitle(key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvPanelLabel(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.55f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp),
        letterSpacing = 1.sp
    )
}

@Composable
private fun TvChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f),
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White),
                shape = RoundedCornerShape(50),
            )
        ),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
