package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class FilteredFilmsResponse(
    @SerializedName("total") val total: Int = 0,
    @SerializedName("totalPages") val totalPages: Int = 0,
    @SerializedName("items") val items: List<FilteredFilmItem> = emptyList()
)

data class FilteredFilmItem(
    @SerializedName("kinopoiskId") val kinopoiskId: Int? = null,
    @SerializedName("imdbId") val imdbId: String? = null,
    @SerializedName("nameRu") val nameRu: String? = null,
    @SerializedName("nameEn") val nameEn: String? = null,
    @SerializedName("nameOriginal") val nameOriginal: String? = null,
    @SerializedName("countries") val countries: List<CountryDto> = emptyList(),
    @SerializedName("genres") val genres: List<GenreDto> = emptyList(),
    @SerializedName("ratingKinopoisk") val ratingKinopoisk: Double? = null,
    @SerializedName("ratingImdb") val ratingImdb: Double? = null,
    @SerializedName("year") val year: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("posterUrlPreview") val posterUrlPreview: String? = null
)

data class CountryDto(
    @SerializedName("country") val country: String? = null
)

data class GenreDto(
    @SerializedName("genre") val genre: String? = null
)