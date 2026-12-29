package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class SearchResponse(
    @SerializedName("keyword")
    val keyword : String ? = "",
    @SerializedName("pagesCount")
    val pagesCount : Int ? = 0,
    @SerializedName("searchFilmsCountResult")
    val searchFilmsCountResult : Int ? = 0,
    @SerializedName("films")
    val films : List<SearchResponseMovieItem> ? = emptyList()
)

data class SearchResponseMovieItem(
    @SerializedName("filmId")
    val filmId : Int ? = 0,
    @SerializedName("nameRu")
    val nameRu : String ? = "",
    @SerializedName("nameEn")
    val nameEn : String ? = "",
    @SerializedName("type")
    val type : String ? = "",
    @SerializedName("year")
    val year : Int ? = 0,
    @SerializedName("description")
    val description : String ? = "",
    @SerializedName("filmLength")
    val filmLength : String ? = "",
    @SerializedName("posterUrl")
    val posterUrl : String ? = "",
    @SerializedName("posterUrlPreview")
    val posterUrlPreview : String ? = ""
)

