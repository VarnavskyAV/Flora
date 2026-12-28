package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.domain.player.models.PlayerContent


/**
 * Абстракция источника данных для плеера.
 * Реализации: Collapse, HDVB, Kinopoisk и т.д.
 */
interface PlayerDataProvider {
    /**
     * Загружает структуру контента по movieId.
     * @return PlayerContent.Film или PlayerContent.Serial или PlayerContent.Error
     */
    suspend fun fetch(movieId: String): PlayerContent
}