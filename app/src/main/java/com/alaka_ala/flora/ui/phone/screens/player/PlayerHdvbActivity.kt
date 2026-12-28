package com.alaka_ala.flora.ui.phone.screens.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.alaka_ala.flora.data.network.cdn.hdvb.RetrofitClientHdvb
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.HdvbResult
import com.alaka_ala.flora.ui.phone.screens.player.models.PlayerUiState
import com.alaka_ala.flora.ui.phone.screens.player.models.SeasonInfo
import com.alaka_ala.flora.ui.phone.screens.player.models.TypeContent
import com.alaka_ala.flora.ui.phone.screens.player.strategy.hdvb.HdvbResolvingDataSource
import com.alaka_ala.flora.ui.theme.FloraTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

// ═══════════════════════════════════════════════════════════════════════════════
//                              STATE / VIEWMODEL
// ═══════════════════════════════════════════════════════════════════════════════

enum class PlayerPanel { None, Sources }

/** Режимы отображения видео. */
enum class VideoResizeMode(
    val label: String,
    val icon: ImageVector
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

class PlayerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var serialResult: HdvbResult.Serial? = null

    var exoPlayer: ExoPlayer? = null
        set(value) {
            field?.removeListener(playbackListener)
            field = value
            value?.addListener(playbackListener)
        }

    private val playbackListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(state: Int) {
            val p = exoPlayer ?: return
            _uiState.update {
                it.copy(
                    isBuffering = state == Player.STATE_BUFFERING,
                    durationMs = p.duration.coerceAtLeast(0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            parseMediaId(id)?.let { (origSeasonIdx, origEpIdx) ->
                val st = _uiState.value
                val seasonPos = st.seasons.indexOfFirst { it.originalSeasonIndex == origSeasonIdx }
                if (seasonPos >= 0) {
                    _uiState.update {
                        it.copy(seasonIndex = seasonPos, episodeIndex = origEpIdx)
                    }
                    refreshEpisodesForCurrentSeason()
                    // markWatched(origSeasonIdx, origEpIdx)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update { it.copy(error = error.message) }
        }
    }

    fun init(movieId: String, type: String, startTr: Int, startS: Int, startE: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(movieId = movieId, type = type) }

            when (val res = RetrofitClientHdvb.parser.fetch(movieId)) {
                is HdvbResult.Film -> {
                    _uiState.update {
                        it.copy(title = res.info.titleRu ?: "", translations = listOf(res.info.translator?: "Unknown"))
                    }
                    val player = exoPlayer ?: return@launch
                    player.setMediaItem(MediaItem.fromUri(res.url))
                    player.prepare()
                    player.playWhenReady = true
                }

                is HdvbResult.Serial -> {
                    serialResult = res
                    val translations = extractTranslationNames(res)
                    val trIdx = startTr.coerceIn(0, (translations.size - 1).coerceAtLeast(0))

                    _uiState.update {
                        it.copy(
                            title = res.info.titleRu ?: "",
                            translations = translations,
                            translationIndex = trIdx
                        )
                    }

                    val seasons = buildSeasonsForTranslation(res, trIdx)
                    val seasonIdx = startS.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
                    val episodes = buildEpisodesForCurrentSeason(res, seasons, seasonIdx)
                    val episodeIdx = startE.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))

                    _uiState.update {
                        it.copy(
                            seasons = seasons,
                            seasonIndex = seasonIdx,
                            episodeIndex = episodeIdx,
                            currentSeasonEpisodes = episodes
                        )
                    }

                    rebuildPlaylistAndSeekToCurrent()
                }

                is HdvbResult.Error -> _uiState.update { it.copy(error = res.message) }
            }
        }
    }

    private fun extractTranslationNames(serial: HdvbResult.Serial): List<String> {
        val ep = serial.seasons.asSequence()
            .flatMap { it.episodes.orEmpty().asSequence() }
            .firstOrNull { !it.translations.isNullOrEmpty() }
            ?: serial.seasons.firstOrNull()?.episodes?.firstOrNull()
            ?: return emptyList()

        return ep.translations.orEmpty().mapIndexed { i, t ->
            t.title ?: "Озвучка ${i + 1}"
        }
    }

    private fun buildSeasonsForTranslation(
        serial: HdvbResult.Serial,
        translationIndex: Int
    ): List<SeasonInfo> {
        val result = mutableListOf<SeasonInfo>()
        serial.seasons.forEachIndexed { origIdx, season ->
            val validEpisodes = season.episodes.orEmpty().count { ep ->
                ep.translations?.getOrNull(translationIndex)?.fileToken != null
            }
            if (validEpisodes > 0) {
                result += SeasonInfo(
                    originalSeasonIndex = origIdx,
                    number = origIdx + 1,
                    episodeCount = validEpisodes
                )
            }
        }
        return result
    }

    private fun buildEpisodesForCurrentSeason(
        serial: HdvbResult.Serial,
        seasons: List<SeasonInfo>,
        seasonIndex: Int
    ): List<Int> {
        val season = seasons.getOrNull(seasonIndex) ?: return emptyList()
        val origSeason = serial.seasons.getOrNull(season.originalSeasonIndex) ?: return emptyList()
        val trIdx = _uiState.value.translationIndex

        val validEpNums = origSeason.episodes.orEmpty()
            .mapIndexedNotNull { epIdx, ep ->
                if (ep.translations?.getOrNull(trIdx)?.fileToken != null) epIdx + 1 else null
            }

        return if (validEpNums.isNotEmpty()) validEpNums
        else (1..(origSeason.episodes?.size ?: 0)).toList()
    }

    private fun refreshEpisodesForCurrentSeason() {
        val serial = serialResult ?: return
        val st = _uiState.value
        val episodes = buildEpisodesForCurrentSeason(serial, st.seasons, st.seasonIndex)
        _uiState.update { it.copy(currentSeasonEpisodes = episodes) }
    }

    fun selectTranslation(trIdx: Int) {
        val serial = serialResult ?: return
        val st = _uiState.value
        if (trIdx == st.translationIndex) return
        // Если озвучка одна — пересобирать нечего
        if (st.translations.size <= 1) return

        val newSeasons = buildSeasonsForTranslation(serial, trIdx)
        val newSeasonIdx = st.seasonIndex.coerceIn(0, (newSeasons.size - 1).coerceAtLeast(0))
        val newEpisodes = buildEpisodesForCurrentSeason(serial, newSeasons, newSeasonIdx)
        val newEpIdx = st.episodeIndex.coerceIn(0, (newEpisodes.size - 1).coerceAtLeast(0))

        _uiState.update {
            it.copy(
                translationIndex = trIdx,
                seasons = newSeasons,
                seasonIndex = newSeasonIdx,
                episodeIndex = newEpIdx,
                currentSeasonEpisodes = newEpisodes
            )
        }

        rebuildPlaylistAndSeekToCurrent()
    }

    fun selectSeason(seasonIdx: Int) {
        val serial = serialResult ?: return
        val st = _uiState.value
        if (seasonIdx == st.seasonIndex) return

        val episodes = buildEpisodesForCurrentSeason(serial, st.seasons, seasonIdx)

        _uiState.update {
            it.copy(
                seasonIndex = seasonIdx,
                episodeIndex = 0,
                currentSeasonEpisodes = episodes
            )
        }
        rebuildPlaylistAndSeekToCurrent()
    }

    fun selectEpisode(episodeIdx: Int) {
        val st = _uiState.value
        if (episodeIdx == st.episodeIndex) return
        _uiState.update { it.copy(episodeIndex = episodeIdx) }
        rebuildPlaylistAndSeekToCurrent()
    }

    private fun rebuildPlaylistAndSeekToCurrent() {
        val player = exoPlayer ?: return
        val serial = serialResult ?: return
        val st = _uiState.value

        val items = buildMediaItems(serial, st.translationIndex)
        if (items.isEmpty()) {
            _uiState.update { it.copy(error = "Серии не найдены") }
            return
        }

        player.setMediaItems(items)
        player.prepare()

        val origSeasonIdx = st.seasons.getOrNull(st.seasonIndex)?.originalSeasonIndex ?: 0
        val targetOrigEpIdx = st.currentSeasonEpisodes.getOrNull(st.episodeIndex)?.minus(1)
            ?: st.episodeIndex

        val targetId = "s${origSeasonIdx}_e${targetOrigEpIdx}"
        val idx = items.indexOfFirst { it.mediaId == targetId }.coerceAtLeast(0)
        player.seekTo(idx, 0L)
        player.playWhenReady = true
    }

    @OptIn(UnstableApi::class)
    private fun buildMediaItems(
        serial: HdvbResult.Serial,
        translationIndex: Int
    ): List<MediaItem> = buildList {
        serial.seasons.forEachIndexed { sIdx, season ->
            season.episodes?.forEachIndexed { eIdx, ep ->
                val tr = ep.translations?.getOrNull(translationIndex) ?: return@forEachIndexed
                val token = tr.fileToken ?: return@forEachIndexed
                add(
                    MediaItem.Builder()
                        .setUri(HdvbResolvingDataSource.TOKEN_SCHEME + token)
                        .setMediaId("s${sIdx}_e${eIdx}")
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build()
                )
            }
        }
    }

    private fun parseMediaId(id: String): Pair<Int, Int>? {
        val parts = id.removePrefix("s").split("_e")
        if (parts.size != 2) return null
        return parts[0].toIntOrNull()?.let { s -> parts[1].toIntOrNull()?.let { e -> s to e } }
    }

    // ─── Управление ────────────────────────────────────────────────────────
    fun togglePlayPause() { exoPlayer?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun seekTo(ms: Long) { exoPlayer?.seekTo(ms.coerceAtLeast(0L)) }
    fun seekBy(deltaMs: Long) {
        exoPlayer?.let { p ->
            val newPos = (p.currentPosition + deltaMs).coerceIn(0L, p.duration.coerceAtLeast(0L))
            p.seekTo(newPos)
        }
    }

    fun nextEpisode() {
        val st = _uiState.value
        if (st.episodeIndex + 1 < st.currentSeasonEpisodes.size) {
            selectEpisode(st.episodeIndex + 1)
        } else if (st.seasonIndex + 1 < st.seasons.size) {
            selectSeason(st.seasonIndex + 1)
        }
    }

    fun prevEpisode() {
        val st = _uiState.value
        if (st.episodeIndex > 0) selectEpisode(st.episodeIndex - 1)
        else if (st.seasonIndex > 0) selectSeason(st.seasonIndex - 1)
    }

    fun setPanel(panel: PlayerPanel) {
        _uiState.update {
            it.copy(openPanel = if (it.openPanel == panel) PlayerPanel.None else panel)
        }
    }

    fun closePanel() {
        _uiState.update { it.copy(openPanel = PlayerPanel.None) }
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.update { it.copy(isControlsVisible = visible) }
    }

    fun toggleControls() {
        _uiState.update { it.copy(isControlsVisible = !it.isControlsVisible) }
    }

    fun setGestureHint(hint: String?) {
        _uiState.update { it.copy(gestureHint = hint) }
    }

    fun cycleResizeMode() {
        _uiState.update {
            val all = VideoResizeMode.entries
            val next = all[(it.resizeMode.ordinal + 1) % all.size]
            it.copy(resizeMode = next)
        }
    }

    init {
        viewModelScope.launch {
            while (true) {
                exoPlayer?.let { p ->
                    _uiState.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0L),
                            durationMs = p.duration.coerceAtLeast(0L)
                        )
                    }
                }
                delay(500)
            }
        }
    }

    /*private fun markWatched(origSeasonIdx: Int, origEpisodeIdx: Int) {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val origSeasonNum = st.seasons
                .firstOrNull { it.originalSeasonIndex == origSeasonIdx }?.number
                ?: (origSeasonIdx + 1)
            val epNum = origEpisodeIdx + 1
            AppDatabase.getInstance().viewEpisodeDao().putEpisodeFromHistory(
                ViewEpisodeItem(
                    movieId = st.movieId,
                    name = st.title.ifBlank { "Эпизод $epNum" },
                    season = origSeasonNum,
                    episode = epNum,
                    date = System.currentTimeMillis(),
                    isViewed = true,
                    episodeId = (st.movieId.toInt() * 100_000L + origSeasonNum * 1_000L + epNum).toInt(),
                    playerPosition = 0L
                )
            )
        }
    }*/
}

// ═══════════════════════════════════════════════════════════════════════════════
//                                  ACTIVITY
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(UnstableApi::class)
class PlayerHDVBActivity : ComponentActivity() {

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

        // Не даём экрану тухнуть
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)


        val movieId = intent.getStringExtra("movieId")
        val type = intent.getStringExtra("type") ?: TypeContent.MOVIE.name
        val startTr = intent.getIntExtra("startTranslation", 0)
        val startS = intent.getIntExtra("startSeason", 0)
        val startE = intent.getIntExtra("startEpisode", 0)

        setContent {
            FloraTheme {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    PlayerRoot(
                        activity = this,
                        movieId = movieId?: "-1",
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
    private fun PlayerRoot(
        activity: ComponentActivity,
        movieId: String, type: String,
        startTr: Int, startS: Int, startE: Int,
        vm: PlayerViewModel = viewModel()
    ) {
        val context = LocalContext.current
        val state by vm.uiState.collectAsStateWithLifecycle()

        val player = remember {
            val http = DefaultHttpDataSource.Factory()
                .setUserAgent(
                    "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .setAllowCrossProtocolRedirects(true)
            val upstream = DefaultDataSource.Factory(context, http)
            val resolving = HdvbResolvingDataSource.factory(
                upstream, RetrofitClientHdvb.parser, ConcurrentHashMap()
            )
            ExoPlayer.Builder(context, DefaultMediaSourceFactory(resolving)).build().also {
                exoPlayer = it
            }
        }

        LaunchedEffect(player) { vm.exoPlayer = player }

        LaunchedEffect(movieId) {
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

        PlayerContent(
            state = state,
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
fun PlayerContent(
    state: PlayerUiState,
    exoPlayer: ExoPlayer,
    vm: PlayerViewModel,
    activity: ComponentActivity,
    onPlayerViewReady: (PlayerView) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current

    // Автоскрытие
    LaunchedEffect(state.isControlsVisible, state.isPlaying, state.openPanel) {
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

    // Стартовая яркость для инициализации на случай, если сразу начнётся драг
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
                            initialVolume = audioManager.getStreamVolume(
                                AudioManager.STREAM_MUSIC
                            )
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
                                .toInt()
                                .coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                newVolume,
                                0
                            )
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

        // 3) Бейдж текущего режима масштаба
        ResizeModeBadge(state.resizeMode)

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
                    modifier = Modifier.align(Alignment.Center)
                )

                PlayerBottomBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = vm::seekTo,
                    onOpenSources = { vm.setPanel(PlayerPanel.Sources) },
                    // Показываем кнопку всегда, когда есть хоть одна озвучка
                    showSourcesButton = state.translations.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                )
            }
        }

        // 5) Панель «Озвучка/Сезоны/Серии» с анимацией
        PanelHost(
            visible = state.openPanel == PlayerPanel.Sources,
            onDismiss = { vm.closePanel() }
        ) { panelModifier ->
            SourcesPanel(
                translations = state.translations,
                translationIndex = state.translationIndex,
                seasons = state.seasons,
                seasonIndex = state.seasonIndex,
                episodes = state.currentSeasonEpisodes,
                episodeIndex = state.episodeIndex,
                onSelectTranslation = vm::selectTranslation,
                onSelectSeason = vm::selectSeason,
                onSelectEpisode = {
                    vm.selectEpisode(it)
                    vm.closePanel()
                },
                onDismiss = { vm.closePanel() },
                modifier = panelModifier
                    .align(Alignment.BottomCenter)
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
//                            PANEL HOST (анимация)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Хост для выезжающих снизу панелей.
 * Оборачивает контент в затемнение + slide-in/out снизу + fade.
 * Тап по затемнению — закрывает панель.
 */
@Composable
private fun PanelHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    // Затемнение фона — часть анимации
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

    // Сама панель — выезжает снизу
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
            // content получает Modifier, к которому можно добавить .align(...)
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

        // Кнопка циклического переключения размера видео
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
fun PlayerCenterControls(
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
fun PlayerBottomBar(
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
            // Кнопка источников показывается всегда, если есть хоть одна озвучка
            if (showSourcesButton) {
                TextButton(onClick = onOpenSources) {
                    Icon(Icons.Default.Tune, null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text("Озвучка", color = Color.White)
                }
            }
        }
    }
}

/**
 * Единая панель: озвучки + сезоны + серии.
 * Строка «Озвучка» показывается ВСЕГДА, если есть хотя бы одна озвучка
 * (даже если она одна — просто один чип, никаких проблем).
 * Сезоны/серии показываются, если они есть (т.е. это сериал).
 */
@Composable
fun SourcesPanel(
    translations: List<String>,
    translationIndex: Int,
    seasons: List<SeasonInfo>,
    seasonIndex: Int,
    episodes: List<Int>,
    episodeIndex: Int,
    onSelectTranslation: (Int) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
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
        // Заголовок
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

        // ─── Строка 1: озвучки — ВСЕГДА (если есть хотя бы одна) ──────────
        if (translations.isNotEmpty()) {
            PanelLabel("Озвучка")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(translations) { idx, name ->
                    PlayerChip(
                        text = name,
                        selected = idx == translationIndex,
                        onClick = { onSelectTranslation(idx) }
                    )
                }
            }
        }

        // ─── Строка 2: сезоны ─────────────────────────────────────────────
        if (seasons.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel("Сезон")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(seasons) { idx, s ->
                    PlayerChip(
                        text = "Сезон ${s.number}",
                        selected = idx == seasonIndex,
                        onClick = { onSelectSeason(idx) }
                    )
                }
            }
        }

        // ─── Строка 3: серии ──────────────────────────────────────────────
        if (episodes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PanelLabel("Серия")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(episodes) { idx, epNum ->
                    PlayerChip(
                        text = epNum.toString(),
                        selected = idx == episodeIndex,
                        onClick = { onSelectEpisode(idx) }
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
fun PlayerChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val brandColor = Color(0xFF009688)
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) brandColor else Color.White.copy(alpha = 0.15f),
        contentColor = if (selected) Color.White else Color.White,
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
private fun HdvbChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFF4CAF50) else Color.White.copy(alpha = 0.12f),
        contentColor = if (selected) Color(0xFF4CAF50) else Color.White,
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


// ─── Бейдж режима масштабирования ───────────────────────────────────────────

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

