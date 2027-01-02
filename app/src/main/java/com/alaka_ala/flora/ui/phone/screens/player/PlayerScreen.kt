package com.alaka_ala.flora.ui.phone.screens.player

import android.app.PictureInPictureParams
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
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
import com.alaka_ala.flora.ui.common.player.model.VideoResizeMode
import com.alaka_ala.flora.ui.common.theme.PlayerPalette
import com.alaka_ala.flora.ui.common.theme.PlayerStyleConfig
import com.alaka_ala.flora.ui.common.theme.resolvePlayerPalette
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════════════════════
//                              ЭКРАН ПЛЕЕРА
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    activity: ComponentActivity,
    onPlayerViewReady: (PlayerView) -> Unit = {},
    playerStyle: PlayerStyleConfig = PlayerStyleConfig(),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val exoPlayer = vm.player
    val palette = resolvePlayerPalette(playerStyle)
    val currentSource = state.sources.firstOrNull { it.id == state.sourceId }
    val showVideoQuality = currentSource?.supportsManualVideoQuality == true

    // Автоскрытие контролов
    LaunchedEffect(
        state.isControlsVisible,
        state.isPlaying,
        state.openPanel,
        state.userActivityVersion
    ) {
        if (state.isControlsVisible && state.isPlaying && state.openPanel == PlayerPanel.None) {
            delay(3500)
            vm.setControlsVisible(false)
        }
    }

    // ─── Жесты: горизонтальный seek ────────────────────────────────────────
    var seekDragStartMs by remember { mutableLongStateOf(0L) }
    var seekAccumulatedPx by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }

    // ─── Жесты: вертикальный (громкость/яркость) ──────────────────────────
    var verticalDragIsRight by remember { mutableStateOf(false) }
    var verticalDragActive by remember { mutableStateOf(false) }
    var verticalAccumulatedPx by remember { mutableFloatStateOf(0f) }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }
    var initialVolume by remember { mutableIntStateOf(0) }
    var initialBrightness by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(Unit) {
        initialBrightness = activity.window.attributes.screenBrightness
            .takeIf { it >= 0f } ?: 0.5f
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            // ─── Тап/двойной тап ───────────────────────────────────────────
            .pointerInput(state.openPanel) {
                if (state.openPanel != PlayerPanel.None) return@pointerInput
                detectTapGestures(
                    onTap = { vm.toggleControls() },
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) vm.seekBy(-10_000)
                        else vm.seekBy(10_000)
                    }
                )
            }
            // ─── Горизонтальный свайп — перемотка ──────────────────────────
            .pointerInput(state.openPanel) {
                if (state.openPanel != PlayerPanel.None) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        seekDragStartMs = exoPlayer.currentPosition
                        seekAccumulatedPx = 0f
                        isSeeking = true
                    },
                    onDragEnd = {
                        if (isSeeking) {
                            val deltaMs = (seekAccumulatedPx * 250f).toLong()
                            vm.seekTo((seekDragStartMs + deltaMs).coerceAtLeast(0L))
                        }
                        isSeeking = false
                        vm.setGestureHint(null)
                    },
                    onDragCancel = {
                        isSeeking = false
                        vm.setGestureHint(null)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        seekAccumulatedPx += dragAmount
                        val deltaMs = (seekAccumulatedPx * 250f).toLong()
                        val newPos = (seekDragStartMs + deltaMs).coerceAtLeast(0L)
                        vm.setGestureHint(
                            "⏩ ${formatTime(newPos)} / ${formatTime(exoPlayer.duration)}"
                        )
                    }
                )
            }
            // ─── Вертикальный свайп — громкость/яркость ────────────────────
            .pointerInput(state.openPanel) {
                if (state.openPanel != PlayerPanel.None) return@pointerInput

                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        if (verticalDragActive) return@detectVerticalDragGestures

                        verticalDragIsRight = offset.x > size.width / 2f
                        verticalAccumulatedPx = 0f
                        verticalDragActive = true

                        if (verticalDragIsRight) {
                            initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        } else {
                            initialBrightness = activity.window.attributes.screenBrightness
                                .takeIf { it >= 0f } ?: 0.5f
                        }
                    },
                    onDragEnd = {
                        verticalDragActive = false
                        vm.setGestureHint(null)
                    },
                    onDragCancel = {
                        verticalDragActive = false
                        vm.setGestureHint(null)
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        if (!verticalDragActive) return@detectVerticalDragGestures

                        verticalAccumulatedPx += -dragAmount
                        val fraction = verticalAccumulatedPx / size.height.toFloat()

                        if (verticalDragIsRight) {
                            val newVolume = (initialVolume + fraction * maxVolume)
                                .toInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume, 0)
                            val pct = if (maxVolume > 0) newVolume * 100 / maxVolume else 0
                            vm.setGestureHint("🔊 $pct%")
                        } else {
                            val newBrightness = (initialBrightness + fraction)
                                .coerceIn(0.01f, 1f)
                            val lp = activity.window.attributes
                            lp.screenBrightness = newBrightness
                            activity.window.attributes = lp
                            vm.setGestureHint("☀ ${(newBrightness * 100).toInt()}%")
                        }
                    }
                )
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
                    onPlayerViewReady(this)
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

        // 2) HUD жестов
        state.gestureHint?.let { hint ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(hint, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 3) Бейдж режима масштаба
        ResizeModeBadge(state.resizeMode, palette)

        // 4) Контролы
        AnimatedVisibility(
            visible = state.isControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                PlayerTopBar(
                    title = state.title,
                    resizeMode = state.resizeMode,
                    onBack = { activity.finish() },
                    onPip = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val w = view.width.takeIf { it > 0 } ?: 16
                            val h = view.height.takeIf { it > 0 } ?: 9
                            activity.enterPictureInPictureMode(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(w, h))
                                    .build()
                            )
                        }
                    },
                    onCycleResize = vm::cycleResizeMode,
                    palette = palette,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                )

                PlayerCenterControls(
                    isPlaying = state.isPlaying,
                    showSkipPrevNext = state.type == TypeContent.SERIES.name,
                    onPlayPause = vm::togglePlayPause,
                    onPrev = vm::prevEpisode,
                    onNext = vm::nextEpisode,
                    onRewind = { vm.seekBy(-10_000) },
                    onForward = { vm.seekBy(10_000) },
                    palette = palette,
                    modifier = Modifier.align(Alignment.Center)
                )

                PlayerBottomBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = vm::seekTo,
                    onOpenSources = { vm.setPanel(PlayerPanel.Sources) },
                    showSourcesButton = state.sources.size > 1 ||
                            state.translations.isNotEmpty() ||
                            state.subtitles.isNotEmpty(),
                    palette = palette,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                )
            }
        }

        // 5) Панель источников
        PanelHost(
            visible = state.openPanel == PlayerPanel.Sources,
            onDismiss = { vm.closePanel() }
        ) { panelModifier ->
            SourcesPanel(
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
                onDismiss = { vm.closePanel() },
                palette = palette,
                modifier = panelModifier.align(Alignment.BottomCenter)
            )
        }

        // 6) Буферизация
        if (state.isBuffering || state.isLoadingContent) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center),
                color = palette.focusContainer
            )
        }

        // 7) Ошибка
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
//                          PANEL HOST (анимация)
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun PanelHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit,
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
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
        Box(Modifier.fillMaxSize()) {
            content(Modifier)
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//                              UI КОМПОНЕНТЫ
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun PlayerTopBar(
    title: String,
    resizeMode: VideoResizeMode,
    onBack: () -> Unit,
    onPip: () -> Unit,
    onCycleResize: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(Color.Black.copy(0.7f), Color.Transparent))
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerCircleIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            palette = palette,
            size = 40.dp,
        )
        Text(
            title,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        PlayerCircleIconButton(
            icon = resizeMode.icon,
            contentDescription = stringResource(resizeMode.labelRes),
            onClick = onCycleResize,
            palette = palette,
            size = 40.dp,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PlayerCircleIconButton(
                icon = Icons.Default.PictureInPicture,
                contentDescription = stringResource(R.string.content_desc_pip),
                onClick = onPip,
                palette = palette,
                size = 40.dp,
            )
        }
    }
}

@Composable
fun PlayerCenterControls(
    isPlaying: Boolean,
    showSkipPrevNext: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSkipPrevNext) {
            PlayerCircleIconButton(
                icon = Icons.Default.SkipPrevious,
                contentDescription = stringResource(R.string.content_desc_prev_episode),
                onClick = onPrev,
                palette = palette,
                size = 48.dp,
            )
        }
        PlayerCircleIconButton(
            icon = Icons.Default.Replay10,
            contentDescription = stringResource(R.string.content_desc_seek_back),
            onClick = onRewind,
            palette = palette,
            size = 48.dp,
        )
        PlayerCircleIconButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) {
                stringResource(R.string.content_desc_pause)
            } else {
                stringResource(R.string.content_desc_play)
            },
            onClick = onPlayPause,
            palette = palette,
            size = 78.dp,
            emphasized = true,
        )
        PlayerCircleIconButton(
            icon = Icons.Default.Forward10,
            contentDescription = stringResource(R.string.content_desc_seek_forward),
            onClick = onForward,
            palette = palette,
            size = 48.dp,
        )
        if (showSkipPrevNext) {
            PlayerCircleIconButton(
                icon = Icons.Default.SkipNext,
                contentDescription = stringResource(R.string.content_desc_next_episode),
                onClick = onNext,
                palette = palette,
                size = 48.dp,
            )
        }
    }
}

@Composable
fun PlayerBottomBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onOpenSources: () -> Unit,
    showSourcesButton: Boolean,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    var sliderPos by remember { mutableFloatStateOf(positionMs.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(positionMs, isDragging) {
        if (!isDragging) sliderPos = positionMs.toFloat()
    }

    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.7f)))
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formatTime(positionMs), color = Color.White, fontSize = 12.sp)
            Slider(
                value = sliderPos.coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                onValueChange = { isDragging = true; sliderPos = it },
                onValueChangeFinished = { isDragging = false; onSeek(sliderPos.toLong()) },
                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = palette.focusContainer,
                    activeTrackColor = palette.focusContainer,
                    inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                    activeTickColor = palette.focusContainer,
                    inactiveTickColor = Color.White.copy(alpha = 0.24f),
                ),
            )
            Text(formatTime(durationMs), color = Color.White, fontSize = 12.sp)
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showSourcesButton) {
                Surface(
                    onClick = onOpenSources,
                    shape = RoundedCornerShape(50),
                    color = palette.inactiveContainer,
                    contentColor = palette.inactiveContent,
                    border = BorderStroke(1.dp, palette.inactiveBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = palette.inactiveContent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.player_panel_sources),
                            color = palette.inactiveContent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    emphasized: Boolean = false,
) {
    val container = if (emphasized) palette.focusContainer else palette.inactiveContainer
    val content = if (emphasized) palette.focusContent else palette.inactiveContent
    val borderColor = if (emphasized) palette.focusBorder else palette.inactiveBorder

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .then(
                // Тень под полупрозрачной заливкой просвечивает сквозь неё
                // и выглядит как лишний круг внутри кнопки, поэтому рисуем
                // её только для полностью непрозрачного фона.
                if (container.alpha >= 0.99f) {
                    Modifier.shadow(
                        elevation = if (emphasized) 10.dp else 3.dp,
                        shape = CircleShape,
                        ambientColor = palette.focusContainer.copy(
                            alpha = if (emphasized) 0.45f else 0f
                        ),
                        spotColor = Color.Black.copy(alpha = 0.42f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(container)
            .border(if (emphasized) 1.5.dp else 1.dp, borderColor, CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

/**
 * Единая панель: озвучки + сезоны + серии + субтитры.
 * Строки показываются только когда есть данные (у HDVB субтитров нет — строка скрыта).
 */
@Composable
fun SourcesPanel(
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
    palette: PlayerPalette,
    modifier: Modifier = Modifier,
) {
    val pendingSourceTitle = pendingSourceId?.let { id ->
        sources.firstOrNull { it.id == id }?.title
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Color.Black.copy(alpha = 0.95f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_panel_sources),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.weight(1f))
            PlayerCircleIconButton(
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.action_close),
                onClick = onDismiss,
                palette = palette,
                size = 40.dp,
            )
        }

        if (sources.isNotEmpty()) {
            PanelLabel(stringResource(R.string.player_panel_provider))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(sources, key = { _, source -> source.id }) { _, source ->
                    PlayerChip(
                        text = source.title,
                        selected = source.id == sourceId,
                        enabled = source.id == sourceId || sourcesEnabled,
                        onClick = { onSelectSource(source.id) },
                        palette = palette,
                    )
                }
            }

            if (pendingSourceId != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = palette.focusContainer,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.player_loading_source,
                            pendingSourceTitle ?: stringResource(R.string.player_source_fallback),
                        ),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp
                    )
                }
            }

            sourceError?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
        }

        if (showVideoQuality && videoQualities.isNotEmpty()) {
            PanelLabel(stringResource(R.string.player_panel_quality))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "video_quality_auto") {
                    PlayerChip(
                        text = stringResource(R.string.player_panel_auto),
                        selected = selectedVideoQualityId == null,
                        enabled = videoQualityEnabled,
                        onClick = { onSelectVideoQuality(null) },
                        palette = palette,
                    )
                }
                itemsIndexed(
                    items = videoQualities,
                    key = { _, quality -> "video_quality_${quality.id}" },
                ) { _, quality ->
                    PlayerChip(
                        text = quality.label,
                        selected = quality.id == selectedVideoQualityId,
                        enabled = videoQualityEnabled,
                        onClick = { onSelectVideoQuality(quality.id) },
                        palette = palette,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (translations.isNotEmpty()) {
            PanelLabel(stringResource(R.string.player_panel_audio))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(translations) { idx, name ->
                    PlayerChip(
                        text = name,
                        selected = idx == translationIndex,
                        onClick = { onSelectTranslation(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (seasons.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel(stringResource(R.string.player_panel_season))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(seasons) { idx, s ->
                    PlayerChip(
                        text = stringResource(R.string.common_season_number, s.number),
                        selected = idx == seasonIndex,
                        onClick = { onSelectSeason(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (episodes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel(stringResource(R.string.player_panel_episode))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(episodes) { idx, epNum ->
                    PlayerChip(
                        text = epNum.toString(),
                        selected = idx == episodeIndex,
                        onClick = { onSelectEpisode(idx) },
                        palette = palette,
                    )
                }
            }
        }

        if (subtitles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel(stringResource(R.string.player_panel_subtitles))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    PlayerChip(
                        text = stringResource(R.string.player_panel_off),
                        selected = subtitleKey == null,
                        onClick = { onSelectSubtitle(null) },
                        palette = palette,
                    )
                }
                itemsIndexed(subtitles) { _, name ->
                    val key = normalizeSubtitleName(name)
                    PlayerChip(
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
private fun PanelLabel(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.55f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
        letterSpacing = 1.sp
    )
}

@Composable
fun PlayerChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    palette: PlayerPalette,
    enabled: Boolean = true,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) palette.selectedContainer else palette.inactiveContainer,
        contentColor = if (selected) palette.selectedContent else palette.inactiveContent,
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, palette.inactiveBorder)
        },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

// ─── Бейдж режима масштабирования ───────────────────────────────────────────

@Composable
private fun BoxScope.ResizeModeBadge(
    mode: VideoResizeMode,
    palette: PlayerPalette,
) {
    var visible by remember { mutableStateOf(false) }
    var lastMode by remember { mutableStateOf(mode) }

    LaunchedEffect(mode) {
        if (mode != lastMode) {
            lastMode = mode
            visible = true
            delay(1200)
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 120.dp)
    ) {
        Row(
            Modifier
                .background(palette.inactiveContainer, RoundedCornerShape(50))
                .border(1.dp, palette.inactiveBorder, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                mode.icon,
                null,
                tint = palette.inactiveContent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(mode.labelRes),
                color = palette.inactiveContent,
                fontSize = 14.sp
            )
        }
    }
}
