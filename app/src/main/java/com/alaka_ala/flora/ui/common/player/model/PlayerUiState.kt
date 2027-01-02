package com.alaka_ala.flora.ui.common.player.model

import com.alaka_ala.flora.domain.player.models.VideoQualityOption

/** Состояние экрана плеера, общее для телефона и ТВ. */
data class PlayerUiState(
    val movieId: String = "0",
    val type: String = TypeContent.MOVIE.name,
    val title: String = "",

    /** Поставщики контента из реестра; порядок задаёт порядок кнопок в панели. */
    val sources: List<PlayerSourceOption> = emptyList(),
    val sourceId: String = "",
    /** Какой источник сейчас проверяется перед переключением; null — переключения нет. */
    val pendingSourceId: String? = null,
    /** Ошибка последней попытки смены источника. Текущее видео при этом не остановлено. */
    val sourceError: String? = null,
    val isLoadingContent: Boolean = false,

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
    /**
     * Увеличивается при каждом действии пользователя (пульт, кнопки, перемотка).
     * Таймер автоскрытия контролов перезапускается при изменении этого счётчика.
     */
    val userActivityVersion: Long = 0L,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val error: String? = null,

    val openPanel: PlayerPanel = PlayerPanel.None,
    val gestureHint: String? = null,

    val resizeMode: VideoResizeMode = VideoResizeMode.Fit,

    /** Видео-треки текущего ролика; для источников без ручного качества могут не показываться. */
    val videoQualities: List<VideoQualityOption> = emptyList(),
    /** id выбранного видео-трека; null — автоматический выбор. */
    val selectedVideoQualityId: String? = null,
)

data class PlayerSourceOption(
    val id: String,
    val title: String,
    val supportsManualVideoQuality: Boolean = false,
)

enum class TypeContent {
    MOVIE,
    SERIES
}
