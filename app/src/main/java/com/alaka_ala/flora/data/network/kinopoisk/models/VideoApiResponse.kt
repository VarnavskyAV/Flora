package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class VideoApiResponse(
    @SerializedName("total")
    val total : Int,
    @SerializedName("items")
    val items : List<VideoItem>
)

data class VideoItem(
    @SerializedName("url")
    val url : String,
    @SerializedName("name")
    val name : String,
    @SerializedName("site")
    val site : String
)
