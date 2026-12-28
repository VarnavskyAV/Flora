package com.alaka_ala.flora.data.network.cdn.collapse.models

data class HtmlResponse(
    val code: Int,
    val html: String,
    val message: String,
    val success: Boolean,
    val url: String
)
