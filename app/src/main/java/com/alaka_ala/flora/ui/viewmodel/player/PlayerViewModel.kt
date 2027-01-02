package com.alaka_ala.flora.ui.viewmodel.player

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.player.PlayerEngine
import com.alaka_ala.flora.domain.player.PlayerSession
import com.alaka_ala.flora.domain.player.PlayerSource
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.player.models.PlaybackRequest
import com.alaka_ala.flora.domain.player.models.PlayerSnapshot
import com.alaka_ala.flora.domain.player.util.normalizeSubtitleName
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.playback.PlaybackResume
import com.alaka_ala.flora.ui.common.player.model.PlayerPanel
import com.alaka_ala.flora.ui.common.player.model.PlayerSourceOption
import com.alaka_ala.flora.ui.common.player.model.PlayerUiState
import com.alaka_ala.flora.ui.common.player.model.SeasonInfo
import com.alaka_ala.flora.ui.common.player.model.TypeContent
import com.alaka_ala.flora.ui.common.player.model.VideoResizeMode
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Единая ViewModel плеера для телефона и ТВ.
 *
 * Активный источник можно сменить через [selectSource]. ExoPlayer при этом не
 * пересоздаётся: у [PlayerEngine] меняется только сетевая фабрика, поэтому
 * привязка PlayerView и текущее воспроизведение не теряются.
 */
class PlayerViewModel(
    context: Context,
    initialSourceId: PlayerSourceId,
    private val progressRepository: PlaybackProgressRepository,
) : ViewModel() {

    private val appContext = context.applicationContext

    private var source: PlayerSource = PlayerSourceRegistry.resolve(initialSourceId)
    private var session = PlayerSession(source.createDataProvider(appContext))
    private val engine = PlayerEngine(appContext, source.createUpstreamFactory(appContext))

    private var loadJob: Job? = null
    private var switchJob: Job? = null

    private val saveMutex = Mutex()
    private var lastSaveRequestAt = 0L
    private var hasPlayableContent = false
    private var playbackFinished = false
    private var posterUrl: String? = null
    private var launchTitle: String? = null

    val player: ExoPlayer get() = engine.player

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            sourceId = source.id.value,
            sources = PlayerSourceRegistry.all.map {
                PlayerSourceOption(
                    id = it.id.value,
                    title = it.title,
                    supportsManualVideoQuality = it.supportsManualVideoQuality,
                )
            },
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            var lastMediaId: String? = null
            var lastEnded = false
            var lastEngineError: String? = null
            engine.state.collect { eng ->
                val wasPlaying = _uiState.value.isPlaying
                _uiState.update {
                    it.copy(
                        isPlaying = eng.isPlaying,
                        isBuffering = eng.isBuffering,
                        positionMs = eng.positionMs,
                        durationMs = eng.durationMs,
                        videoQualities = eng.videoQualities,
                        selectedVideoQualityId = eng.selectedVideoQualityId,
                    )
                }
                if (eng.currentMediaId != lastMediaId) {
                    lastMediaId = eng.currentMediaId
                    eng.currentMediaId?.let { id ->
                        session.onMediaChanged(id)?.let { publish(it, replaceError = false) }
                        engine.selectSubtitle(_uiState.value.subtitleKey)
                    }
                }
                if (wasPlaying && !eng.isPlaying && !eng.ended) {
                    requestProgressSave(force = true)
                }
                if (eng.ended && !lastEnded) {
                    if (session.hasNext()) nextEpisode() else finishWatching()
                }
                lastEnded = eng.ended
                if (eng.error != lastEngineError) {
                    lastEngineError = eng.error
                    _uiState.update {
                        it.copy(
                            error = eng.error?.let {
                                appContext.getString(R.string.player_playback_error)
                            }
                        )
                    }
                }
                if (eng.isPlaying) requestProgressSave(force = false)
            }
        }
    }

    fun init(
        movieId: String,
        type: String,
        startTr: Int,
        startS: Int,
        startE: Int,
        resume: PlaybackResume? = null,
        restoreProgress: Boolean = true,
        title: String? = null,
        posterUrl: String? = null,
    ) {
        switchJob?.cancel()
        loadJob?.cancel()
        this.posterUrl = posterUrl?.takeIf(String::isNotBlank)
        this.launchTitle = title?.takeIf(String::isNotBlank)
        playbackFinished = false
        hasPlayableContent = false
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    movieId = movieId,
                    type = type,
                    isLoadingContent = true,
                    pendingSourceId = null,
                    sourceError = null,
                    error = null,
                )
            }
            try {
                // Точка из intent важнее базы: например, «Продолжить» на главной.
                // Если её нет, плеер сам находит последний снимок по id контента.
                val saved = if (resume == null && restoreProgress) {
                    progressRepository.get(movieId)
                } else {
                    null
                }
                val startPoint = resume ?: saved?.takeIf { !it.isFinished }?.toResume()

                if (saved != null) {
                    if (this@PlayerViewModel.posterUrl == null) {
                        this@PlayerViewModel.posterUrl = saved.posterUrl
                    }
                    if (launchTitle == null) launchTitle = saved.title
                    restoreStoredSource(saved)
                }

                var request = if (startPoint == null) {
                    session.load(movieId, startTr, startS, startE)
                } else {
                    session.load(movieId, 0, 0, 0)
                }
                if (startPoint != null) {
                    request = restoreResume(session, request, startPoint)
                    val restoredSubtitle = startPoint.subtitleKey?.takeIf { key ->
                        request.snapshot.subtitles.any { normalizeSubtitleName(it) == key }
                    }
                    _uiState.update { it.copy(subtitleKey = restoredSubtitle) }
                }

                apply(
                    request = request,
                    startPositionMs = startPoint?.positionMs ?: 0L,
                    playWhenReady = startPoint?.playWhenReady ?: true,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                engine.clearPlaylist()
                hasPlayableContent = false
                _uiState.update {
                    it.copy(
                        error = t.message?.takeIf(String::isNotBlank)
                            ?: appContext.getString(R.string.player_error_load)
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoadingContent = false) }
            }
        }
    }

    /** Возвращает поставщика, с которого пользователь смотрел в прошлый раз. */
    private fun restoreStoredSource(saved: PlaybackProgress) {
        val storedSource = PlayerSourceRegistry.find(PlayerSourceId(saved.sourceId)) ?: return
        if (storedSource.id == source.id) return

        session = PlayerSession(storedSource.createDataProvider(appContext))
        source = storedSource
        engine.setUpstreamFactory(storedSource.createUpstreamFactory(appContext))
        _uiState.update { it.copy(sourceId = storedSource.id.value) }
    }

    // ─── Смена поставщика контента ─────────────────────────────────────────

    /**
     * Пробует переключиться на другой источник.
     *
     * Новый источник сначала загружается в отдельную [PlayerSession] и не трогает
     * текущий поток. Если он не вернул ни одного воспроизводимого файла, плеер
     * продолжает работать с прежним источником, а ошибка показывается в панели.
     * После успешной загрузки сохраняются позиция, состояние play/pause, озвучка
     * (по названию), сезон и серия (по номерам), насколько они есть у нового источника.
     */
    fun selectSource(sourceId: String) {
        val state = _uiState.value
        if (state.isLoadingContent) return

        val target = PlayerSourceRegistry.find(PlayerSourceId(sourceId)) ?: run {
            _uiState.update {
                it.copy(sourceError = appContext.getString(R.string.player_source_unavailable))
            }
            return
        }

        if (target.id == source.id) {
            if (state.pendingSourceId == null) {
                _uiState.update { it.copy(sourceError = null) }
            }
            return
        }
        if (state.pendingSourceId != null) return

        _uiState.update { it.copy(pendingSourceId = target.id.value, sourceError = null) }
        switchJob = viewModelScope.launch {
            try {
                val candidate = PlayerSession(target.createDataProvider(appContext))
                var request = candidate.load(state.movieId, 0, 0, 0)

                val loadErrorRes = request.snapshot.errorRes
                if (loadErrorRes != null) {
                    failSourceSwitch(target, appContext.getString(loadErrorRes))
                    return@launch
                }

                // Пока шла загрузка, пользователь мог переключить озвучку или серию.
                // Поэтому сопоставление делаем по актуальному состоянию прямо перед заменой.
                request = restoreSelection(candidate, request, _uiState.value)
                val resumePositionMs = player.currentPosition.coerceAtLeast(0L)
                val playWhenReady = player.playWhenReady
                val upstreamFactory = target.createUpstreamFactory(appContext)
                coroutineContext.ensureActive()

                session = candidate
                source = target
                engine.setUpstreamFactory(upstreamFactory)
                _uiState.update {
                    it.copy(
                        sourceId = target.id.value,
                        pendingSourceId = null,
                        sourceError = null,
                    )
                }
                apply(
                    request = request,
                    startPositionMs = resumePositionMs,
                    playWhenReady = playWhenReady,
                    replacePlaylist = true,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                failSourceSwitch(
                    target,
                    t.message?.takeIf(String::isNotBlank)
                        ?: appContext.getString(R.string.player_unknown_error),
                )
            }
        }
    }

    private fun failSourceSwitch(target: PlayerSource, message: String) {
        _uiState.update {
            it.copy(
                pendingSourceId = null,
                sourceError = appContext.getString(
                    R.string.player_source_open_failed,
                    target.title,
                    message,
                ),
            )
        }
    }

    /**
     * Переносит выбор пользователя на каталог нового источника.
     * Точное совпадение важно только для озвучки: у разных CDN разные наборы.
     */
    private fun restoreSelection(
        candidate: PlayerSession,
        initial: PlaybackRequest,
        previous: PlayerUiState,
    ): PlaybackRequest {
        var request = initial

        val previousTranslation = previous.translations.getOrNull(previous.translationIndex)
        if (previousTranslation != null) {
            val key = normalizeLabel(previousTranslation)
            val translationIndex = request.snapshot.translations.indexOfFirst {
                normalizeLabel(it) == key
            }
            if (translationIndex >= 0) {
                request = candidate.selectTranslation(translationIndex)
            }
        }

        val seasons = request.snapshot.seasons
        if (seasons.isNotEmpty()) {
            val previousSeasonNumber = previous.seasons.getOrNull(previous.seasonIndex)?.number
            var seasonIndex = seasons.indexOfFirst { it.number == previousSeasonNumber }
            if (seasonIndex < 0) {
                seasonIndex = previous.seasonIndex.coerceIn(0, seasons.lastIndex)
            }
            if (seasonIndex != request.snapshot.seasonIndex) {
                request = candidate.selectSeason(seasonIndex)
            }
        }

        val episodes = request.snapshot.episodeNumbers
        if (episodes.isNotEmpty()) {
            val previousEpisodeNumber = previous.currentSeasonEpisodes.getOrNull(previous.episodeIndex)
            var episodeIndex = episodes.indexOf(previousEpisodeNumber)
            if (episodeIndex < 0) {
                episodeIndex = previous.episodeIndex.coerceIn(0, episodes.lastIndex)
            }
            if (episodeIndex != request.snapshot.episodeIndex) {
                request = candidate.selectEpisode(episodeIndex)
            }
        }

        return request
    }

    /**
     * Применяет сохранённую точку к только что загруженному каталогу.
     * Сначала ищем озвучку по названию, сезон и серию — по номерам; индексы
     * используем только как запасной вариант, если каталог успел измениться.
     */
    private fun restoreResume(
        candidate: PlayerSession,
        initial: PlaybackRequest,
        resume: PlaybackResume,
    ): PlaybackRequest {
        var request = initial

        val translations = request.snapshot.translations
        val translationByLabel = resume.translation?.let { label ->
            val key = normalizeLabel(label)
            translations.indexOfFirst { normalizeLabel(it) == key }
        }?.takeIf { it >= 0 }
        val translationIndex = translationByLabel
            ?: resume.translationIndex.takeIf { it in translations.indices }
        if (translationIndex != null &&
            translationIndex != request.snapshot.translationIndex
        ) {
            request = candidate.selectTranslation(translationIndex)
        }

        val seasons = request.snapshot.seasons
        if (seasons.isNotEmpty()) {
            val byNumber = resume.seasonNumber?.let { number ->
                seasons.indexOfFirst { it.number == number }
            }?.takeIf { it >= 0 }
            val seasonIndex = byNumber
                ?: resume.seasonIndex.takeIf { it in seasons.indices }
            if (seasonIndex != null && seasonIndex != request.snapshot.seasonIndex) {
                request = candidate.selectSeason(seasonIndex)
            }
        }

        val episodes = request.snapshot.episodeNumbers
        if (episodes.isNotEmpty()) {
            val byNumber = resume.episodeNumber?.let { number ->
                episodes.indexOf(number)
            }?.takeIf { it >= 0 }
            val episodeIndex = byNumber
                ?: resume.episodeIndex.takeIf { it in episodes.indices }
            if (episodeIndex != null && episodeIndex != request.snapshot.episodeIndex) {
                request = candidate.selectEpisode(episodeIndex)
            }
        }

        return request
    }

    private fun normalizeLabel(label: String): String =
        label.trim().lowercase(Locale.ROOT).replace(WHITESPACE, " ")

    // ─── Выбор озвучки / сезона / серии / субтитров ────────────────────────

    fun selectTranslation(trIdx: Int) {
        noteUserActivity()
        apply(session.selectTranslation(trIdx))
    }

    fun selectSeason(seasonIdx: Int) {
        noteUserActivity()
        apply(session.selectSeason(seasonIdx))
    }

    fun selectEpisode(episodeIdx: Int) {
        noteUserActivity()
        apply(session.selectEpisode(episodeIdx))
    }

    fun selectSubtitle(key: String?) {
        noteUserActivity()
        _uiState.update { it.copy(subtitleKey = key) }
        engine.selectSubtitle(key)
        requestProgressSave(force = true)
    }

    /** null возвращает автоматический выбор качества видео. */
    fun selectVideoQuality(id: String?) {
        noteUserActivity()
        engine.selectVideoQuality(id)
    }

    private fun publish(snap: PlayerSnapshot, replaceError: Boolean) {
        val key = _uiState.value.subtitleKey
        val stillThere = key != null && snap.subtitles.any { normalizeSubtitleName(it) == key }
        _uiState.update {
            it.copy(
                title = snap.title,
                type = if (snap.isSeries) TypeContent.SERIES.name else TypeContent.MOVIE.name,
                translations = snap.translations,
                translationIndex = snap.translationIndex,
                seasons = snap.seasons.mapIndexed { index, season ->
                    SeasonInfo(
                        originalSeasonIndex = index,
                        number = season.number,
                        episodeCount = season.episodeNumbers.size,
                    )
                },
                seasonIndex = snap.seasonIndex,
                episodeIndex = snap.episodeIndex,
                currentSeasonEpisodes = snap.episodeNumbers,
                subtitles = snap.subtitles,
                subtitleKey = if (stillThere) key else null,
                error = if (replaceError) {
                    snap.errorRes?.let { appContext.getString(it) }
                } else {
                    it.error
                },
            )
        }
    }

    private fun apply(
        request: PlaybackRequest,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean = true,
        replacePlaylist: Boolean = false,
    ) {
        publish(request.snapshot, replaceError = true)
        playbackFinished = false
        if (request.items.isEmpty()) {
            hasPlayableContent = false
            engine.clearPlaylist()
            return
        }

        if (replacePlaylist || request.playlistChanged) {
            _uiState.update { it.copy(positionMs = startPositionMs, durationMs = 0L) }
            engine.setPlaylist(
                items = request.items,
                startIndex = request.startIndex,
                startPositionMs = startPositionMs,
                playWhenReady = playWhenReady,
            )
        } else if (player.currentMediaItemIndex != request.startIndex) {
            player.seekTo(request.startIndex, startPositionMs)
            player.playWhenReady = playWhenReady
        }
        hasPlayableContent = true
        request.snapshot.audioTrackIndex?.let { engine.selectAudio(it) }
        engine.selectSubtitle(_uiState.value.subtitleKey)
        requestProgressSave(force = true)
    }

    // ─── Управление воспроизведением ───────────────────────────────────────

    fun togglePlayPause() {
        noteUserActivity()
        playbackFinished = false
        engine.togglePlayPause()
    }

    fun seekTo(ms: Long) {
        noteUserActivity()
        playbackFinished = false
        engine.seekTo(ms)
        _uiState.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
        requestProgressSave(force = true)
    }

    fun seekBy(deltaMs: Long) {
        noteUserActivity()
        playbackFinished = false
        engine.seekBy(deltaMs)
        val position = (_uiState.value.positionMs + deltaMs)
            .coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = position) }
        requestProgressSave(force = true)
    }

    fun nextEpisode() {
        noteUserActivity()
        session.next()?.let { apply(it) }
    }

    fun prevEpisode() {
        noteUserActivity()
        session.previous()?.let { apply(it) }
    }

    // ─── Состояние экрана ──────────────────────────────────────────────────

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

    /** Любое действие пользователя сбрасывает таймер автоскрытия интерфейса. */
    fun noteUserActivity() {
        _uiState.update { it.copy(userActivityVersion = it.userActivityVersion + 1L) }
    }

    fun toggleControls() {
        _uiState.update { it.copy(isControlsVisible = !it.isControlsVisible) }
    }

    fun setGestureHint(hint: String?) {
        _uiState.update { it.copy(gestureHint = hint) }
    }

    fun cycleResizeMode() {
        noteUserActivity()
        _uiState.update {
            val all = VideoResizeMode.entries
            val next = all[(it.resizeMode.ordinal + 1) % all.size]
            it.copy(resizeMode = next)
        }
    }

    /**
     * Сохраняет текущую точку немедленно. Вызывается из Activity при уходе в фон
     * и при закрытии плеера, чтобы не потерять последние секунды просмотра.
     */
    fun saveProgress() {
        requestProgressSave(force = true)
    }

    private fun finishWatching() {
        playbackFinished = true
        requestProgressSave(force = true)
    }

    /** Частота периодических снимков во время воспроизведения. */
    private fun requestProgressSave(force: Boolean) {
        if (!hasPlayableContent || _uiState.value.isLoadingContent) return

        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastSaveRequestAt < SAVE_INTERVAL_MS) return
        lastSaveRequestAt = now
        val progress = buildProgressSnapshot() ?: return

        // Запись сериализуем: при быстром переключении серий старый снимок
        // не должен прийти в базу после нового.
        viewModelScope.launch {
            withContext(NonCancellable) {
                saveMutex.withLock {
                    progressRepository.save(progress)
                }
            }
        }
    }

    private fun buildProgressSnapshot(): PlaybackProgress? {
        val state = _uiState.value
        if (state.movieId.isBlank() || state.movieId == "-1") return null

        val season = state.seasons.getOrNull(state.seasonIndex)
        return PlaybackProgress(
            movieId = state.movieId,
            title = state.title.ifBlank { launchTitle.orEmpty() },
            type = state.type,
            posterUrl = posterUrl,
            sourceId = state.sourceId,
            sourceTitle = state.sources.firstOrNull { it.id == state.sourceId }?.title
                ?: source.title,
            translation = state.translations.getOrNull(state.translationIndex),
            translationIndex = state.translationIndex,
            seasonNumber = season?.number,
            episodeNumber = state.currentSeasonEpisodes.getOrNull(state.episodeIndex),
            seasonIndex = state.seasonIndex,
            episodeIndex = state.episodeIndex,
            positionMs = state.positionMs.coerceAtLeast(0L),
            durationMs = state.durationMs.coerceAtLeast(0L),
            subtitleKey = state.subtitleKey,
            wasPlaying = player.playWhenReady,
            isFinished = playbackFinished,
        )
    }

    override fun onCleared() {
        engine.release()
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 5_000L
        val WHITESPACE = Regex("\\s+")
    }
}
