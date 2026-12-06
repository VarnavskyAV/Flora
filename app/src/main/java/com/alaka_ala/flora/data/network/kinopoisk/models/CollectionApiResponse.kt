package com.alaka_ala.flora.data.network.kinopoisk.models

data class CollectionApiResponse(
    val total : Int,
    val totalPages : Int,
    val items : List<MovieDetailsData>
)
