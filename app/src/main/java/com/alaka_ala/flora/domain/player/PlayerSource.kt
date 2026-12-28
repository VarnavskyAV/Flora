package com.alaka_ala.flora.domain.player

import com.alaka_ala.flora.domain.player.source.collapse.CollapsePlayerDataProvider
import com.alaka_ala.flora.domain.player.source.hdvb.HdvbPlayerDataProvider

/** Идентификатор поставщика. Новый CDN — новое значение и одна реализация [PlayerDataProvider]. */
enum class PlayerSourceId {
    COLLAPSE,
    HDVB,
}

object PlayerSources {
    fun create(id: PlayerSourceId): PlayerDataProvider = when (id) {
        PlayerSourceId.COLLAPSE -> CollapsePlayerDataProvider()
        PlayerSourceId.HDVB -> HdvbPlayerDataProvider()
    }
}
