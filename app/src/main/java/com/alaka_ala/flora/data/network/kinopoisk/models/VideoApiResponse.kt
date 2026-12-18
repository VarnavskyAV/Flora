package com.alaka_ala.flora.data.network.kinopoisk.models

data class VideoApiResponse(
    val total : Int,
    val items : List<VideoItem>
)

data class VideoItem(
    val url : String,
    val name : String,
    val site : String
)
