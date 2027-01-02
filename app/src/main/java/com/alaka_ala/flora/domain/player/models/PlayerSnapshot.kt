package com.alaka_ala.flora.domain.player.models

import androidx.annotation.StringRes
import androidx.media3.common.MediaItem

/** Снимок каталога, который рисуют и телефон, и ТВ. */
data class PlayerSnapshot(
    val title: String = "",
    val isSeries: Boolean = false,
    val translations: List<String> = emptyList(),
    val translationIndex: Int = 0,
    val seasons: List<SeasonEntry> = emptyList(),
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val subtitles: List<String> = emptyList(),
    val audioTrackIndex: Int? = null,
    @StringRes val errorRes: Int? = null,
) {
    val episodeNumbers: List<Int>
        get() = seasons.getOrNull(seasonIndex)?.episodeNumbers.orEmpty()
}

data class SeasonEntry(
    val number: Int,
    val episodeNumbers: List<Int>,
)

/** Что сделать с плеером после смены озвучки, сезона или серии. */
data class PlaybackRequest(
    val snapshot: PlayerSnapshot,
    val items: List<MediaItem>,
    val startIndex: Int,
    /** false — плейлист тот же, достаточно перемотать или сменить дорожку. */
    val playlistChanged: Boolean,
)
