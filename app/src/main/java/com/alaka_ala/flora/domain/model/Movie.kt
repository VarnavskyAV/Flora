package com.alaka_ala.flora.domain.model

data class Movie(
    val kinopoiskId: Int,
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val posterUrl: String?,
    val coverUrl: String?,
    val ratingKinopoisk: Double?,
    val ratingImdb: Double?,
    val description: String?,
    val shortDescription: String?,
    val genres: List<String>,
    val countries: List<String>,
    val filmLength: Int?,
    val isSerial: Boolean,
    val type: String?,
    val slogan: String?,
    val ageLimits: String?,
    val availableStreams: List<StreamSource> = emptyList()
)