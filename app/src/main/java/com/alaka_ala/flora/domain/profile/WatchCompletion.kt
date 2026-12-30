package com.alaka_ala.flora.domain.profile

import com.alaka_ala.flora.domain.profile.model.MediaTypes

/**
 * Единое правило «просмотрено».
 *
 * Для фильма титры не обязательны: достаточно посмотреть строго больше 95%
 * длительности. Сериал отмечается только по завершению последней серии
 * плеером ([finishedByPlayer]); иначе первая же серия с 96% ошибочно закрывала
 * бы весь сериал.
 */
object WatchCompletion {
    const val THRESHOLD_PERCENT = 95
    private const val THRESHOLD = 0.95

    fun isCompleted(
        mediaType: String,
        positionMs: Long,
        durationMs: Long,
        finishedByPlayer: Boolean,
    ): Boolean {
        if (finishedByPlayer) return true
        if (MediaTypes.normalize(mediaType) != MediaTypes.MOVIE) return false
        if (durationMs <= 0L || positionMs <= 0L) return false
        return positionMs.toDouble() / durationMs.toDouble() > THRESHOLD
    }
}
