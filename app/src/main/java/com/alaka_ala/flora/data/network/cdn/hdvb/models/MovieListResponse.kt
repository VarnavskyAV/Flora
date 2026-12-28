package com.alaka_ala.flora.data.network.cdn.hdvb.models

data class MovieListResponse(
    val count : Int? = null,
    val prev_page : String? = null,
    val next_page : String? = null,
    val items: List<MovieItem>? = null
)

data class MovieItem(
    val title_ru : String? = null,
    val title_en : String? = null,
    val year : Int? = null,
    val kinopoisk_id : Int? = null,
    val iframe_url : String? = null,
    val added_date : String? = null,
    val translator : String? = null,
    val translator_id : Int? = null,
    val quality : String? = null,
    val poster: String? = null

) {



    // Создаем вычисляемое свойство
    val smallPoster: String?
        get() {
            // есть ID - генерируем ссылку
            return kinopoisk_id?.let {
                "https://st.kinopoisk.ru/images/film/$it.jpg"
            }
        }

    val bigPoster: String?
        get() {
            // Если poster пришел с сервера - берем его
            if (!poster.isNullOrBlank()) return poster

            // Если нет, но есть ID - генерируем ссылку
            return kinopoisk_id?.let {
                "http://st.kinopoisk.ru/images/film_big/$it.jpg"
            }
        }
}

