package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.player.models.MediaStream
import com.alaka_ala.flora.domain.player.models.PlaybackRequest
import com.alaka_ala.flora.domain.player.models.PlayerContent
import com.alaka_ala.flora.domain.player.models.PlayerSnapshot
import com.alaka_ala.flora.domain.player.models.Rendition
import com.alaka_ala.flora.domain.player.models.SeasonEntry
import kotlin.collections.getOrNull
import kotlin.collections.indexOfFirst

/**
 * Каталог плеера без UI и без ExoPlayer.
 * Телефон и ТВ вызывают одни и те же методы и сами кладут [PlaybackRequest] в плеер.
 */
class PlayerSession(
    private val provider: PlayerDataProvider,
) {
    private var film: PlayerContent.Film? = null
    private var serial: PlayerContent.Serial? = null
    private var loaded = false
    private var loadErrorRes: Int? = null

    private var translationIndex = 0
    private var seasonIndex = 0
    private var episodeIndex = 0

    private var lastSignature: List<String> = emptyList()

    suspend fun load(
        movieId: String,
        startTranslation: Int,
        startSeason: Int,
        startEpisode: Int,
    ): PlaybackRequest {
        film = null
        serial = null
        loaded = false
        loadErrorRes = null
        lastSignature = emptyList()

        when (val content = provider.fetch(movieId)) {
            is PlayerContent.Error -> loadErrorRes = content.messageRes
            is PlayerContent.Film -> {
                film = content
                translationIndex = resolveTranslation(content.renditions, startTranslation)
            }
            is PlayerContent.Serial -> {
                serial = content
                translationIndex = resolveTranslation(canonicalRenditions(), startTranslation)
                val seasons = visibleSeasons()
                seasonIndex = startSeason.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
                val episodes = seasons.getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
                episodeIndex = startEpisode.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
            }
        }
        loaded = true
        return buildRequest()
    }

    fun selectTranslation(index: Int): PlaybackRequest {
        val labels = translationLabels()
        if (index == translationIndex || index !in labels.indices) return idle()
        if (serial != null && labels.size <= 1) return idle()
        translationIndex = index
        val seasons = visibleSeasons()
        seasonIndex = seasonIndex.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
        val episodes = seasons.getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
        episodeIndex = episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
        return buildRequest()
    }

    fun selectSeason(index: Int): PlaybackRequest {
        val seasons = visibleSeasons()
        if (index == seasonIndex || index !in seasons.indices) return idle()
        seasonIndex = index
        episodeIndex = 0
        return buildRequest()
    }

    fun selectEpisode(index: Int): PlaybackRequest {
        val episodes = visibleSeasons().getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
        if (index == episodeIndex || index !in episodes.indices) return idle()
        episodeIndex = index
        return buildRequest()
    }

    fun next(): PlaybackRequest? {
        val episodes = visibleSeasons().getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
        if (episodeIndex + 1 < episodes.size) {
            episodeIndex += 1
            return buildRequest()
        }
        val seasons = visibleSeasons()
        if (seasonIndex + 1 < seasons.size) {
            seasonIndex += 1
            episodeIndex = 0
            return buildRequest()
        }
        return null
    }

    /** Есть ли следующая серия или сезон, не изменяя текущий выбор. */
    fun hasNext(): Boolean {
        val seasons = visibleSeasons()
        val episodes = seasons.getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
        return episodeIndex + 1 < episodes.size || seasonIndex + 1 < seasons.size
    }

    fun previous(): PlaybackRequest? {
        if (episodeIndex > 0) {
            episodeIndex -= 1
            return buildRequest()
        }
        if (seasonIndex > 0) {
            seasonIndex -= 1
            val episodes = visibleSeasons().getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
            episodeIndex = (episodes.size - 1).coerceAtLeast(0)
            return buildRequest()
        }
        return null
    }

    /** Сдвиг индексов, когда плеер сам перешёл на соседний MediaItem. Плейлист не трогаем. */
    fun onMediaChanged(mediaId: String): PlayerSnapshot? {
        if (serial == null) return null
        val parsed = parseMediaId(mediaId) ?: return null
        val (seasonNumber, episodeNumber) = parsed
        val seasons = visibleSeasons()
        val seasonPos = seasons.indexOfFirst { it.number == seasonNumber }
        if (seasonPos < 0) return null
        seasonIndex = seasonPos
        episodeIndex = seasons[seasonPos].episodeNumbers.indexOf(episodeNumber).coerceAtLeast(0)
        return snapshot(collect())
    }

    private fun idle(): PlaybackRequest {
        val playables = collect()
        val start = startIndex(playables)
        return PlaybackRequest(
            snapshot = snapshot(playables),
            items = playables.map { PlayerPlaylistBuilder.item(it.mediaId, it.stream) },
            startIndex = start,
            playlistChanged = false,
        )
    }

    private fun buildRequest(): PlaybackRequest {
        val playables = collect()
        val signature = playables.map { "${it.mediaId}|${it.stream.uri}" }
        val changed = signature != lastSignature
        lastSignature = signature
        val start = startIndex(playables)
        return PlaybackRequest(
            snapshot = snapshot(playables),
            items = playables.map { PlayerPlaylistBuilder.item(it.mediaId, it.stream) },
            startIndex = start,
            playlistChanged = changed,
        )
    }

    private fun snapshot(playables: List<Playable>): PlayerSnapshot {
        val start = startIndex(playables)
        val current = playables.getOrNull(start)
        val emptyMessageRes = if (serial != null) {
            R.string.player_empty_episodes
        } else {
            R.string.player_empty_source
        }
        return PlayerSnapshot(
            title = film?.title ?: serial?.title ?: "",
            isSeries = serial != null,
            translations = translationLabels(),
            translationIndex = translationIndex,
            seasons = visibleSeasons(),
            seasonIndex = seasonIndex,
            episodeIndex = episodeIndex,
            subtitles = current?.stream?.subtitles?.map { it.name }.orEmpty(),
            audioTrackIndex = current?.audioTrackIndex,
            errorRes = loadErrorRes ?: if (loaded && playables.isEmpty()) emptyMessageRes else null,
        )
    }

    private fun collect(): List<Playable> {
        film?.let { movie ->
            val rendition = movie.renditions.getOrNull(translationIndex)
                ?: movie.renditions.firstOrNull()
            val stream = rendition?.stream ?: return emptyList()
            return listOf(Playable("movie", stream, rendition.inBandAudioIndex))
        }
        val series = serial ?: return emptyList()
        return buildList {
            series.seasons.forEach { season ->
                if (season.blocked) return@forEach
                season.episodes.forEach { episode ->
                    val rendition = episode.renditions.getOrNull(translationIndex) ?: return@forEach
                    val stream = rendition.stream ?: return@forEach
                    add(
                        Playable(
                            mediaId = mediaId(season.number, episode.number),
                            stream = stream,
                            audioTrackIndex = rendition.inBandAudioIndex,
                        )
                    )
                }
            }
        }
    }

    private fun visibleSeasons(): List<SeasonEntry> {
        val series = serial ?: return emptyList()
        return series.seasons.mapNotNull { season ->
            if (season.blocked) return@mapNotNull null
            val numbers = season.episodes.mapNotNull { episode ->
                val stream = episode.renditions.getOrNull(translationIndex)?.stream
                if (stream == null) null else episode.number
            }
            if (numbers.isEmpty()) null else SeasonEntry(season.number, numbers)
        }
    }

    private fun translationLabels(): List<String> = canonicalRenditions().map { it.label }

    private fun canonicalRenditions(): List<Rendition> {
        film?.let { return it.renditions }
        val series = serial ?: return emptyList()
        return series.seasons.asSequence()
            .filter { !it.blocked }
            .flatMap { it.episodes.asSequence() }
            .firstOrNull { it.renditions.isNotEmpty() }
            ?.renditions
            .orEmpty()
    }

    private fun resolveTranslation(renditions: List<Rendition>, start: Int): Int {
        if (renditions.isEmpty()) return 0
        if (start in renditions.indices) return start
        val byExternalId = renditions.indexOfFirst { it.externalId == start }
        return if (byExternalId >= 0) byExternalId else 0
    }

    private fun startIndex(playables: List<Playable>): Int {
        if (playables.isEmpty()) return 0
        val movie = film
        if (movie != null) return 0
        val season = visibleSeasons().getOrNull(seasonIndex) ?: return 0
        val episodeNumber = season.episodeNumbers.getOrNull(episodeIndex) ?: return 0
        val id = mediaId(season.number, episodeNumber)
        return playables.indexOfFirst { it.mediaId == id }.coerceAtLeast(0)
    }

    private fun mediaId(seasonNumber: Int, episodeNumber: Int) = "s${seasonNumber}_e$episodeNumber"

    private fun parseMediaId(id: String): Pair<Int, Int>? {
        val parts = id.removePrefix("s").split("_e")
        if (parts.size != 2) return null
        val season = parts[0].toIntOrNull() ?: return null
        val episode = parts[1].toIntOrNull() ?: return null
        return season to episode
    }

    private data class Playable(
        val mediaId: String,
        val stream: MediaStream,
        val audioTrackIndex: Int?,
    )
}
