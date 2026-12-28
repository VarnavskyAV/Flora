package com.alaka_ala.flora.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.alaka_ala.flora.domain.player.PlayerEngineFactory
import com.alaka_ala.flora.domain.player.PlayerSession
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSources
import com.alaka_ala.flora.domain.player.models.PlaybackRequest
import com.alaka_ala.flora.domain.player.models.PlayerSnapshot
import com.alaka_ala.flora.domain.player.util.normalizeSubtitleName
import com.alaka_ala.flora.ui.player.model.PlayerPanel
import com.alaka_ala.flora.ui.player.model.PlayerUiState
import com.alaka_ala.flora.ui.player.model.SeasonInfo
import com.alaka_ala.flora.ui.player.model.TypeContent
import com.alaka_ala.flora.ui.player.model.VideoResizeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Единая ViewModel плеера для телефона и ТВ.
 * Источник контента выбирается [sourceId]; каталог ведёт [PlayerSession],
 * воспроизведение и дорожки — [com.alaka_ala.flora.domain.player.PlayerEngine].
 */
class PlayerViewModel(
    context: Context,
    val sourceId: PlayerSourceId,
) : ViewModel() {

    private val session = PlayerSession(PlayerSources.create(sourceId))
    private val engine = PlayerEngineFactory.create(context.applicationContext, sourceId)

    val player: ExoPlayer get() = engine.player

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            var lastMediaId: String? = null
            var lastEnded = false
            var lastEngineError: String? = null
            engine.state.collect { eng ->
                _uiState.update {
                    it.copy(
                        isPlaying = eng.isPlaying,
                        isBuffering = eng.isBuffering,
                        positionMs = eng.positionMs,
                        durationMs = eng.durationMs,
                    )
                }
                if (eng.currentMediaId != lastMediaId) {
                    lastMediaId = eng.currentMediaId
                    eng.currentMediaId?.let { id ->
                        session.onMediaChanged(id)?.let { publish(it, replaceError = false) }
                        engine.selectSubtitle(_uiState.value.subtitleKey)
                    }
                }
                if (eng.ended && !lastEnded) nextEpisode()
                lastEnded = eng.ended
                if (eng.error != null && eng.error != lastEngineError) {
                    lastEngineError = eng.error
                    _uiState.update { it.copy(error = eng.error) }
                }
            }
        }
    }

    fun init(movieId: String, type: String, startTr: Int, startS: Int, startE: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(movieId = movieId, type = type) }
            apply(session.load(movieId, startTr, startS, startE))
        }
    }

    // ─── Выбор озвучки / сезона / серии / субтитров ────────────────────────

    fun selectTranslation(trIdx: Int) = apply(session.selectTranslation(trIdx))

    fun selectSeason(seasonIdx: Int) = apply(session.selectSeason(seasonIdx))

    fun selectEpisode(episodeIdx: Int) = apply(session.selectEpisode(episodeIdx))

    fun selectSubtitle(key: String?) {
        _uiState.update { it.copy(subtitleKey = key) }
        engine.selectSubtitle(key)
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
                error = if (replaceError) snap.error else it.error,
            )
        }
    }

    private fun apply(request: PlaybackRequest) {
        publish(request.snapshot, replaceError = true)
        if (request.items.isNotEmpty()) {
            if (request.playlistChanged) {
                engine.setPlaylist(request.items, request.startIndex)
            } else if (player.currentMediaItemIndex != request.startIndex) {
                player.seekTo(request.startIndex, 0L)
                player.playWhenReady = true
            }
        }
        request.snapshot.audioTrackIndex?.let { engine.selectAudio(it) }
        engine.selectSubtitle(_uiState.value.subtitleKey)
    }

    // ─── Управление воспроизведением ───────────────────────────────────────

    fun togglePlayPause() = engine.togglePlayPause()

    fun seekTo(ms: Long) = engine.seekTo(ms)

    fun seekBy(deltaMs: Long) = engine.seekBy(deltaMs)

    fun nextEpisode() { session.next()?.let { apply(it) } }

    fun prevEpisode() { session.previous()?.let { apply(it) } }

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

    override fun onCleared() {
        engine.release()
    }
}
