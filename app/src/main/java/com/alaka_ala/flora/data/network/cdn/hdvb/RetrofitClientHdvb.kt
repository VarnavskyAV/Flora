package com.alaka_ala.flora.data.network.cdn.hdvb

import com.alaka_ala.flora.data.network.cdn.hdvb.interfaces.ApiServiceHdvb
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.HdvbParser
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClientHdvb {

    private const val BASE_URL = "https://apivb.com/api/"
    const val TOKEN = "b9ae5f8c4832244060916af4aa9d1939"

    val parser: HdvbParser by lazy { HdvbParser(TOKEN) }


    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val apiServiceHdvb: ApiServiceHdvb by lazy {
        retrofit.create(ApiServiceHdvb::class.java)
    }


}