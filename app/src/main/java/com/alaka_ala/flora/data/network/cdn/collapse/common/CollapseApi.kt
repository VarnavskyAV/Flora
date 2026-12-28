package com.alaka_ala.flora.data.network.cdn.collapse.common

import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseApiResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**У CollapseApi нет защиты по всей видимости, по этому их можно кэшировать и сохранять на длительное время.
 * Ответы можно кэшировать, включая парсинг html страницы, так как токены не имеют срока годности, и можно переиспользовать их.*/
interface CollapseApi {

    @GET("list")
    suspend fun getMovieKinopoisk(
        @Query("token") token: String? = "4c250f7ac0a8c8a658c789186b9a58a5",
        @Query("kinopoisk_id") kinopoiskId: String
    ): CollapseApiResponse

    @GET("list")
    suspend fun getMovieImdb(
        @Query("token") token: String? = "4c250f7ac0a8c8a658c789186b9a58a5",
        @Query("imdb_id") imdb: String
    ): CollapseApiResponse
}