package com.alaka_ala.flora.domain.player.models

import androidx.annotation.StringRes

/**
 * Поставщик отдаёт только это. Телефон и ТВ не знают про HTML, токены и DTO CDN.
 *
 * Озвучка — это [Rendition]. Если дорожки лежат в одном манифесте (Collapse),
 * у всех озвучек один и тот же [MediaStream], а отличается [Rendition.inBandAudioIndex].
 * Если у озвучки свой файл (HDVB), у каждой свой [MediaStream].
 * [MediaStream] == null значит, что этой озвучки нет у конкретной серии.
 */
sealed interface PlayerContent {
    data class Film(
        val title: String,
        val renditions: List<Rendition>,
    ) : PlayerContent

    data class Serial(
        val title: String,
        val seasons: List<Season>,
    ) : PlayerContent

    data class Error(@StringRes val messageRes: Int) : PlayerContent
}

enum class StreamKind { Hls, Dash }

data class MediaStream(
    val uri: String,
    val kind: StreamKind,
    val subtitles: List<SubtitleTrack> = emptyList(),
)

data class Rendition(
    val label: String,
    val stream: MediaStream?,
    /** Индекс аудиогруппы внутри манифеста. null — дорожку не переключать. */
    val inBandAudioIndex: Int? = null,
    /** Внешний id озвучки (например order у Collapse), если старт передали не индексом. */
    val externalId: Int? = null,
)

data class Season(
    val number: Int,
    val episodes: List<Episode>,
    val blocked: Boolean = false,
)

data class Episode(
    val number: Int,
    val renditions: List<Rendition>,
)

data class SubtitleTrack(
    val name: String,
    val url: String,
    val mimeType: String = "text/vtt",
)
