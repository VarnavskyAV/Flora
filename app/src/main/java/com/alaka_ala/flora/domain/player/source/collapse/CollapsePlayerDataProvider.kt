package com.alaka_ala.flora.domain.player.source.collapse

import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import com.alaka_ala.flora.data.network.cdn.collapse.models.SubtitleObjectItem
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.models.Episode
import com.alaka_ala.flora.domain.player.models.MediaStream
import com.alaka_ala.flora.domain.player.models.PlayerContent
import com.alaka_ala.flora.domain.player.models.Rendition
import com.alaka_ala.flora.domain.player.models.Season
import com.alaka_ala.flora.domain.player.models.StreamKind
import com.alaka_ala.flora.domain.player.models.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CollapsePlayerDataProvider(
    private val repo: CollapseRepository = CollapseRepository(),
) : PlayerDataProvider {

    override val id: PlayerSourceId = PlayerSourceId.COLLAPSE

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        try {
            val res = repo.getDataSource(movieId)
            val seasons = res.seasons
            if (seasons.isNullOrEmpty()) {
                PlayerContent.Film(
                    title = "",
                    renditions = renditions(res.hls, res.dash, res.dasha, res.audio?.names, res.audio?.order, res.cc),
                )
            } else {
                PlayerContent.Serial(
                    title = "",
                    seasons = seasons.map { season ->
                        Season(
                            number = season.season,
                            blocked = season.blocked,
                            episodes = season.episodes.map { episode ->
                                Episode(
                                    number = episode.episode,
                                    renditions = renditions(
                                        episode.hls,
                                        episode.dash,
                                        episode.dasha,
                                        episode.audio?.names,
                                        episode.audio?.order,
                                        episode.cc,
                                    ),
                                )
                            },
                        )
                    }.sortedBy { it.number },
                )
            }
        } catch (e: Exception) {
            PlayerContent.Error(e.message ?: "Ошибка загрузки")
        }
    }

    private fun renditions(
        hls: String?,
        dash: String?,
        dasha: String?,
        names: List<String>?,
        orders: List<Int>?,
        subtitles: List<SubtitleObjectItem>?,
    ): List<Rendition> {
        val stream = streamOf(hls, dash, dasha, subtitles) ?: return emptyList()
        val labels = names.orEmpty()
        if (labels.isEmpty()) return listOf(Rendition(label = "Оригинал", stream = stream, inBandAudioIndex = 0))
        return labels.mapIndexed { index, name ->
            Rendition(
                label = name,
                stream = stream,
                inBandAudioIndex = index,
                externalId = orders?.getOrNull(index),
            )
        }
    }

    private fun streamOf(
        hls: String?,
        dash: String?,
        dasha: String?,
        subtitles: List<SubtitleObjectItem>?,
    ): MediaStream? {
        val hlsUrl = hls?.takeIf { it.isNotBlank() }
        val dashUrl = dash?.takeIf { it.isNotBlank() } ?: dasha?.takeIf { it.isNotBlank() }
        val uri = hlsUrl ?: dashUrl ?: return null
        return MediaStream(
            uri = uri,
            kind = if (hlsUrl != null) StreamKind.Hls else StreamKind.Dash,
            subtitles = subtitles.orEmpty().map { SubtitleTrack(it.name, it.url) },
        )
    }
}
