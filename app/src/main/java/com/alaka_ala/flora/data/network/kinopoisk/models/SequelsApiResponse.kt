package com.alaka_ala.flora.data.network.kinopoisk.models

data class SequelsApiResponse(
    val filmId : Int,
    val nameRu : String,
    val nameEn : String,
    val nameOriginal : String,
    val posterUrl : String,
    val posterUrlPreview : String,
    val relationType : String
)