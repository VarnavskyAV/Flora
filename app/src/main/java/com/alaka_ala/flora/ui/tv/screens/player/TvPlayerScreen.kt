package com.alaka_ala.flora.ui.tv.screens.player

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.player.models.VideoQualityOption
import com.alaka_ala.flora.domain.player.util.normalizeSubtitleName
import com.alaka_ala.flora.ui.viewmodel.player.PlayerViewModel
import com.alaka_ala.flora.ui.common.player.formatTime
import com.alaka_ala.flora.ui.common.player.model.PlayerPanel
import com.alaka_ala.flora.ui.common.player.model.PlayerSourceOption
import com.alaka_ala.flora.ui.common.player.model.PlayerUiState
import com.alaka_ala.flora.ui.common.player.model.SeasonInfo
import com.alaka_ala.flora.ui.common.player.model.TypeContent
import com.alaka_ala.flora.ui.common.theme.PlayerPalette
import com.alaka_ala.flora.ui.common.theme.PlayerStyleConfig
import com.alaka_ala.flora.ui.common.theme.resolvePlayerPalette
import kotlinx.coroutines.delay

private const val CONTROLS_AUTO_HIDE_DELAY_MS = 4_000L

// ═══════════════════════════════════════════════════════════════════════════════
//                          ЭКРАН ПЛЕЕРА ДЛЯ ТВ
// ═══════════════════════════════════════════════════════════════════════════════
//
// Управление пультом:
//   контролы скрыты  — Left/Right: перемотка ±10с, Center/Up/Down: показать контролы;
//   контролы видны   — D-pad: навигация по кнопкам и шкале, Center: нажать;
//   шкала в фокусе   — Left/Right: перемотка ±10с;
//   панель открыта   — контролы скрыты, D-pad ходит только по панели;
//   Back             — закрыть панель или выйти из плеера.

@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    activity: ComponentActivity,
    playerStyle: PlayerStyleConfig = PlayerStyleConfig(),
) {
    val exoPlayer = vm.player
    val panelOpen = state.openPanel != PlayerPanel.None
    val palette = resolvePlayerPalette(playerStyle)
    val currentSource = state.sources.firstOrNull { it.id == state.sourceId }
    val showVideoQuality = currentSource?.supportsManualVideoQuality == true

    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    val sourcesFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    var panelWasOpen by remember { mutableStateOf(false) }

    BackHandler {
        if (panelOpen) vm.closePanel() else activity.finish()
    }

    // Автоскрытие контролов. Пока открыта панель, таймер не работает.
    LaunchedEffect(
        state.isControlsVisible,
        state.isPlaying,
        panelOpen,
        state.userActivityVersion
    ) {
        if (state.isControlsVisible && state.isPlaying && !panelOpen) {
            delay(CONTROLS_AUTO_HIDE_DELAY_MS)
            vm.setControlsVisible(false)
        }
    }

    /*
     * Фокус — единый владелец для всех состояний экрана:
     *   панель открыта  → активный чип провайдера (и только он, контролы удалены из дерева);
     *   контролы видны  → play/pause при первом показе или кнопка панели после её закрытия;
     *   контролы скрыты → корневой Box, который перехватывает D-pad для перемотки и показа контролов.
     *
     * requestFocusAfterLayout ждёт кадр: AnimatedVisibility успевает добавить цель в фокусное дерево,
     * поэтому фокус не «проваливается» обратно на кнопки управления.
     */
    LaunchedEffect(panelOpen, state.isControlsVisible) {
        when {
            panelOpen -> {
                panelWasOpen = true
                panelFocus.requestFocusAfterLayout(attempts = 5)
            }
            state.isControlsVisible -> {
                val target = if (panelWasOpen) sourcesFocus else playPauseFocus
                panelWasOpen = false
                target.requestFocusAfterLayout(attempts = 4)
            }
            else -> {
                panelWasOpen = false
                rootFocus.requestFocusAfterLayout(attempts = 4)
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
                // Любая нажатая кнопка пульта продлевает жизнь контролов.
                vm.noteUserActivity()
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
        // 1) Плеер. AndroidView не должен перехватывать D-pad-фокус у Compose-интерфейса.
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    keepScreenOn = true
                    resizeMode = state.resizeMode.toAspectRatio()
                    isFocusable = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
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
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 26.dp, vertical = 15.dp)
            ) {
                Text(
                    text = hint,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 3) Контролы. При открытой панели они полностью убираются из композиции,
        //    чтобы D-pad не мог уйти на них и чтобы фокус принадлежал только панели.
        if (!panelOpen) {
            AnimatedVisibility(
                visible = state.isControlsVisible,
                enter = fadeIn(animationSpec = tween(160)),
                exit = fadeOut(animationSpec = tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                PlayerControls(
                    state = state,
                    vm = vm,
                    onBack = { activity.finish() },
                    playPauseFocus = playPauseFocus,
                    sourcesFocus = sourcesFocus,
                    palette = palette,
                )
            }
        }

        // 4) Панель плеера
        TvPanelHost(visible = panelOpen) {
            TvSourcesPanel(
                sources = state.sources,
                sourceId = state.sourceId,
                pendingSourceId = state.pendingSourceId,
                sourceError = state.sourceError,
                sourcesEnabled = state.pendingSourceId == null && !state.isLoadingContent,
                onSelectSource = vm::selectSource,
                translations = state.translations,
                translationIndex = state.translationIndex,
                seasons = state.seasons,
                seasonIndex = state.seasonIndex,
                episodes = state.currentSeasonEpisodes,
                episodeIndex = state.episodeIndex,
                subtitles = state.subtitles,
                subtitleKey = state.subtitleKey,
                videoQualities = state.videoQualities,
                selectedVideoQualityId = state.selectedVideoQualityId,
                showVideoQuality = showVideoQuality,
                videoQualityEnabled = state.pendingSourceId == null && !state.isLoadingContent,
                onSelectTranslation = vm::selectTranslation,
                onSelectSeason = vm::selectSeason,
                onSelectEpisode = {
                    vm.selectEpisode(it)
                    vm.closePanel()
                },
                onSelectSubtitle = vm::selectSubtitle,
                onSelectVideoQuality = vm::selectVideoQuality,
                onDismiss = vm::closePanel,
                selectedChipFocus = panelFocus,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 48.dp, vertical = 24.dp)
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth(),
            )
        }

        // 5) Буферизация
        if (state.isBuffering || state.isLoadingContent) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(42.dp),
                    color = Color.White,
                    strokeWidth = 3.dp
                )
            }
        }

        // 6) Ошибка воспроизведения
        state.error?.let { message ->
            PlayerErrorBanner(
                message = message,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 48.dp, vertical = 24.dp)
                    .padding(top = 82.dp)
                    .widthIn(max = 920.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// КОНТРОЛЫ ПОВЕРХ ВИДЕО
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayerControls(
    state: PlayerUiState,
    vm: PlayerViewModel,
    onBack: () -> Unit,
    playPauseFocus: FocusRequester,
    sourcesFocus: FocusRequester,
    palette: PlayerPalette,
) {
    val activeSourceTitle = state.sources.firstOrNull { it.id == state.sourceId }?.title

    Box(modifier = Modifier.fillMaxSize()) {
        TvPlayerTopBar(
            title = state.title,
            sourceTitle = activeSourceTitle,
            loading = state.isLoadingContent,
            resizeIcon = state.resizeMode.icon,
            resizeDescription = stringResource(state.resizeMode.labelRes),
            onBack = onBack,
            onCycleResize = vm::cycleResizeMode,
            palette = palette,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        TvPlayerCenterControls(
            isSeries = state.type == TypeContent.SERIES.name,
            isPlaying = state.isPlaying,
            onPrevious = vm::prevEpisode,
            onNext = vm::nextEpisode,
            onSeekBy = vm::seekBy,
            onTogglePlayPause = vm::togglePlayPause,
            playPauseFocus = playPauseFocus,
            palette = palette,
            modifier = Modifier.align(Alignment.Center)
        )

        TvPlayerBottomBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            showSourcesButton = state.sources.size > 1 ||
                    state.translations.isNotEmpty() ||
                    state.subtitles.isNotEmpty(),
            onSeekBy = vm::seekBy,
            onOpenSources = { vm.setPanel(PlayerPanel.Sources) },
            sourcesFocus = sourcesFocus,
            palette = palette,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun TvPlayerTopBar(
    title: String,
    sourceTitle: String?,
    loading: Boolean,
    resizeIcon: ImageVector,
    resizeDescription: String,
    onBack: () -> Unit,
    onCycleResize: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val titleText = title.ifBlank {
        if (loading) {
            stringResource(R.string.player_loading)
        } else {
            stringResource(R.string.player_title)
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.9f),
                        Color.Black.copy(alpha = 0.55f),
                        Color.Transparent
                    )
                )
            )
            .padding(start = 26.dp, end = 26.dp, top = 18.dp, bottom = 42.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvRoundButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            size = 48.dp,
            palette = palette,
        )

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                color = Color.White,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!sourceTitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(palette.focusContainer)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = sourceTitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.width(16.dp))

        TvLabelButton(
            icon = resizeIcon,
            label = resizeDescription,
            onClick = onCycleResize,
            palette = palette,
        )
    }
}

@Composable
private fun TvPlayerCenterControls(
    isSeries: Boolean,
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    playPauseFocus: FocusRequester,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSeries) {
            TvRoundButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.content_desc_prev_episode),
                onClick = onPrevious,
                size = 54.dp,
                palette = palette,
            )
        }

        TvRoundButton(
            icon = Icons.Filled.Replay10,
            contentDescription = stringResource(R.string.content_desc_seek_back),
            onClick = { onSeekBy(-10_000) },
            size = 58.dp,
            palette = palette,
        )

        TvRoundButton(
            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) {
                stringResource(R.string.content_desc_pause)
            } else {
                stringResource(R.string.content_desc_play)
            },
            onClick = onTogglePlayPause,
            size = 86.dp,
            emphasized = true,
            modifier = Modifier.focusRequester(playPauseFocus),
            palette = palette,
        )

        TvRoundButton(
            icon = Icons.Filled.Forward10,
            contentDescription = stringResource(R.string.content_desc_seek_forward),
            onClick = { onSeekBy(10_000) },
            size = 58.dp,
            palette = palette,
        )

        if (isSeries) {
            TvRoundButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.content_desc_next_episode),
                onClick = onNext,
                size = 54.dp,
                palette = palette,
            )
        }
    }
}

@Composable
private fun TvPlayerBottomBar(
    positionMs: Long,
    durationMs: Long,
    showSourcesButton: Boolean,
    onSeekBy: (Long) -> Unit,
    onOpenSources: () -> Unit,
    sourcesFocus: FocusRequester,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.55f),
                        Color.Black.copy(alpha = 0.92f)
                    )
                )
            )
            .padding(start = 32.dp, end = 32.dp, top = 44.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTime(positionMs),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.width(64.dp)
            )

            Spacer(Modifier.width(12.dp))

            TvSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeekBy = onSeekBy,
                palette = palette,
                onFocusDown = if (showSourcesButton) {
                    { sourcesFocus.requestFocus() }
                } else {
                    null
                },
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(12.dp))

            Text(
                text = formatTime(durationMs),
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                modifier = Modifier.width(64.dp)
            )
        }

        if (showSourcesButton) {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                TvActionChip(
                    icon = Icons.Filled.Tune,
                    text = stringResource(R.string.player_panel_title),
                    onClick = onOpenSources,
                    palette = palette,
                    modifier = Modifier.focusRequester(sourcesFocus)
                )
            }
        }
    }
}

/**
 * Крупная шкала просмотра для ТВ.
 *
 * Визуальная дорожка 8–10 dp с заметным бегунком; при фокусе добавляется акцентная
 * подложка, а Left/Right на пульте перематывают видео на 10 секунд без ухода фокуса.
 */
@Composable
private fun TvSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeekBy: (Long) -> Unit,
    palette: PlayerPalette,
    onFocusDown: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }

    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val trackHeight by animateDpAsState(
        targetValue = if (focused) 10.dp else 8.dp,
        animationSpec = tween(140),
        label = "tvSeekTrackHeight"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (focused) 20.dp else 12.dp,
        animationSpec = tween(140),
        label = "tvSeekThumbSize"
    )
    val focusBackground by animateColorAsState(
        targetValue = if (focused) {
            palette.focusContainer.copy(alpha = 0.16f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(140),
        label = "tvSeekFocusBackground"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (focused) palette.focusContainer else Color.White,
        animationSpec = tween(140),
        label = "tvSeekThumbColor"
    )

    val shape = RoundedCornerShape(14.dp)
    val positionText = formatTime(positionMs)
    val durationText = formatTime(durationMs)
    val positionDescription = stringResource(
        R.string.player_position_desc,
        positionText,
        durationText,
    )

    BoxWithConstraints(
        modifier = modifier
            .height(52.dp)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        onSeekBy(-10_000)
                        true
                    }
                    Key.DirectionRight -> {
                        onSeekBy(10_000)
                        true
                    }
                    Key.DirectionDown -> {
                        if (onFocusDown != null) {
                            onFocusDown()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .focusable()
            .clip(shape)
            .background(focusBackground)
            .border(
                width = if (focused) 1.5.dp else 0.dp,
                color = if (focused) palette.focusBorder else Color.Transparent,
                shape = shape
            )
            .semantics {
                contentDescription = positionDescription
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
            }
            .padding(horizontal = 10.dp)
    ) {
        val trackShape = RoundedCornerShape(50)

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(trackHeight)
                .clip(trackShape)
                .background(palette.progressTrack)
        )

        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction)
                    .height(trackHeight)
                    .clip(trackShape)
                    .background(palette.selectedContainer)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth - thumbSize) * fraction)
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbColor)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) palette.focusContent.copy(alpha = 0.9f) else Color.Transparent,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun TvActionChip(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.inactiveContainer,
            contentColor = palette.inactiveContent,
            focusedContainerColor = palette.focusContainer,
            focusedContentColor = palette.focusContent,
            pressedContainerColor = palette.focusContainer,
            pressedContentColor = palette.focusContent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(palette.focusContainer.copy(alpha = 0.45f), 10.dp)
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, palette.inactiveBorder),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, palette.focusBorder),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TvRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    emphasized: Boolean = false,
    palette: PlayerPalette,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .then(
                // Тень под полупрозрачной заливкой просвечивает сквозь неё
                // и выглядит как лишний круг внутри кнопки.
                if (palette.inactiveContainer.alpha >= 0.99f) {
                    Modifier.shadow(
                        elevation = if (emphasized) 14.dp else 6.dp,
                        shape = CircleShape,
                        ambientColor = palette.focusContainer.copy(
                            alpha = if (emphasized) 0.35f else 0f
                        ),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                } else {
                    Modifier
                }
            ),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.inactiveContainer,
            contentColor = palette.inactiveContent,
            focusedContainerColor = palette.focusContainer,
            focusedContentColor = palette.focusContent,
            pressedContainerColor = palette.focusContainer,
            pressedContentColor = palette.focusContent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = palette.focusContainer.copy(alpha = 0.45f),
                elevation = if (emphasized) 18.dp else 12.dp
            )
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, palette.inactiveBorder),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, palette.focusBorder),
                shape = CircleShape
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

@Composable
private fun TvLabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)

    Surface(
        onClick = onClick,
        modifier = modifier.then(
            if (palette.inactiveContainer.alpha >= 0.99f) {
                Modifier.shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = Color.Transparent,
                    spotColor = Color.Black.copy(alpha = 0.5f)
                )
            } else {
                Modifier
            }
        ),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.inactiveContainer,
            contentColor = palette.inactiveContent,
            focusedContainerColor = palette.focusContainer,
            focusedContentColor = palette.focusContent,
            pressedContainerColor = palette.focusContainer,
            pressedContentColor = palette.focusContent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(palette.focusContainer.copy(alpha = 0.45f), 10.dp)
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, palette.inactiveBorder),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, palette.focusBorder),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.84f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                shape = shape
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = Color(0xFFFFB4AB),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            color = Color(0xFFFFDAD6),
            fontSize = 16.sp,
            lineHeight = 21.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ШТОРКА ИСТОЧНИКОВ И ДОРОЖЕК
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TvPanelHost(
    visible: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(animationSpec = tween(160))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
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
            animationSpec = tween(220)
        ) + fadeOut(animationSpec = tween(150)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
private fun TvSourcesPanel(
    sources: List<PlayerSourceOption>,
    sourceId: String,
    pendingSourceId: String?,
    sourceError: String?,
    sourcesEnabled: Boolean,
    onSelectSource: (String) -> Unit,
    translations: List<String>,
    translationIndex: Int,
    seasons: List<SeasonInfo>,
    seasonIndex: Int,
    episodes: List<Int>,
    episodeIndex: Int,
    subtitles: List<String>,
    subtitleKey: String?,
    videoQualities: List<VideoQualityOption>,
    selectedVideoQualityId: String?,
    showVideoQuality: Boolean,
    videoQualityEnabled: Boolean,
    onSelectTranslation: (Int) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onSelectSubtitle: (String?) -> Unit,
    onSelectVideoQuality: (String?) -> Unit,
    onDismiss: () -> Unit,
    selectedChipFocus: FocusRequester,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val pendingSourceTitle = pendingSourceId?.let { id ->
        sources.firstOrNull { it.id == id }?.title
    }
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .shadow(
                elevation = 28.dp,
                shape = shape,
                ambientColor = palette.focusContainer.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.6f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.panelSurface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .border(
                width = 1.dp,
                color = palette.panelBorder,
                shape = shape
            )
            .focusGroup()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.player_panel_eyebrow),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.focusContainer,
                    letterSpacing = 2.sp
                )
                Text(
                    text = stringResource(R.string.player_panel_source_and_tracks),
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            PanelCloseButton(onClick = onDismiss, palette = palette)
        }

        if (sources.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_provider_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = sources,
                    key = { _, source -> source.id }
                ) { _, source ->
                    TvChip(
                        text = source.title,
                        selected = source.id == sourceId,
                        palette = palette,
                        // Выбранный и проверяемый провайдеры остаются фокусируемыми:
                        // иначе D-pad теряет фокус в момент старта загрузки.
                        enabled = source.id == sourceId ||
                                source.id == pendingSourceId ||
                                sourcesEnabled,
                        onClick = { onSelectSource(source.id) },
                        modifier = if (source.id == sourceId) {
                            Modifier.focusRequester(selectedChipFocus)
                        } else Modifier,
                    )
                }
            }

            if (pendingSourceId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = palette.focusContainer,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(
                            R.string.player_loading_source,
                            pendingSourceTitle ?: stringResource(R.string.player_source_fallback),
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }

            sourceError?.let { message ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (showVideoQuality && videoQualities.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_quality_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "video_quality_auto") {
                    TvChip(
                        text = stringResource(R.string.player_panel_auto),
                        selected = selectedVideoQualityId == null,
                        enabled = videoQualityEnabled,
                        onClick = { onSelectVideoQuality(null) },
                        palette = palette,
                    )
                }
                itemsIndexed(
                    items = videoQualities,
                    key = { _, quality -> "video_quality_${quality.id}" }
                ) { _, quality ->
                    TvChip(
                        text = quality.label,
                        selected = quality.id == selectedVideoQualityId,
                        enabled = videoQualityEnabled,
                        onClick = { onSelectVideoQuality(quality.id) },
                        palette = palette,
                    )
                }
            }
        }

        if (translations.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_audio_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = translations,
                    key = { idx, _ -> "translation_$idx" }
                ) { idx, name ->
                    TvChip(
                        text = name,
                        selected = idx == translationIndex,
                        onClick = { onSelectTranslation(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (seasons.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_season_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = seasons,
                    key = { _, season -> "season_${season.number}" }
                ) { idx, season ->
                    TvChip(
                        text = stringResource(R.string.common_season_number, season.number),
                        selected = idx == seasonIndex,
                        onClick = { onSelectSeason(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (episodes.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_episode_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = episodes,
                    key = { _, number -> "episode_$number" }
                ) { idx, number ->
                    TvChip(
                        text = number.toString(),
                        selected = idx == episodeIndex,
                        onClick = { onSelectEpisode(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (subtitles.isNotEmpty()) {
            TvPanelLabel(stringResource(R.string.player_panel_subtitles_tv), palette)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "subtitles_off") {
                    TvChip(
                        text = stringResource(R.string.player_panel_off),
                        selected = subtitleKey == null,
                        onClick = { onSelectSubtitle(null) },
                        palette = palette,
                    )
                }
                itemsIndexed(
                    items = subtitles,
                    key = { idx, _ -> "subtitle_$idx" }
                ) { _, name ->
                    val key = normalizeSubtitleName(name)
                    TvChip(
                        text = name,
                        selected = key == subtitleKey,
                        onClick = { onSelectSubtitle(key) },
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelCloseButton(
    onClick: () -> Unit,
    palette: PlayerPalette,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(42.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.panelInactiveContainer,
            contentColor = palette.panelInactiveContent,
            focusedContainerColor = palette.focusContainer,
            focusedContentColor = palette.focusContent,
            pressedContainerColor = palette.focusContainer,
            pressedContentColor = palette.focusContent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(palette.focusContainer.copy(alpha = 0.45f), 10.dp)
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, palette.panelInactiveBorder),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, palette.focusBorder),
                shape = CircleShape
            )
        )
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.action_close),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun TvPanelLabel(
    text: String,
    palette: PlayerPalette,
) {
    Row(
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(palette.focusContainer)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
private fun TvChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)

    Surface(
        onClick = onClick,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        enabled = enabled,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                palette.selectedContainer
            } else {
                palette.panelInactiveContainer
            },
            contentColor = if (selected) {
                palette.selectedContent
            } else {
                palette.panelInactiveContent
            },
            // Выбранный элемент остаётся основным цветом даже под фокусом:
            // фокус лишь добавляет рамку и масштаб.
            focusedContainerColor = if (selected) {
                palette.selectedContainer
            } else {
                palette.focusContainer
            },
            focusedContentColor = if (selected) {
                palette.selectedContent
            } else {
                palette.focusContent
            },
            pressedContainerColor = if (selected) {
                palette.selectedContainer
            } else {
                palette.focusContainer
            },
            pressedContentColor = if (selected) {
                palette.selectedContent
            } else {
                palette.focusContent
            },
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(palette.focusContainer.copy(alpha = 0.4f), 8.dp)
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border.None
            } else {
                Border(
                    border = BorderStroke(1.dp, palette.panelInactiveBorder),
                    shape = shape
                )
            },
            focusedBorder = Border(
                border = BorderStroke(2.dp, palette.focusBorder),
                shape = shape
            )
        ),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * FocusRequester.requestFocus бросает исключение, если узел ещё не добавлен в дерево.
 * Ждём кадр и пробуем несколько раз — это делает передачу фокуса панели устойчивой
 * к анимациям появления и перестроению LazyRow.
 */
private suspend fun FocusRequester.requestFocusAfterLayout(attempts: Int = 3) {
    repeat(attempts.coerceAtLeast(1)) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return
    }
}
