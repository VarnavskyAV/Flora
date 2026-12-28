package com.alaka_ala.flora.ui.phone.screens.player.strategy.collapse

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.alaka_ala.flora.common.normalizeSubtitleName
import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseResultParsingHtml
import com.alaka_ala.flora.data.network.cdn.collapse.models.EpisodeObjectItem
import com.alaka_ala.flora.data.network.cdn.collapse.models.SeasonObjectItem
import com.alaka_ala.flora.data.network.cdn.collapse.models.SubtitleObjectItem
import com.alaka_ala.flora.ui.phone.screens.player.PlayerPanel
import com.alaka_ala.flora.ui.phone.screens.player.VideoResizeMode
import com.alaka_ala.flora.ui.phone.screens.player.models.PlayerUiState
import com.alaka_ala.flora.ui.phone.screens.player.models.SeasonInfo
import com.alaka_ala.flora.ui.phone.screens.player.models.TypeContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CollapseTracks"

data class CollapseExtraState(
    val audioOrders: List<Int> = emptyList(),
    val subtitleKey: String? = null,
    val currentEpisodeSubtitles: List<String> = emptyList()
)

class PlayerCollapseViewModel : ViewModel() {

    private val repo = CollapseRepository()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _extra = MutableStateFlow(CollapseExtraState())
    val extra: StateFlow<CollapseExtraState> = _extra.asStateFlow()

    private var result: CollapseResultParsingHtml? = null
    private var sortedSeasons: List<SeasonObjectItem> = emptyList()
    private var currentEpisode: EpisodeObjectItem? = null

    var exoPlayer: ExoPlayer? = null
        set(value) {
            Log.w(TAG, "exoPlayer setter: old=${field != null}, new=${value != null}")
            field?.removeListener(playbackListener)
            field?.removeListener(trackListener)
            field = value
            value?.addListener(playbackListener)
            value?.addListener(trackListener)
            Log.w(TAG, "exoPlayer setter: listeners added (attached=${value != null})")
        }

    // ─── Состояние воспроизведения ─────────────────────────────────────────
    private val playbackListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Log.w(TAG, "onIsPlayingChanged: $isPlaying")
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(state: Int) {
            val name = when (state) {
                Player.STATE_IDLE -> "IDLE"
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "READY"
                Player.STATE_ENDED -> "ENDED"
                else -> "UNKNOWN($state)"
            }
            Log.w(TAG, "onPlaybackStateChanged: $name")
            val p = exoPlayer ?: return
            _uiState.update {
                it.copy(
                    isBuffering = state == Player.STATE_BUFFERING,
                    durationMs = p.duration.coerceAtLeast(0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            Log.w(TAG, "onMediaItemTransition: id=${mediaItem?.mediaId} reason=$reason")
            val id = mediaItem?.mediaId ?: return
            val parsed = parseMediaId(id) ?: return
            val (seasonNum, episodeNum) = parsed

            val st = _uiState.value
            val seasonPos = st.seasons.indexOfFirst { it.number == seasonNum }
            if (seasonPos < 0) return

            val episodes = buildEpisodesForSeason(sortedSeasons.getOrNull(seasonPos))
            val epPos = episodes.indexOf(episodeNum).coerceAtLeast(0)

            _uiState.update {
                it.copy(
                    seasonIndex = seasonPos,
                    episodeIndex = epPos,
                    currentSeasonEpisodes = episodes
                )
            }
            updateCurrentEpisodeAndSubtitles(seasonPos, epPos)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "onPlayerError: ${error.message}", error)
            var c: Throwable? = error.cause
            var depth = 0
            while (c != null && depth < 10) {
                Log.e(TAG, "  cause[$depth]: ${c.javaClass.simpleName}: ${c.message}")
                c = c.cause
                depth++
            }
            _uiState.update { it.copy(error = error.message) }
        }
    }

    // ─── Дорожки ───────────────────────────────────────────────────────────
    private var pendingAudioIndex: Int? = null
    private var pendingSubtitleKey: String? = null
    private var pendingDisableSubtitles: Boolean = false

    private val trackListener = object : Player.Listener {
        @OptIn(UnstableApi::class)
        override fun onTracksChanged(tracks: Tracks) {
            Log.w(TAG, "onTracksChanged CALLED, groups=${tracks.groups.size}")

            tracks.groups.forEachIndexed { idx, g ->
                val typeStr = when (g.type) {
                    C.TRACK_TYPE_VIDEO -> "VIDEO"
                    C.TRACK_TYPE_AUDIO -> "AUDIO"
                    C.TRACK_TYPE_TEXT -> "TEXT"
                    C.TRACK_TYPE_METADATA -> "META"
                    else -> "OTHER(${g.type})"
                }
                Log.w(TAG, "  group[$idx] type=$typeStr id=${g.mediaTrackGroup.id} length=${g.mediaTrackGroup.length}")
                for (i in 0 until g.mediaTrackGroup.length) {
                    val f = g.mediaTrackGroup.getFormat(i)
                    Log.w(
                        TAG,
                        "    track[$i] id=${f.id} label=${f.label} lang=${f.language} mime=${f.sampleMimeType} selected=${g.isTrackSelected(i)}"
                    )
                }
            }

            val player = exoPlayer ?: run {
                Log.w(TAG, "onTracksChanged: exoPlayer is NULL, skip apply")
                return
            }

            // 1) Аудио — по индексу среди ВСЕХ аудио-групп (для HLS каждая #EXT-X-MEDIA = отдельная Tracks.Group)
            pendingAudioIndex?.let { targetIndex ->
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                Log.w(TAG, "onTracksChanged: pendingAudio=$targetIndex, audioGroups=${audioGroups.size}")
                if (targetIndex in audioGroups.indices) {
                    val group = audioGroups[targetIndex]
                    val format = group.mediaTrackGroup.getFormat(0)
                    Log.w(
                        TAG,
                        "onTracksChanged: применяю audio[$targetIndex] id=${group.mediaTrackGroup.id} label=${format.label} lang=${format.language}"
                    )
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                        .build()
                } else {
                    Log.w(
                        TAG,
                        "onTracksChanged: audio[$targetIndex] вне диапазона (audioGroups=${audioGroups.size})"
                    )
                }
                pendingAudioIndex = null
            }

            // 2) Субтитры
            val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            when {
                pendingDisableSubtitles -> {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    Log.w(TAG, "subtitles disabled")
                    pendingDisableSubtitles = false
                }
                pendingSubtitleKey != null -> {
                    val key = pendingSubtitleKey!!
                    val match = textGroups.firstOrNull { group ->
                        (0 until group.mediaTrackGroup.length).any { i ->
                            normalizeSubtitleName(
                                group.mediaTrackGroup.getFormat(i).label ?: ""
                            ) == key
                        }
                    }
                    if (match != null) {
                        val trackIndex = (0 until match.mediaTrackGroup.length).firstOrNull { i ->
                            normalizeSubtitleName(
                                match.mediaTrackGroup.getFormat(i).label ?: ""
                            ) == key
                        } ?: 0
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(match.mediaTrackGroup, trackIndex))
                            .build()
                        Log.w(TAG, "subtitle override key='$key' -> group.id=${match.mediaTrackGroup.id}, track=$trackIndex")
                    } else {
                        Log.w(TAG, "subtitle key='$key' NOT FOUND in ${textGroups.size} text groups")
                    }
                    pendingSubtitleKey = null
                }
            }
        }
    }

    // ─── Инициализация ─────────────────────────────────────────────────────
    fun init(movieId: String, type: String, startTr: Int, startS: Int, startE: Int) {
        viewModelScope.launch {
            Log.w(TAG, "init: movieId=$movieId, type=$type, startTr=$startTr, startS=$startS, startE=$startE, exoPlayer=${exoPlayer != null}")
            _uiState.update { it.copy(movieId = movieId, type = type) }

            try {
                val res = withContext(Dispatchers.IO) {
                    repo.getDataSource(movieId)
                }
                result = res
                Log.w(TAG, "init: seasons=${res.seasons?.size}")
                Log.w(TAG, "init: hls=${res.hls?.take(120)}")
                Log.w(TAG, "init: dash=${res.dash?.take(120)}")
                Log.w(TAG, "init: dasha=${res.dasha?.take(120)}")
                Log.w(TAG, "init: audio.names=${res.audio?.names}")
                Log.w(TAG, "init: audio.order=${res.audio?.order}")

                if (res.seasons.isNullOrEmpty()) {
                    setupMovie(res, startTr)
                } else {
                    setupSeries(res, startTr, startS, startE)
                }
            } catch (e: Exception) {
                Log.e(TAG, "init error", e)
                _uiState.update { it.copy(error = e.message ?: "Ошибка загрузки") }
            }
        }
    }

    private fun setupMovie(res: CollapseResultParsingHtml, startTr: Int) {
        val audio = res.audio
        val translations = audio?.names ?: emptyList()
        val orders = audio?.order ?: emptyList()
        val trIdx = resolveTranslationIndex(startTr, translations.size, orders)

        Log.w(TAG, "setupMovie: translations=${translations.size}, orders=$orders, startTr=$startTr -> trIdx=$trIdx")

        _uiState.update {
            it.copy(
                title = "",
                translations = translations,
                translationIndex = trIdx,
                type = TypeContent.MOVIE.name
            )
        }
        _extra.update {
            it.copy(
                audioOrders = orders,
                currentEpisodeSubtitles = res.cc?.map { s -> s.name } ?: emptyList(),
                subtitleKey = null
            )
        }

        val player = exoPlayer ?: run {
            Log.e(TAG, "setupMovie: exoPlayer is NULL, abort")
            return
        }
        val item = buildSingleMediaItem(res.dash, res.dasha, res.hls, res.cc.orEmpty(), "movie")
        Log.w(TAG, "setupMovie: setMediaItem uri=${item.localConfiguration?.uri} mime=${item.localConfiguration?.mimeType} cc=${res.cc?.size}")
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true

        pendingAudioIndex = trIdx
        pendingDisableSubtitles = true
    }

    private fun setupSeries(
        res: CollapseResultParsingHtml,
        startTr: Int,
        startS: Int,
        startE: Int
    ) {
        sortedSeasons = res.seasons!!.sortedBy { it.season }

        val firstEp = sortedSeasons
            .firstOrNull { !it.blocked }
            ?.episodes
            ?.firstOrNull()
        val translations = firstEp?.audio?.names ?: emptyList()
        val orders = firstEp?.audio?.order ?: emptyList()
        val trIdx = resolveTranslationIndex(startTr, translations.size, orders)

        Log.w(TAG, "setupSeries: translations=${translations.size}, orders=$orders, startTr=$startTr -> trIdx=$trIdx")

        val seasons = sortedSeasons.mapIndexed { idx, s ->
            SeasonInfo(
                originalSeasonIndex = idx,
                number = s.season,
                episodeCount = s.episodes.size
            )
        }

        val seasonIdx = startS.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
        val episodes = buildEpisodesForSeason(sortedSeasons.getOrNull(seasonIdx))
        val epIdx = startE.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))

        _uiState.update {
            it.copy(
                title = "",
                translations = translations,
                translationIndex = trIdx,
                seasons = seasons,
                seasonIndex = seasonIdx,
                episodeIndex = epIdx,
                currentSeasonEpisodes = episodes,
                type = TypeContent.SERIES.name
            )
        }
        _extra.update {
            it.copy(
                audioOrders = orders,
                subtitleKey = null
            )
        }

        updateCurrentEpisodeAndSubtitles(seasonIdx, epIdx)
        rebuildPlaylistAndSeekToCurrent()
    }

    private fun resolveTranslationIndex(startTr: Int, namesSize: Int, orders: List<Int>): Int {
        if (namesSize <= 0) return 0
        if (startTr in 0 until namesSize) return startTr
        val pos = orders.indexOf(startTr)
        if (pos in 0 until namesSize) {
            Log.w(TAG, "resolveTranslationIndex: startTr=$startTr найден в orders на позиции $pos")
            return pos
        }
        Log.w(TAG, "resolveTranslationIndex: startTr=$startTr не найден, fallback 0")
        return 0
    }

    // ─── Построение списков ────────────────────────────────────────────────

    private fun buildEpisodesForSeason(season: SeasonObjectItem?): List<Int> {
        if (season == null) return emptyList()
        return season.episodes.map { it.episode }
    }

    private fun updateCurrentEpisodeAndSubtitles(seasonPos: Int, epPos: Int) {
        val season = sortedSeasons.getOrNull(seasonPos) ?: return
        val ep = season.episodes.getOrNull(epPos) ?: return
        currentEpisode = ep

        val subtitles = ep.cc?.map { it.name } ?: emptyList()
        _extra.update { it.copy(currentEpisodeSubtitles = subtitles) }

        val key = _extra.value.subtitleKey
        if (key != null) {
            val found = ep.cc?.any { normalizeSubtitleName(it.name) == key } == true
            if (!found) {
                _extra.update { it.copy(subtitleKey = null) }
                pendingDisableSubtitles = true
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildSingleMediaItem(
        dash: String?,
        dasha: String?,
        hls: String?,
        cc: List<SubtitleObjectItem>,
        mediaId: String
    ): MediaItem {
        val uri = hls?.takeIf { it.isNotBlank() }
            ?: dash?.takeIf { it.isNotBlank() }
            ?: dasha?.takeIf { it.isNotBlank() }
            ?: ""
        val mime = if (hls?.isNotBlank() == true) {
            MimeTypes.APPLICATION_M3U8
        } else {
            MimeTypes.APPLICATION_MPD
        }
        return MediaItem.Builder()
            .setUri(uri)
            .setMimeType(mime)
            .setMediaId(mediaId)
            .setSubtitleConfigurations(buildSubtitleConfigs(cc))
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun buildSubtitleConfigs(cc: List<SubtitleObjectItem>): List<MediaItem.SubtitleConfiguration> =
        cc.map { sub ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage("und")
                .setLabel(sub.name)
                .build()
        }

    @OptIn(UnstableApi::class)
    private fun buildMediaItems(res: CollapseResultParsingHtml): List<MediaItem> = buildList {
        sortedSeasons.forEach { season ->
            if (season.blocked) return@forEach
            season.episodes.forEach { ep ->
                val uri = ep.hls?.takeIf { it.isNotBlank() }
                    ?: ep.dash?.takeIf { it.isNotBlank() }
                    ?: ep.dasha?.takeIf { it.isNotBlank() }
                    ?: return@forEach
                val mime = if (ep.hls?.isNotBlank() == true) {
                    MimeTypes.APPLICATION_M3U8
                } else {
                    MimeTypes.APPLICATION_MPD
                }
                add(
                    MediaItem.Builder()
                        .setUri(uri)
                        .setMimeType(mime)
                        .setMediaId("s${season.season}_e${ep.episode}")
                        .setSubtitleConfigurations(buildSubtitleConfigs(ep.cc.orEmpty()))
                        .build()
                )
            }
        }
    }

    private fun parseMediaId(id: String): Pair<Int, Int>? {
        val cleaned = id.removePrefix("s")
        val parts = cleaned.split("_e")
        if (parts.size != 2) return null
        val s = parts[0].toIntOrNull() ?: return null
        val e = parts[1].toIntOrNull() ?: return null
        return s to e
    }

    private fun rebuildPlaylistAndSeekToCurrent() {
        val player = exoPlayer ?: run {
            Log.e(TAG, "rebuildPlaylistAndSeekToCurrent: exoPlayer is NULL")
            return
        }
        val res = result ?: return
        val st = _uiState.value

        val items = buildMediaItems(res)
        if (items.isEmpty()) {
            _uiState.update { it.copy(error = "Серии не найдены") }
            return
        }

        Log.w(TAG, "rebuildPlaylist: ${items.size} items, target season=${st.seasonIndex}, ep=${st.episodeIndex}")
        player.setMediaItems(items)
        player.prepare()

        val currentSeason = sortedSeasons.getOrNull(st.seasonIndex)
        val seasonNum = currentSeason?.season ?: 1
        val epNum = st.currentSeasonEpisodes.getOrNull(st.episodeIndex) ?: 1
        val targetId = "s${seasonNum}_e${epNum}"

        val idx = items.indexOfFirst { it.mediaId == targetId }.coerceAtLeast(0)
        player.seekTo(idx, 0L)
        player.playWhenReady = true

        applyAudioForCurrentEpisode()
        applySubtitleForCurrentEpisode()
    }

    // ─── Выбор озвучки / сезона / серии / субтитров ────────────────────────

    fun selectTranslation(trIdx: Int) {
        val st = _uiState.value
        if (trIdx == st.translationIndex) return
        if (trIdx !in st.translations.indices) return

        Log.w(TAG, "selectTranslation: $trIdx → ${st.translations.getOrNull(trIdx)}")

        _uiState.update { it.copy(translationIndex = trIdx) }
        applyAudioForCurrentEpisode()
    }

    private fun applyAudioForCurrentEpisode() {
        val st = _uiState.value
        val trIdx = st.translationIndex
        Log.w(TAG, "applyAudioForCurrentEpisode: trIdx=$trIdx")
        val applied = tryApplyAudioNow(trIdx)
        if (!applied) {
            pendingAudioIndex = trIdx
            Log.w(TAG, "applyAudio: set pending index=$trIdx")
        } else {
            Log.w(TAG, "applyAudio: applied immediately")
        }
    }

    @OptIn(UnstableApi::class)
    private fun tryApplyAudioNow(trackIndex: Int): Boolean {
        val player = exoPlayer ?: return false
        val tracks = player.currentTracks
        if (tracks.groups.isEmpty()) {
            Log.w(TAG, "tryApplyAudioNow: currentTracks пуст")
            return false
        }

        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty()) {
            Log.w(TAG, "tryApplyAudioNow: нет AUDIO групп (всего групп=${tracks.groups.size})")
            return false
        }

        Log.w(TAG, "tryApplyAudioNow: audioGroups=${audioGroups.size}, trackIndex=$trackIndex")
        audioGroups.forEachIndexed { i, g ->
            val f = g.mediaTrackGroup.getFormat(0)
            Log.w(
                TAG,
                "  audio[$i] id=${g.mediaTrackGroup.id} label=${f.label} lang=${f.language} selected=${g.isTrackSelected(0)}"
            )
        }

        // НЕ фильтруем по mediaTrackGroup.id — у HLS он уникален для каждой дорожки.
        if (trackIndex !in audioGroups.indices) {
            Log.w(TAG, "tryApplyAudioNow: index=$trackIndex вне диапазона (0..${audioGroups.size - 1})")
            return false
        }

        val group = audioGroups[trackIndex]
        val format = group.mediaTrackGroup.getFormat(0)
        Log.w(
            TAG,
            "tryApplyAudioNow: выбираю audio[$trackIndex] id=${group.mediaTrackGroup.id} label=${format.label} lang=${format.language}"
        )

        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()

        return true
    }

    fun selectSeason(seasonIdx: Int) {
        val st = _uiState.value
        if (seasonIdx == st.seasonIndex) return
        if (seasonIdx !in st.seasons.indices) return

        val episodes = buildEpisodesForSeason(sortedSeasons.getOrNull(seasonIdx))
        _uiState.update {
            it.copy(
                seasonIndex = seasonIdx,
                episodeIndex = 0,
                currentSeasonEpisodes = episodes
            )
        }
        updateCurrentEpisodeAndSubtitles(seasonIdx, 0)
        rebuildPlaylistAndSeekToCurrent()
    }

    fun selectEpisode(episodeIdx: Int) {
        val st = _uiState.value
        if (episodeIdx == st.episodeIndex) return
        if (episodeIdx !in st.currentSeasonEpisodes.indices) return

        _uiState.update { it.copy(episodeIndex = episodeIdx) }
        updateCurrentEpisodeAndSubtitles(st.seasonIndex, episodeIdx)
        rebuildPlaylistAndSeekToCurrent()
    }

    fun selectSubtitle(key: String?) {
        _extra.update { it.copy(subtitleKey = key) }
        val applied = tryApplySubtitleNow(key)
        if (!applied) {
            if (key == null) pendingDisableSubtitles = true
            else pendingSubtitleKey = key
            Log.w(TAG, "selectSubtitle: pending key=$key")
        }
    }

    @OptIn(UnstableApi::class)
    private fun tryApplySubtitleNow(key: String?): Boolean {
        val player = exoPlayer ?: return false
        val tracks = player.currentTracks
        if (tracks.groups.isEmpty()) return false

        if (key == null) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            Log.w(TAG, "applySubtitleNow: disabled")
            return true
        }
        val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        val match = textGroups.firstOrNull { group ->
            (0 until group.mediaTrackGroup.length).any { i ->
                normalizeSubtitleName(group.mediaTrackGroup.getFormat(i).label ?: "") == key
            }
        }
        if (match != null) {
            val trackIndex = (0 until match.mediaTrackGroup.length).firstOrNull { i ->
                normalizeSubtitleName(match.mediaTrackGroup.getFormat(i).label ?: "") == key
            } ?: 0
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(match.mediaTrackGroup, trackIndex))
                .build()
            Log.w(TAG, "applySubtitleNow: key='$key' -> group=${match.mediaTrackGroup.id}, track=$trackIndex")
            return true
        }
        Log.w(TAG, "applySubtitleNow: key='$key' not found in ${textGroups.size} text groups")
        return false
    }

    private fun applySubtitleForCurrentEpisode() {
        val key = _extra.value.subtitleKey
        val applied = tryApplySubtitleNow(key)
        if (!applied) {
            if (key == null) pendingDisableSubtitles = true
            else pendingSubtitleKey = key
        }
    }

    // ─── Управление воспроизведением ───────────────────────────────────────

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
        else if (st.seasonIndex > 0) {
            val prevSeason = st.seasonIndex - 1
            val eps = buildEpisodesForSeason(sortedSeasons.getOrNull(prevSeason))
            _uiState.update {
                it.copy(
                    seasonIndex = prevSeason,
                    episodeIndex = (eps.size - 1).coerceAtLeast(0),
                    currentSeasonEpisodes = eps
                )
            }
            updateCurrentEpisodeAndSubtitles(prevSeason, (eps.size - 1).coerceAtLeast(0))
            rebuildPlaylistAndSeekToCurrent()
        }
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
}