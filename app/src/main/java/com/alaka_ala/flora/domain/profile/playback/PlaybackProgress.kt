package com.alaka_ala.flora.domain.profile.playback

/**
 * Последняя точка просмотра фильма или сериала.
 *
 * Хранилище не зависит от конкретного поставщика: [sourceId], название озвучки,
 * номера сезона и серии — обычные данные, по которым плеер сможет восстановить
 * сессию даже после перезапуска приложения или смены источника.
 */
data class PlaybackProgress(
    val movieId: String,
    val title: String = "",
    val type: String = "MOVIE",
    val posterUrl: String? = null,
    val sourceId: String = "",
    val sourceTitle: String = "",
    val translation: String? = null,
    val translationIndex: Int = 0,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val subtitleKey: String? = null,
    val audioTrackIndex: Int? = null,
    val wasPlaying: Boolean = false,
    val isFinished: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    /** Данные, которых достаточно плееру для продолжения с этой точки. */
    fun toResume(): PlaybackResume = PlaybackResume(
        positionMs = positionMs,
        translation = translation,
        translationIndex = translationIndex,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        seasonIndex = seasonIndex,
        episodeIndex = episodeIndex,
        subtitleKey = subtitleKey,
        playWhenReady = wasPlaying,
    )
}

/**
 * Позиция запуска, которую можно передать плееру без чтения базы.
 * Поля со значениями по умолчанию позволяют описать только известную часть состояния.
 */
data class PlaybackResume(
    val positionMs: Long = 0L,
    val translation: String? = null,
    val translationIndex: Int = 0,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val subtitleKey: String? = null,
    val playWhenReady: Boolean = true,
)
