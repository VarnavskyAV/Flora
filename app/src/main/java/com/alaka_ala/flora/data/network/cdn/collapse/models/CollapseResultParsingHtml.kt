package com.alaka_ala.flora.data.network.cdn.collapse.models


// Данный класс это результат парсинга html страницы с сайта collapse, не путать с похожим классом HtmlResponse
data class CollapseResultParsingHtml(
    val dash : String,
    val dasha: String,
    val hls : String,
    val audio : AudioObjectItem,
    val cc : List<SubtitleObjectItem>,

    // Поля свойственные для сериала
    val id : Int,
    val seasons : List<SeasonObjectItem>?,

    // Случайное имя и значение параметра, который JS-плеер страницы
    // добавляет к URL потоков. Нужен, чтобы запрос совпадал со штатным плеером.
    val tokenName: String? = null,
    val tokenValue: String? = null,
)


data class AudioObjectItem(
    val names: List<String>,
    val order: List<Int>
)

data class SubtitleObjectItem (
    val url : String,
    val name : String
)

data class SeasonObjectItem (
    val season : Int,
    val blocked : Boolean,
    val episodes : List<EpisodeObjectItem>
)

data class EpisodeObjectItem (
    val episode : Int,
    val id : String,
    val videoKey : String,
    val dash : String,
    val dasha : String,
    val hls : String,
    val audio : AudioObjectItem,
    val cc : List<SubtitleObjectItem>
)
