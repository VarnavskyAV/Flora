package com.alaka_ala.flora.ui.phone.screens.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.alaka_ala.flora.common.normalizeSubtitleName
import com.alaka_ala.flora.ui.phone.screens.player.models.PlayerUiState
import com.alaka_ala.flora.ui.phone.screens.player.models.SeasonInfo
import com.alaka_ala.flora.ui.phone.screens.player.models.TypeContent
import com.alaka_ala.flora.ui.phone.screens.player.strategy.collapse.CollapseExtraState
import com.alaka_ala.flora.ui.phone.screens.player.strategy.collapse.PlayerCollapseViewModel
import com.alaka_ala.flora.ui.theme.FloraTheme
import kotlinx.coroutines.delay

private const val TAG_ACT = "CollapseTracks"

// ═══════════════════════════════════════════════════════════════════════════════
//                                  ACTIVITY
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(UnstableApi::class)
class PlayerCollapseActivity : ComponentActivity() {

    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val movieId = intent.getStringExtra("movieId")
        val type = intent.getStringExtra("type") ?: TypeContent.MOVIE.name
        val startTr = intent.getIntExtra("startTranslation", 0)
        val startS = intent.getIntExtra("startSeason", 0)
        val startE = intent.getIntExtra("startEpisode", 0)

        setContent {
            FloraTheme {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    PlayerCollapseRoot(
                        activity = this,
                        movieId = movieId ?: "-1",
                        type = type,
                        startTr = startTr,
                        startS = startS,
                        startE = startE
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && exoPlayer?.isPlaying == true) {
            val pip = buildPipParams() ?: return
            enterPictureInPictureMode(pip)
        }
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return null

        val w = playerView?.width ?: 16
        val h = playerView?.height ?: 9
        val ratio = if (w > 0 && h > 0) Rational(w, h) else Rational(16, 9)
        return PictureInPictureParams.Builder().setAspectRatio(ratio).build()
    }

    @Composable
    private fun PlayerCollapseRoot(
        activity: ComponentActivity,
        movieId: String,
        type: String,
        startTr: Int,
        startS: Int,
        startE: Int,
        vm: PlayerCollapseViewModel = viewModel()
    ) {
        val context = LocalContext.current
        val state by vm.uiState.collectAsStateWithLifecycle()
        val extra by vm.extra.collectAsStateWithLifecycle()

        val player = remember {
            val http = DefaultHttpDataSource.Factory()
                .setUserAgent(
                    "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .setDefaultRequestProperties(
                    mapOf(
                        "Referer" to "https://api1625847679.tobaco.ws/",
                        "Origin" to "https://api1625847679.tobaco.ws",
                        "Cookie" to "_uid=e1a13e52-7a50-4885-b94f-28886a3eba55"
                    )
                )
                .setAllowCrossProtocolRedirects(true)

            val upstream = DefaultDataSource.Factory(context, http)
            ExoPlayer.Builder(context, DefaultMediaSourceFactory(upstream))
                .build()
                .also {
                    Log.w(TAG_ACT, "ExoPlayer built: $it")
                    exoPlayer = it
                }
        }

        // Объединяем установку exoPlayer и init в один LaunchedEffect,
        // чтобы exoPlayer гарантированно был установлен до init.
        LaunchedEffect(player, movieId) {
            vm.exoPlayer = player
            vm.init(movieId, type, startTr, startS, startE)
        }

        LaunchedEffect(player) {
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) vm.nextEpisode()
                }
            })
        }

        DisposableEffect(Unit) {
            onDispose {
                vm.exoPlayer = null
                player.release()
                exoPlayer = null
            }
        }

        PlayerCollapseContent(
            state = state,
            extra = extra,
            exoPlayer = player,
            vm = vm,
            activity = activity,
            onPlayerViewReady = { playerView = it }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//                              PLAYER CONTENT
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(UnstableApi::class)
@Composable
fun PlayerCollapseContent(
    state: PlayerUiState,
    extra: CollapseExtraState,
    exoPlayer: ExoPlayer,
    vm: PlayerCollapseViewModel,
    activity: ComponentActivity,
    onPlayerViewReady: (PlayerView) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current

    LaunchedEffect(state.isControlsVisible, state.isPlaying, state.openPanel) {
        if (state.isControlsVisible && state.isPlaying && state.openPanel == PlayerPanel.None) {
            delay(3500)
            vm.setControlsVisible(false)
        }
    }

    // ─── Жесты ─────────────────────────────────────────────────────────────
    var seekDragStartMs by remember { mutableLongStateOf(0L) }
    var seekAccumulatedPx by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }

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
        ResizeModeBadge(state.resizeMode)

        // 4) Контролы
        AnimatedVisibility(
            visible = state.isControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                PlayerTopBarCollapse(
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
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                )

                PlayerCollapseCenterControls(
                    isPlaying = state.isPlaying,
                    showSkipPrevNext = state.type == TypeContent.SERIES.name,
                    onPlayPause = vm::togglePlayPause,
                    onPrev = vm::prevEpisode,
                    onNext = vm::nextEpisode,
                    onRewind = { vm.seekBy(-10_000) },
                    onForward = { vm.seekBy(10_000) },
                    modifier = Modifier.align(Alignment.Center)
                )

                PlayerCollapseBottomBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = vm::seekTo,
                    onOpenSources = { vm.setPanel(PlayerPanel.Sources) },
                    showSourcesButton = state.translations.isNotEmpty() ||
                            extra.currentEpisodeSubtitles.isNotEmpty(),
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
            CollapseSourcesPanel(
                translations = state.translations,
                translationIndex = state.translationIndex,
                seasons = state.seasons,
                seasonIndex = state.seasonIndex,
                episodes = state.currentSeasonEpisodes,
                episodeIndex = state.episodeIndex,
                subtitles = extra.currentEpisodeSubtitles,
                subtitleKey = extra.subtitleKey,
                onSelectTranslation = vm::selectTranslation,
                onSelectSeason = vm::selectSeason,
                onSelectEpisode = {
                    vm.selectEpisode(it)
                    vm.closePanel()
                },
                onSelectSubtitle = vm::selectSubtitle,
                onDismiss = { vm.closePanel() },
                modifier = panelModifier.align(Alignment.BottomCenter)
            )
        }

        // 6) Буферизация
        if (state.isBuffering) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center),
                color = Color.White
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
    content: @Composable (Modifier) -> Unit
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
fun PlayerTopBarCollapse(
    title: String,
    resizeMode: VideoResizeMode,
    onBack: () -> Unit,
    onPip: () -> Unit,
    onCycleResize: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(Color.Black.copy(0.7f), Color.Transparent))
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
        }
        Text(
            title,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCycleResize) {
            Icon(resizeMode.icon, contentDescription = resizeMode.label, tint = Color.White)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            IconButton(onClick = onPip) {
                Icon(Icons.Default.PictureInPicture, "PiP", tint = Color.White)
            }
        }
    }
}

@Composable
fun PlayerCollapseCenterControls(
    isPlaying: Boolean,
    showSkipPrevNext: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSkipPrevNext) {
            IconButton(onClick = onPrev) {
                Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        IconButton(onClick = onRewind) {
            Icon(Icons.Default.Replay10, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        IconButton(onClick = onPlayPause) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                null, tint = Color.White, modifier = Modifier.size(64.dp)
            )
        }
        IconButton(onClick = onForward) {
            Icon(Icons.Default.Forward10, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        if (showSkipPrevNext) {
            IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
    }
}

@Composable
fun PlayerCollapseBottomBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onOpenSources: () -> Unit,
    showSourcesButton: Boolean,
    modifier: Modifier = Modifier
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
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text(formatTime(durationMs), color = Color.White, fontSize = 12.sp)
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showSourcesButton) {
                TextButton(onClick = onOpenSources) {
                    Icon(Icons.Default.Tune, null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text("Источники", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun CollapseSourcesPanel(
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Color.Black.copy(alpha = 0.95f))
            .padding(vertical = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Источники",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, null, tint = Color.White)
            }
        }

        if (translations.isNotEmpty()) {
            PanelLabel("Озвучка")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(translations) { idx, name ->
                    PlayerChipCollapse(
                        text = name,
                        selected = idx == translationIndex,
                        onClick = { onSelectTranslation(idx) }
                    )
                }
            }
        }

        if (seasons.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel("Сезон")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(seasons) { idx, s ->
                    PlayerChipCollapse(
                        text = "Сезон ${s.number}",
                        selected = idx == seasonIndex,
                        onClick = { onSelectSeason(idx) }
                    )
                }
            }
        }

        if (episodes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel("Серия")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(episodes) { idx, epNum ->
                    PlayerChipCollapse(
                        text = epNum.toString(),
                        selected = idx == episodeIndex,
                        onClick = { onSelectEpisode(idx) }
                    )
                }
            }
        }

        if (subtitles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel("Субтитры")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    PlayerChipCollapse(
                        text = "Выкл",
                        selected = subtitleKey == null,
                        onClick = { onSelectSubtitle(null) }
                    )
                }
                itemsIndexed(subtitles) { _, name ->
                    val key = normalizeSubtitleName(name)
                    PlayerChipCollapse(
                        text = name,
                        selected = key == subtitleKey,
                        onClick = { onSelectSubtitle(key) }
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
fun PlayerChipCollapse(text: String, selected: Boolean, onClick: () -> Unit) {
    val brandColor = Color(0xFF009688)
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) brandColor else Color.White.copy(alpha = 0.15f),
        contentColor = Color.White,
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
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

@Composable
private fun BoxScope.ResizeModeBadge(mode: VideoResizeMode) {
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
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(mode.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(mode.label, color = Color.White, fontSize = 14.sp)
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//                                UTILS
// ═══════════════════════════════════════════════════════════════════════════════

fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s)
    else "%d:%02d".format(m, s)
}