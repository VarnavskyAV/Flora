package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class SimilarApiResponse(
    @SerializedName("total")
    val total : Int,
    @SerializedName("items")
    val items : List<SimilarItem>
)

data class SimilarItem(
    @SerializedName("filmId")
    val filmId : Int,
    @SerializedName("nameRu")
    val nameRu : String,
    @SerializedName("nameEn")
    val nameEn : String,
    @SerializedName("nameOriginal")
    val nameOriginal : String,
    @SerializedName("posterUrl")
    val posterUrl : String,
    @SerializedName("posterUrlPreview")
    val posterUrlPreview : String,
    @SerializedName("relationType")
    val relationType : String
)

