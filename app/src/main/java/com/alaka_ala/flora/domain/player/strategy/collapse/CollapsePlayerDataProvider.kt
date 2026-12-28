package com.alaka_ala.flora.domain.player.strategy.collapse

import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CollapsePlayerDataProvider(
    private val repo: CollapseRepository = CollapseRepository(),
) : PlayerDataProvider {

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        try {
            val res = repo.getDataSource(movieId)
            val seasons = res.seasons
            if (seasons.isNullOrEmpty()) {
                // Фильм
                PlayerContent.Film(
                    // TODO : Добавить название фильма в плеер
                    title = "",
                    hls = res.hls,
                    dash = res.dash,
                    dasha = res.dasha,
                    audio = res.audio?.names?.mapIndexed { i, name ->
                        AudioTrack(name, res.audio.order?.getOrNull(i))
                    } ?: emptyList(),
                    subtitles = res.cc?.map { SubtitleTrack(it.name, it.url) } ?: emptyList(),
                )
            } else {
                // Сериал
                PlayerContent.Serial(
                    // TODO : Добавить название сериала в плеер
                    title = "",
                    seasons = seasons.map { s ->
                        Season(
                            number = s.season,
                            blocked = s.blocked,
                            episodes = s.episodes.map { e ->
                                Episode(
                                    number = e.episode,
                                    hls = e.hls,
                                    dash = e.dash,
                                    dasha = e.dasha,
                                    audio = e.audio?.names?.mapIndexed { i, name ->
                                        AudioTrack(name, e.audio.order?.getOrNull(i))
                                    } ?: emptyList(),
                                    subtitles = e.cc?.map { SubtitleTrack(it.name, it.url) } ?: emptyList(),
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
}