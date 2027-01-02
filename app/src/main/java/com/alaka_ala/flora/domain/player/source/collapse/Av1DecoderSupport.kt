package com.alaka_ala.flora.domain.player.source.collapse

import android.media.MediaCodecList

/**
 * Проверяет наличие любого системного AV1-декодера (аппаратного или
 * программного). Свой декодер приложение не добавляет: если платформа
 * не умеет video/av01, пользователь получает понятную ошибку источника.
 */
internal object Av1DecoderSupport {
    private const val AV1_MIME = "video/av01"

    fun isAvailable(): Boolean {
        val codecs = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        }.getOrNull() ?: return false
        return codecs.any { codec ->
            if (codec.isEncoder) {
                false
            } else {
                runCatching { codec.getCapabilitiesForType(AV1_MIME) }.isSuccess
            }
        }
    }
}
