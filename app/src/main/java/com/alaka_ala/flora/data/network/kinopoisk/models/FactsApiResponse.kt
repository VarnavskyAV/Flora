package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class FactsApiResponse(
    @SerializedName("total")
    val total : Int,
    @SerializedName("items")
    val items : List<FactItem>
)

data class FactItem(
    @SerializedName("text")
    val text : String,
    @SerializedName("type")
    val type : String,
    @SerializedName("spoiler")
    val spoiler : Boolean
)