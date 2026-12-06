package com.alaka_ala.flora.data.network.kinopoisk.models

data class ImageApiResponse(
    val total: Int,
    val totalPages: Int,
    val items: List<ImageItems>
)

data class ImageItems(
    val imageUrl : String,
    val previewUrl : String
)