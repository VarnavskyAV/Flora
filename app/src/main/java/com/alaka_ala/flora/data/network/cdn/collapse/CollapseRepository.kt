package com.alaka_ala.flora.data.network.cdn.collapse

import com.alaka_ala.flora.data.network.cdn.collapse.common.CollapseApi
import com.alaka_ala.flora.data.network.cdn.collapse.common.CollapseRetrofitClient
import com.alaka_ala.flora.data.network.cdn.collapse.common.parserJsonFromHtml
import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseApiResponse
import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseResultParsingHtml

class CollapseRepository (
    api : CollapseApi = CollapseRetrofitClient.api
) {
    private val _api = api

    private fun detectTypeId(movieId : String): Boolean {
        return movieId.contains("tt") || return false
    }


    suspend fun getDataSource(movieId : String) : CollapseResultParsingHtml {
        val idIsImdb = detectTypeId(movieId)

        val responseApi: CollapseApiResponse = if (idIsImdb) {
            _api.getMovieImdb(imdb = movieId)
        } else {
            _api.getMovieKinopoisk(kinopoiskId = movieId)
        }
        val iframeUrl = responseApi.results[0].iframeUrl
        // От API всегда возвращается 1 элемент если делать запрос по ID
        return parserJsonFromHtml(iframeUrl, responseApi.results[0].type == "series" || responseApi.results[0].type == "anime-series")
    }




}