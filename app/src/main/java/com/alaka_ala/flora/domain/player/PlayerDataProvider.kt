package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.domain.player.models.PlayerContent

/**
 * Контракт поставщика данных. Провайдер только получает контент CDN и переводит
 * его в [PlayerContent]; идентификатор, название и настройка сети живут в [PlayerSource].
 */
interface PlayerDataProvider {
    /** Film, Serial или Error. Сырые DTO поставщика наружу не выходят. */
    suspend fun fetch(movieId: String): PlayerContent
}
