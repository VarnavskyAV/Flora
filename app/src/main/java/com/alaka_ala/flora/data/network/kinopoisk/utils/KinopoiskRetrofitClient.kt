package com.alaka_ala.flora.data.network.kinopoisk.utils

import com.alaka_ala.flora.data.network.kinopoisk.interfaces.KinopoiskApi
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import kotlin.jvm.java

object KinopoiskRetrofitClient {
    private const val BASE_URL = "https://kinopoiskapiunofficial.tech/api/"
    var kinopoiskApiKey: String = "";

    // Функция для получения API ключа
    private fun getInternalApiKey(): String {
        // Фальшивые данные (отвлекающие манипуляции)
        val fPart1 = "zzz"
        val fCounter = 42

        // Алфавит для преобразования (цифры + буквы)
        val alphabet = "0123456789abcdef".toCharArray()

        // Индексы в алфавите для настоящего токена (920aaf6a-9f64-46f7-bda7-209fb1069440)
        // Токен разбит на 5 частей, каждая часть закодирована индексами
        val encodedParts = arrayOf(
            intArrayOf(9, 2, 0, 10, 10, 15, 6, 10),           // 920aaf6a
            intArrayOf(9, 15, 6, 4),                           // 9f64
            intArrayOf(4, 6, 15, 7),                           // 46f7
            intArrayOf(11, 13, 10, 7),                         // bda7
            intArrayOf(2, 0, 9, 15, 11, 1, 0, 6, 9, 4, 4, 0)  // 209fb1069440
        )

        val result = StringBuilder()

        for (i in encodedParts.indices) {
            for (idx in encodedParts[i]) {
                result.append(alphabet[idx])
            }
            if (i < encodedParts.size - 1) {
                result.append('-')
            }
        }

        // Фальшивая операция (ничего не меняет, но сбивает с толку)
        var fResult = result.toString()
        fResult = fResult.replace(fPart1, "")

        return fResult
    }


    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    class AuthInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val originalRequest = chain.request()

            // Получаем токен
            val token = getInternalApiKey()

            // Добавляем заголовок к запросу
            val newRequest = originalRequest.newBuilder()
                .header("X-API-KEY", token)
                .addHeader("Content-Type", "application/json")
                .method(originalRequest.method, originalRequest.body)
                .build()

            return chain.proceed(newRequest)
        }
    }


    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .addInterceptor(AuthInterceptor())
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()


    val api: KinopoiskApi by lazy {
        kinopoiskApiKey = getInternalApiKey()
        val retroClient = retrofit.create(KinopoiskApi::class.java)
        return@lazy retroClient
    }

}