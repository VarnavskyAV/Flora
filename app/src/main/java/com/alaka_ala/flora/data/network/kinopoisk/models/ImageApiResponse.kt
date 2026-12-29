package com.alaka_ala.flora.data.network.kinopoisk.models

import com.google.gson.annotations.SerializedName

data class ImageApiResponse(
    @SerializedName("total")
    val total: Int,
    @SerializedName("totalPages")
    val totalPages: Int,
    @SerializedName("items")
    val items: List<ImageItems>
)

data class ImageItems(
    @SerializedName("imageUrl")
    val imageUrl : String,
    @SerializedName("previewUrl")
    val previewUrl : String
)