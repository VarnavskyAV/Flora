package com.alaka_ala.flora.data.network.cdn.hdvb.models

import com.google.gson.annotations.SerializedName

data class SerialsListResponse(
    val count : Int? = null,
    @SerializedName("prev_page")
    val prevPage : String? = null,
    @SerializedName("next_page")
    val nextPage : String? = null,
    val items: List<SerialItem>? = null
    )

data class SerialItem(
    @SerializedName("title_ru")
    val titleRu: String? = null,
    @SerializedName("title_en")
    val titleEn: String? = null,
    val year: Int? = null,
    @SerializedName("kinopoisk_id")
    val kinopoiskId: Int? = null,
    @SerializedName("iframe_url")
    val iframeUrl: String? = null,
    @SerializedName("added_date")
    val addedDate: String? = null,
    val translator: String? = null,
    @SerializedName("translator_id")
    val translatorId: Int? = null,
    val quality: String? = null,
    val poster: String? = null,
    @SerializedName("serial_episodes")
    val serialEpisodes: List<SeasonInfo>? = null
){
    // Создаем вычисляемое свойство
    val smallPoster: String?
        get() {
            return kinopoiskId?.let {
                "https://st.kinopoisk.ru/images/film/$it.jpg"
            }
        }

    val bigPoster: String?
        get() {
            // Если poster пришел с сервера - берем его
            if (!poster.isNullOrBlank()) return poster

            // Если нет, но есть ID - генерируем ссылку
            return kinopoiskId?.let {
                "http://st.kinopoisk.ru/images/film_big/$it.jpg"
            }
        }
}


// Информация о сезонах
data class SeasonInfo(
    @SerializedName("season_number")
    val seasonNumber: Int? = null,
    @SerializedName("episodes_count")
    val episodesCount: Int? = null,
    val episodes: List<Int>? = null
)


