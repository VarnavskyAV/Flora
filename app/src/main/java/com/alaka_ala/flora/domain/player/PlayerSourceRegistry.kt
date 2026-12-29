package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.domain.player.source.collapse.CollapsePlayerSource
import com.alaka_ala.flora.domain.player.source.hdvb.HdvbPlayerSource

/**
 * Единый список источников приложения.
 *
 * Порядок здесь определяет порядок кнопок в плеере. Первый элемент — источник
 * по умолчанию для запуска воспроизведения из карточки фильма.
 */
object PlayerSourceRegistry {
    val all: List<PlayerSource> = listOf(
        CollapsePlayerSource,
        HdvbPlayerSource,
    )

    private val byId: Map<String, PlayerSource> = all
        .associateBy { it.id.value }
        .also { sources ->
            require(sources.size == all.size) { "Идентификаторы источников должны быть уникальными" }
            require(all.all { it.id.value.isNotBlank() && it.title.isNotBlank() }) {
                "У источника должны быть непустые id и title"
            }
        }

    val default: PlayerSource get() = all.first()

    fun find(id: PlayerSourceId): PlayerSource? = byId[id.value]

    /** Неизвестный или устаревший id из intent безопасно заменяется источником по умолчанию. */
    fun resolve(id: PlayerSourceId): PlayerSource = find(id) ?: default
}
