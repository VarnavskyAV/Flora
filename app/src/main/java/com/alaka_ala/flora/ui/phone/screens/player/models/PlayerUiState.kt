package com.alaka_ala.flora.ui.phone.screens.player.models

import com.alaka_ala.flora.ui.phone.screens.player.PlayerPanel
import com.alaka_ala.flora.ui.phone.screens.player.VideoResizeMode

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

    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isControlsVisible: Boolean = true,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val error: String? = null,

    val openPanel: PlayerPanel = PlayerPanel.None,
    val gestureHint: String? = null,

    val resizeMode: VideoResizeMode = VideoResizeMode.Fit
) {
    constructor(
        title: String,
        translations: List<String>,
        seasons: List<SeasonInfo>,
        seasonIndex: Int,
        episodeIndex: Int,
        translationIndex: Int,
        currentSeasonEpisodes: List<Int>,
        error: Nothing?
    ) : this()

    constructor(
        translationIndex: Int,
        seasons: List<SeasonInfo>,
        seasonIndex: Int,
        episodeIndex: Int,
        currentSeasonEpisodes: List<Int>
    ) : this()
}

enum class TypeContent {
    MOVIE,
    SERIES
}
