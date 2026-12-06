package com.alaka_ala.flora.data.network.kinopoisk.interfaces

import com.alaka_ala.flora.data.network.kinopoisk.models.CollectionApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.FactsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.ImageApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.data.network.kinopoisk.models.SearchResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.utils.CollectionType
import com.alaka_ala.flora.data.network.kinopoisk.utils.ImagesType
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface KinopoiskApi {


    @GET("v2.2/films/{kinopoiskId}")
    suspend fun getMovieDetails(
        @Path("kinopoiskId") kinopoiskId: String
    ): MovieDetailsData


    @GET("v2.1/films/search-by-keyword")
    suspend fun searchByKeyword(
        @Query("keyword") keyword: String,
        @Query("page") page: Int? = 1
    ): SearchResponse


    @GET("v2.2/films/collections")
    suspend fun getCollections(
        @Query("type") typeCollection: String = CollectionType.TOP_POPULAR_ALL.name,
        @Query("page") page: Int? = 1
    ): CollectionApiResponse


    @GET("v2.2/films/{kinopoiskId}/similar")
    suspend fun getSimilar(
        @Path("kinopoiskId") kinopoiskId : String
    ): SimilarApiResponse


    @GET("v2.2/films/{kinopoiskId}/images")
    suspend fun getImages(
        @Path("kinopoiskId") kinopoiskId : String,
        @Query("page") page: Int? = 1,
        @Query("type") type: String = ImagesType.POSTER.name
    ) : ImageApiResponse


    @GET("v2.1/films/{kinopoiskId}/sequels_and_prequels")
    suspend fun getSequelsAndPrequels(
        @Path("kinopoiskId") kinopoiskId : String
    ) : List<SequelsApiResponse>


    @GET("v2.2/films/{kinopoiskId}/facts")
    suspend fun getFacts(
        @Path("kinopoiskId") kinopoiskId : String
    ) : FactsApiResponse


}