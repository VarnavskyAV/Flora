package com.alaka_ala.flora.data.network.kinopoisk.models

data class SearchResponse(
    val keyword : String ? = "",
    val pagesCount : Int ? = 0,
    val searchFilmsCountResult : Int ? = 0,
    val films : List<SearchResponseMovieItem> ? = emptyList()
)

data class SearchResponseMovieItem(
    val filmId : Int ? = 0,
    val nameRu : String ? = "",
    val nameEn : String ? = "",
    val type : String ? = "",
    val year : Int ? = 0,
    val description : String ? = "",
    val filmLength : String ? = "",
    val posterUrl : String ? = "",
    val posterUrlPreview : String ? = ""
)

