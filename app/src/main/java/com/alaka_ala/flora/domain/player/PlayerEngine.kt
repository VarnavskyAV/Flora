package com.alaka_ala.flora.domain.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.player.models.VideoQualityOption
import com.alaka_ala.flora.domain.player.util.normalizeSubtitleName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlayerEngine(
    context: Context,
    initialUpstreamFactory: DataSource.Factory = defaultUpstream(context),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * ExoPlayer создаётся один раз и остаётся привязанным к [PlayerView] на телефоне и ТВ.
     * При смене источника меняется только фабрика сетевых запросов внутри неё.
     */
    private val upstreamFactory = SwitchableDataSourceFactory(initialUpstreamFactory)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(upstreamFactory))
        .build()

    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private var pendingAudioIndex: Int? = null
    private var pendingSubtitleKey: String? = null
    private var pendingDisableSubtitles: Boolean = false
    private var desiredVideoQualityId: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.update {
                    it.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                        durationMs = player.duration.coerceAtLeast(0L),
                        ended = playbackState == Player.STATE_ENDED,
                    )
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _state.update { it.copy(currentMediaId = mediaItem?.mediaId) }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update { it.copy(error = error.message) }
            }

            override fun onTracksChanged(tracks: Tracks) {
                applyPendingTracks(tracks)
                syncVideoQuality(tracks)
            }
        })

        // Тикер позиции
        scope.launch {
            while (true) {
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(0L),
                    )
                }
                kotlinx.coroutines.delay(500)
            }
        }
    }

    // ─── Публичный API ─────────────────────────────────────────────────────

    fun setUpstreamFactory(factory: DataSource.Factory) {
        upstreamFactory.update(factory)
        desiredVideoQualityId = null
        clearVideoOverride()
        _state.update {
            it.copy(
                videoQualities = emptyList(),
                selectedVideoQualityId = null,
            )
        }
    }

    fun setPlaylist(
        items: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean = true,
    ) {
        pendingAudioIndex = null
        pendingSubtitleKey = null
        pendingDisableSubtitles = false
        _state.update { it.copy(error = null, ended = false) }
        player.setMediaItems(items, startIndex, startPositionMs)
        player.prepare()
        player.playWhenReady = playWhenReady
    }

    /** Останавливает старый контент, если новый источник не дал ни одного потока. */
    fun clearPlaylist() {
        pendingAudioIndex = null
        pendingSubtitleKey = null
        pendingDisableSubtitles = false
        desiredVideoQualityId = null
        player.stop()
        player.clearMediaItems()
        clearVideoOverride()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                ended = false,
                positionMs = 0L,
                durationMs = 0L,
                currentMediaId = null,
                error = null,
                videoQualities = emptyList(),
                selectedVideoQualityId = null,
            )
        }
    }

    fun selectAudio(index: Int) {
        if (!tryApplyAudioNow(index)) pendingAudioIndex = index
    }

    fun selectSubtitle(key: String?) {
        if (!tryApplySubtitleNow(key)) {
            if (key == null) pendingDisableSubtitles = true else pendingSubtitleKey = key
        }
    }

    /** null — автоматический выбор, иначе id одного из [EngineState.videoQualities]. */
    fun selectVideoQuality(id: String?) {
        desiredVideoQualityId = id
        if (id == null) {
            clearVideoOverride()
        } else {
            videoQualityCandidates(player.currentTracks)
                .firstOrNull { it.option.id == id }
                ?.let(::applyVideoQualityOverride)
        }
        _state.update { it.copy(selectedVideoQualityId = id) }
    }

    fun togglePlayPause() = if (player.isPlaying) player.pause() else player.play()
    fun seekTo(ms: Long) = player.seekTo(ms.coerceAtLeast(0L))
    fun seekBy(deltaMs: Long) {
        val newPos = (player.currentPosition + deltaMs)
            .coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(newPos)
    }

    fun release() {
        scope.cancel()
        player.release()
    }

    // ─── Треки ─────────────────────────────────────────────────────────────

    private fun applyPendingTracks(tracks: Tracks) {
        pendingAudioIndex?.let { idx ->
            if (tryApplyAudioNow(idx)) pendingAudioIndex = null
        }
        when {
            pendingDisableSubtitles -> {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                pendingDisableSubtitles = false
            }
            pendingSubtitleKey != null -> {
                if (tryApplySubtitleNow(pendingSubtitleKey)) pendingSubtitleKey = null
            }
        }
    }

    /**
     * Собирает доступные видео-треки и применяет выбранное пользователем
     * качество. Выбор хранится по разрешению, поэтому переживает смену серии.
     * Если такого разрешения в новом ролике нет, возвращаемся к автоматике.
     */
    private fun syncVideoQuality(tracks: Tracks) {
        val candidates = videoQualityCandidates(tracks)
        val desired = desiredVideoQualityId
        val match = desired?.let { id -> candidates.firstOrNull { it.option.id == id } }
        if (desired != null && match == null) {
            desiredVideoQualityId = null
            clearVideoOverride()
        }
        _state.update {
            it.copy(
                videoQualities = candidates.map { candidate -> candidate.option },
                selectedVideoQualityId = desiredVideoQualityId,
            )
        }
        match?.let(::applyVideoQualityOverride)
    }

    private fun videoQualityCandidates(tracks: Tracks): List<VideoQualityCandidate> {
        val bestByResolution = LinkedHashMap<String, VideoQualityCandidate>()
        tracks.groups.forEach { group ->
            if (group.type != C.TRACK_TYPE_VIDEO) return@forEach
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                val resolution = format.height.takeIf { it > 0 }
                    ?: format.width.takeIf { it > 0 }
                val id = when {
                    resolution != null -> "res:$resolution"
                    format.bitrate > 0 -> "bitrate:${format.bitrate}"
                    else -> "track:${group.mediaTrackGroup.id}:$trackIndex"
                }
                val label = if (resolution != null) {
                    "${resolution}p"
                } else {
                    appContext.getString(R.string.player_quality_unknown)
                }
                val candidate = VideoQualityCandidate(
                    option = VideoQualityOption(id = id, label = label),
                    group = group,
                    trackIndex = trackIndex,
                    resolution = resolution ?: 0,
                    bitrate = format.bitrate,
                )
                val current = bestByResolution[id]
                if (current == null || candidate.bitrate > current.bitrate) {
                    bestByResolution[id] = candidate
                }
            }
        }
        return bestByResolution.values.sortedWith(
            compareByDescending<VideoQualityCandidate> { it.resolution }
                .thenByDescending { it.bitrate },
        )
    }

    private fun applyVideoQualityOverride(candidate: VideoQualityCandidate) {
        val group = candidate.group
        val currentOverride = player.trackSelectionParameters.overrides[group.mediaTrackGroup]
        if (currentOverride != null &&
            currentOverride.trackIndices.size == 1 &&
            currentOverride.trackIndices[0] == candidate.trackIndex
        ) {
            return
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, candidate.trackIndex),
            )
            .build()
    }

    private fun clearVideoOverride() {
        val parameters = player.trackSelectionParameters
        if (parameters.overrides.values.none { it.type == C.TRACK_TYPE_VIDEO }) return
        player.trackSelectionParameters = parameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
    }

    private fun tryApplyAudioNow(trackIndex: Int): Boolean {
        val tracks = player.currentTracks
        if (tracks.groups.isEmpty()) return false
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (trackIndex !in audioGroups.indices) return false

        val group = audioGroups[trackIndex]
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
        return true
    }

    private fun tryApplySubtitleNow(key: String?): Boolean {
        val tracks = player.currentTracks
        if (tracks.groups.isEmpty()) return false

        if (key == null) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            return true
        }
        val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        val match = textGroups.firstOrNull { group ->
            (0 until group.mediaTrackGroup.length).any { i ->
                normalizeSubtitleName(group.mediaTrackGroup.getFormat(i).label ?: "") == key
            }
        } ?: return false

        val trackIndex = (0 until match.mediaTrackGroup.length).firstOrNull { i ->
            normalizeSubtitleName(match.mediaTrackGroup.getFormat(i).label ?: "") == key
        } ?: 0

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(match.mediaTrackGroup, trackIndex))
            .build()
        return true
    }

    companion object {
        fun defaultUpstream(context: Context): DataSource.Factory {
            val http = DefaultHttpDataSource.Factory()
                .setUserAgent(
                    "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .setAllowCrossProtocolRedirects(true)
            return DefaultDataSource.Factory(context, http)
        }
    }

    private data class VideoQualityCandidate(
        val option: VideoQualityOption,
        val group: Tracks.Group,
        val trackIndex: Int,
        val resolution: Int,
        val bitrate: Int,
    )

    private class SwitchableDataSourceFactory(
        initial: DataSource.Factory,
    ) : DataSource.Factory {
        @Volatile
        private var current: DataSource.Factory = initial

        fun update(factory: DataSource.Factory) {
            current = factory
        }

        override fun createDataSource(): DataSource = current.createDataSource()
    }
}

data class EngineState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val ended: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentMediaId: String? = null,
    val error: String? = null,
    val videoQualities: List<VideoQualityOption> = emptyList(),
    val selectedVideoQualityId: String? = null,
)
