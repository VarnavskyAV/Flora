package com.alaka_ala.flora.data.network.kinopoisk.models

data class FactsApiResponse(
    val total : Int,
    val items : List<FactItem>
)

data class FactItem(
    val text : String,
    val type : String,
    val spoiler : Boolean
)