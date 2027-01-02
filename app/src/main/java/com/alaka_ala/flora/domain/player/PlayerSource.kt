package com.alaka_ala.flora.domain.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource

/**
 * Стабильный идентификатор источника. Он хранится в intent и в состоянии UI,
 * поэтому значение нужно менять только при отказе от совместимости.
 */
@JvmInline
value class PlayerSourceId(val value: String) {
    override fun toString(): String = value
}

/**
 * Описание источника контента — единственное, что знают плеер и UI о конкретном CDN.
 *
 * Чтобы добавить источник, реализуй [PlayerDataProvider] и этот интерфейс,
 * затем добавь объект в [PlayerSourceRegistry.all]. Экраны телефона и ТВ
 * менять не нужно: список источников в панели строится из реестра.
 */
interface PlayerSource {
    val id: PlayerSourceId

    /** Название для выбора источника в плеере. */
    val title: String

    /**
     * Создаёт провайдера каталога. Вызывается при каждом новом сеансе.
     * Контекст нужен источникам, у которых есть собственные пользовательские настройки.
     */
    fun createDataProvider(context: Context): PlayerDataProvider

    /** Доступен ли в плеере ручной выбор качества видео для этого источника. */
    val supportsManualVideoQuality: Boolean get() = false

    /**
     * Сетевой слой для ExoPlayer: заголовки, cookies, резолвинг ссылок и т. п.
     * Для обычного HTTP достаточно [PlayerEngine.defaultUpstream].
     */
    @OptIn(UnstableApi::class)
    fun createUpstreamFactory(context: Context): DataSource.Factory
}
