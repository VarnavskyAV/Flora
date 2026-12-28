package com.alaka_ala.flora.data.network.cdn.hdvb.models

data class VideosSerialListResponse(
    val title_ru: String? = null,
    val title_en: String? = null,
    val year: Int? = null,
    val kinopoisk_id: Int,
    val translator: String? = null,
    val token: String? = null,
    val type: String? = null,
    val iframe_url: String? = null,
    val added_date: String? = null,
    val update_date: String? = null,
    val translator_id: Int? = null,
    val quality: String? = null,
    val poster: String? = null,
    val serial_episodes: List<Episode>? = null
) {
    // Создаем вычисляемое свойство
    val actualPosterUrl: String?
        get() {
            // Если poster пришел с сервера - берем его
            if (!poster.isNullOrBlank()) return poster

            // Если нет, но есть ID - генерируем ссылку
            return kinopoisk_id?.let {
                "https://kinopoiskapiunofficial.tech/images/posters/kp/$it.jpg"
            }
        }

    val smallPoster: String?
        get() {
            return kinopoisk_id?.let {
                "https://st.kinopoisk.ru/images/film/$it.jpg"
            }
        }

}

data class Episode(
    val season_number: Int? = null,
    val episodes_count: Int? = null,
    val episodes: List<Int>? = null
)
