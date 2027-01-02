package com.alaka_ala.flora.domain.player.source.collapse

import android.net.Uri
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseResultParsingHtml
import com.alaka_ala.flora.data.network.cdn.collapse.models.SubtitleObjectItem
import com.alaka_ala.flora.domain.player.PlayerDataProvider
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
    private val preferredStream: CollapseStreamPreference = CollapseStreamPreference.Dasha,
    private val originalAudioLabel: String = "Original",
) : PlayerDataProvider {

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        try {
            val res = repo.getDataSource(movieId)
            if (preferredStream.selectsAv1 && hasAv1Stream(res) && !Av1DecoderSupport.isAvailable()) {
                return@withContext PlayerContent.Error(R.string.player_error_av1)
            }
            val seasons = res.seasons
            if (seasons.isNullOrEmpty()) {
                PlayerContent.Film(
                    title = "",
                    renditions = renditions(
                        hls = res.hls,
                        dash = res.dash,
                        dasha = res.dasha,
                        names = res.audio?.names,
                        orders = res.audio?.order,
                        subtitles = res.cc,
                        tokenName = res.tokenName,
                        tokenValue = res.tokenValue,
                        preferredStream = preferredStream,
                    ),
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
                                        hls = episode.hls,
                                        dash = episode.dash,
                                        dasha = episode.dasha,
                                        names = episode.audio?.names,
                                        orders = episode.audio?.order,
                                        subtitles = episode.cc,
                                        tokenName = res.tokenName,
                                        tokenValue = res.tokenValue,
                                        preferredStream = preferredStream,
                                    ),
                                )
                            },
                        )
                    }.sortedBy { it.number },
                )
            }
        } catch (e: Exception) {
            PlayerContent.Error(R.string.player_error_load_short)
        }
    }

    private fun renditions(
        hls: String?,
        dash: String?,
        dasha: String?,
        names: List<String>?,
        orders: List<Int>?,
        subtitles: List<SubtitleObjectItem>?,
        tokenName: String?,
        tokenValue: String?,
        preferredStream: CollapseStreamPreference,
    ): List<Rendition> {
        val stream = streamOf(
            hls = hls,
            dash = dash,
            dasha = dasha,
            subtitles = subtitles,
            tokenName = tokenName,
            tokenValue = tokenValue,
            preferredStream = preferredStream,
        ) ?: return emptyList()
        val labels = names.orEmpty()
        if (labels.isEmpty()) {
            return listOf(
                Rendition(
                    label = originalAudioLabel,
                    stream = stream,
                    inBandAudioIndex = 0,
                )
            )
        }
        return labels.mapIndexed { index, name ->
            Rendition(
                label = name,
                stream = stream,
                inBandAudioIndex = index,
                externalId = orders?.getOrNull(index),
            )
        }
    }

    /**
     * Порядок берётся из выбранной пользователем настройки. По умолчанию
     * он как у штатного веб-плеера Collapse: AV1-DASH ([dasha]), затем
     * обычный DASH и только потом HLS.
     *
     * В HLS/VP9 CDN может отдать вместо сегмента фильма рекламный ролик,
     * не меняя манифест. AV1-ветка в проверках остаётся чистой. Если выбран
     * AV1-приоритет, но системного декодера нет, fetch() возвращает понятную
     * ошибку, а не тихо уходит в HLS. При выборе DASH/HLS AV1 не требуется.
     */
    private fun streamOf(
        hls: String?,
        dash: String?,
        dasha: String?,
        subtitles: List<SubtitleObjectItem>?,
        tokenName: String?,
        tokenValue: String?,
        preferredStream: CollapseStreamPreference,
    ): MediaStream? {
        val dashaUrl = dasha?.takeIf { it.isNotBlank() }?.let { appendStreamToken(it, tokenName, tokenValue) }
        val dashUrl = dash?.takeIf { it.isNotBlank() }?.let { appendStreamToken(it, tokenName, tokenValue) }
        val hlsUrl = hls?.takeIf { it.isNotBlank() }?.let { appendStreamToken(it, tokenName, tokenValue) }
        val order = when (preferredStream) {
            CollapseStreamPreference.Dasha -> listOf(
                dashaUrl to StreamKind.Dash,
                dashUrl to StreamKind.Dash,
                hlsUrl to StreamKind.Hls,
            )
            CollapseStreamPreference.Dash -> listOf(
                dashUrl to StreamKind.Dash,
                hlsUrl to StreamKind.Hls,
            )
            CollapseStreamPreference.Hls -> listOf(
                hlsUrl to StreamKind.Hls,
                dashUrl to StreamKind.Dash,
            )
        }
        val (uri, kind) = order.firstOrNull { it.first != null } ?: return null
        return MediaStream(
            uri = uri ?: return null,
            kind = kind,
            subtitles = subtitles.orEmpty().map { SubtitleTrack(it.name, it.url) },
        )
    }

    private fun hasAv1Stream(res: CollapseResultParsingHtml): Boolean {
        if (!res.dasha.isNullOrBlank()) return true
        return res.seasons.orEmpty().any { season ->
            season.episodes.any { episode -> !episode.dasha.isNullOrBlank() }
        }
    }

    /**
     * Повторяет поведение JS-плеера: добавляет к URL потока случайный
     * параметр страницы. Сервер сам переносит его в URL дочерних плейлистов
     * и сегментов, поэтому достаточно добавить его к исходному URL.
     */
    private fun appendStreamToken(url: String, tokenName: String?, tokenValue: String?): String {
        val name = tokenName?.takeIf { it.isNotBlank() } ?: return url
        val value = tokenValue?.takeIf { it.isNotBlank() } ?: return url
        return runCatching {
            val uri = Uri.parse(url)
            if (uri.getQueryParameter(name) != null) {
                url
            } else {
                uri.buildUpon()
                    .appendQueryParameter(name, value)
                    .build()
                    .toString()
            }
        }.getOrDefault(url)
    }

}
