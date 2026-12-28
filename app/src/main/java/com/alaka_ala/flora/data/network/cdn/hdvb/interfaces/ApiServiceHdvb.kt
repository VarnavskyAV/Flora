package com.alaka_ala.flora.data.network.cdn.hdvb.interfaces

import com.alaka_ala.flora.data.network.cdn.hdvb.models.MovieListResponse
import com.alaka_ala.flora.data.network.cdn.hdvb.models.SerialsListResponse
import com.alaka_ala.flora.data.network.cdn.hdvb.models.VideosSerialListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ApiServiceHdvb {

    // Получение списка обновления сериалов
    @GET("serials_updates.json")
    suspend fun getSerialsList(
        @Query("token") token: String,
        @Query("page") page: Int? = 1
    ): Response<SerialsListResponse>

    // Получение списка обновления фильмов
    @GET("movies_updates.json")
    suspend fun getMovieList(
        @Query("token") token: String,
        @Query("page") page: Int? = 1
    ): Response<MovieListResponse>


    // Получает список видео. Список разделен на разные озвучки, и на каждый элемент списка
    // есть информация о доступных сериях либо сезонах в одной озвучке
    @GET("videos.json")
    suspend fun getVideosSerialList(
        @Query("token") token: String,
        @Query("id_kp") movieId : String? = "1"
    ): Response<List<VideosSerialListResponse>>



}