package com.alaka_ala.flora.domain.player.strategy.hdvb

import com.alaka_ala.flora.data.network.cdn.hdvb.RetrofitClientHdvb
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.HdvbResult
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HdvbPlayerDataProvider : PlayerDataProvider {

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        when (val res = RetrofitClientHdvb.parser.fetch(movieId)) {
            is HdvbResult.Film -> PlayerContent.Film(
                title = res.info.titleRu ?: "",
                hls = res.url,
                dash = null,
                dasha = null,
                audio = listOf(AudioTrack(res.info.translator ?: "Unknown")),
                subtitles = emptyList(),
            )

            is HdvbResult.Serial -> PlayerContent.Serial(
                title = res.info.titleRu ?: "",
                seasons = res.seasons.mapIndexed { sIdx, s ->
                    Season(
                        number = sIdx + 1,
                        episodes = s.episodes.orEmpty().mapIndexed { eIdx, e ->
                            // HDVB хранит fileToken — его нужно резолвить через URL-схему
                            val audio = e.translations.orEmpty().map {
                                AudioTrack(
                                    name = it.title ?: "Озвучка",
                                    order = it.fileToken?.let { token ->
                                        // Кладём токен в URL-схему, резолвится в DataSource
                                        HDVB_TOKEN_PREFIX + token
                                    }?.hashCode(),
                                )
                            }
                            Episode(
                                number = eIdx + 1,
                                hls = e.translations?.firstOrNull()?.fileToken
                                    ?.let { HDVB_TOKEN_PREFIX + it },
                                dash = null,
                                dasha = null,
                                audio = audio,
                                subtitles = emptyList(),
                            )
                        },
                    )
                },
            )

            is HdvbResult.Error -> PlayerContent.Error(res.message)
        }
    }

    companion object {
        const val HDVB_TOKEN_PREFIX = "hdvb-token://"
    }
}