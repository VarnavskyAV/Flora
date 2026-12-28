package com.alaka_ala.flora.data.network.cdn.collapse.common

import com.alaka_ala.flora.data.network.kinopoisk.utils.KinopoiskRetrofitClient.AuthInterceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object CollapseRetrofitClient {
    private const val BASE_URL = "https://api.bhcesh.me/"


    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor())
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()


    val api: CollapseApi by lazy {
        val cli = retrofit.create(CollapseApi::class.java)
        return@lazy cli
    }



}