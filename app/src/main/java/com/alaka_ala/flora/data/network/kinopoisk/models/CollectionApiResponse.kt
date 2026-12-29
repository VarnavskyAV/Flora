package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class CollectionApiResponse(
    @SerializedName("total")
    val total : Int,
    @SerializedName("totalPages")
    val totalPages : Int,
    @SerializedName("items")
    val items : List<MovieDetailsData>
)
