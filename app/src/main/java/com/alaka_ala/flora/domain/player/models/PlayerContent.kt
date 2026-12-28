package com.alaka_ala.flora.domain.player.models

sealed interface PlayerContent {
    data class Film(
        val title: String,
        val hls: String?,
        val dash: String?,
        val dasha: String?,
        val audio: List<AudioTrack>,
        val subtitles: List<SubtitleTrack>,
    ) : PlayerContent

    data class Serial(
        val title: String,
        val seasons: List<Season>,
    ) : PlayerContent

    data class Error(val message: String) : PlayerContent
}

data class Season(
    val number: Int,
    val episodes: List<Episode>,
    val blocked: Boolean = false,
)

data class Episode(
    val number: Int,
    val hls: String?,
    val dash: String?,
    val dasha: String?,
    val audio: List<AudioTrack>,
    val subtitles: List<SubtitleTrack>,
)

data class AudioTrack(
    val name: String,
    val order: Int? = null,
)

data class SubtitleTrack(
    val name: String,
    val url: String,
    val mimeType: String = "text/vtt",
)