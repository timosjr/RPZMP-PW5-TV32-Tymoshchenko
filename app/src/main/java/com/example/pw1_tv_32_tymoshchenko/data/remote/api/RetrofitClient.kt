package com.example.pw1_tv_32_tymoshchenko.data.remote.api

import com.example.pw1_tv_32_tymoshchenko.auth.AuthHeaderInterceptor
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Створює та налаштовує екземпляр Retrofit із конвертером Gson, таймаутами OkHttp
 * та автоматичною підстановкою заголовка Authorization через AuthHeaderInterceptor.
 */
object RetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:8080/"

    fun createService(
        baseUrl: String = BASE_URL,
        tokenProvider: (() -> String?)? = null
    ): MicrogridApiService {
        val okHttpClientBuilder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (tokenProvider != null) {
            okHttpClientBuilder.addInterceptor(AuthHeaderInterceptor(tokenProvider))
        }

        val okHttpClient = okHttpClientBuilder.build()

        val gson = GsonBuilder()
            .setLenient()
            .create()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MicrogridApiService::class.java)
    }
}