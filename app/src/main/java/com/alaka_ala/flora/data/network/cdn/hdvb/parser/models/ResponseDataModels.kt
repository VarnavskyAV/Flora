package com.alaka_ala.flora.data.network.cdn.hdvb.parser.models

import androidx.annotation.StringRes
import com.google.gson.annotations.SerializedName

data class HDVBVideoInfo(
    @SerializedName("title_ru") val titleRu: String?,
    @SerializedName("iframe_url") val iframeUrl: String?,
    val type: String?, // "movie" или "serial"
    val translator: String?,
    val poster: String?
)

data class PlayerConfig(
    val key: String?,
    val file: String?,
    val href: String?,
    val cuid: String?
)

data class SeasonData(
    val title: String?,
    val episodes: List<EpisodeData>?
)

data class EpisodeData(
    val title: String?,
    val translations: List<TranslationData>?
)

data class TranslationData(
    val title: String?,
    val fileToken: String?, // Это "file" из JSON, который потом превращается в ссылку
    val quality: String = "AUTO"
)

// Общий результат работы балансера
sealed class HdvbResult {
    data class Film(val url: String, val info: HDVBVideoInfo) : HdvbResult()
    data class Serial(val seasons: List<SeasonData>, val info: HDVBVideoInfo) : HdvbResult()
    data class Error(@StringRes val messageRes: Int) : HdvbResult()
}
