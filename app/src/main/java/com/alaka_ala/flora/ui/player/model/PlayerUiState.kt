package com.alaka_ala.flora.ui.player.model

/** Состояние экрана плеера, общее для телефона и ТВ. */
data class PlayerUiState(
    val movieId: String = "0",
    val type: String = TypeContent.MOVIE.name,
    val title: String = "",

    val translations: List<String> = emptyList(),
    val seasons: List<SeasonInfo> = emptyList(),

    val translationIndex: Int = 0,
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val currentSeasonEpisodes: List<Int> = emptyList(),

    /** Имена субтитров текущей серии; пустой список — субтитров нет. */
    val subtitles: List<String> = emptyList(),
    /** Ключ выбранных субтитров (normalizeSubtitleName), null — выключены. */
    val subtitleKey: String? = null,

    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isControlsVisible: Boolean = true,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val error: String? = null,

    val openPanel: PlayerPanel = PlayerPanel.None,
    val gestureHint: String? = null,

    val resizeMode: VideoResizeMode = VideoResizeMode.Fit,
)

enum class TypeContent {
    MOVIE,
    SERIES
}
