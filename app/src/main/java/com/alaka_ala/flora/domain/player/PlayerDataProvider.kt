package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.domain.player.models.PlayerContent

/**
 * Контракт поставщика. Новая площадка добавляется реализацией этого интерфейса
 * и одним значением в [PlayerSourceId], без правок UI телефона и ТВ.
 */
interface PlayerDataProvider {
    val id: PlayerSourceId

    /** Film, Serial или Error. Сырые DTO поставщика наружу не выходят. */
    suspend fun fetch(movieId: String): PlayerContent
}