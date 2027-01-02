package com.alaka_ala.flora.domain.player.source.hdvb

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.alaka_ala.flora.data.network.cdn.hdvb.RetrofitClientHdvb
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.HdvbResult
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.models.Episode
import com.alaka_ala.flora.domain.player.models.MediaStream
import com.alaka_ala.flora.domain.player.models.PlayerContent
import com.alaka_ala.flora.domain.player.models.Rendition
import com.alaka_ala.flora.domain.player.models.Season
import com.alaka_ala.flora.domain.player.models.StreamKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class HdvbPlayerDataProvider(
    private val unknownAudioLabel: String = "Audio",
) : PlayerDataProvider {

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        when (val res = RetrofitClientHdvb.parser.fetch(movieId)) {
            is HdvbResult.Film -> PlayerContent.Film(
                title = res.info.titleRu ?: "",
                renditions = listOf(
                    Rendition(
                        label = res.info.translator ?: "Unknown",
                        stream = MediaStream(res.url, StreamKind.Hls),
                    )
                ),
            )

            is HdvbResult.Serial -> PlayerContent.Serial(
                title = res.info.titleRu ?: "",
                seasons = res.seasons.mapIndexed { seasonIndex, season ->
                    Season(
                        number = seasonIndex + 1,
                        episodes = season.episodes.orEmpty().mapIndexed { episodeIndex, episode ->
                            Episode(
                                number = episodeIndex + 1,
                                renditions = episode.translations.orEmpty().map { translation ->
                                    val token = translation.fileToken
                                    Rendition(
                                        label = translation.title ?: unknownAudioLabel,
                                        stream = token?.let {
                                            MediaStream(
                                                HdvbResolvingDataSource.TOKEN_SCHEME + it,
                                                StreamKind.Hls,
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )

            is HdvbResult.Error -> PlayerContent.Error(res.messageRes)
        }
    }
}
