package com.example.pw1_tv_32_tymoshchenko.data.remote.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Інтерфейс Retrofit для взаємодії з REST API мікрогріду.
 * Заголовок Authorization може додаватися автоматично через AuthHeaderInterceptor
 * або передаватися явно для сценаріїв перевірки прав доступу (RBAC).
 */
interface MicrogridApiService {

    @GET("api/v1/microgrid/forecasts")
    suspend fun getForecasts(
        @Header("Authorization") authHeader: String? = null
    ): Response<List<MicrogridForecastDto>>

    @POST("api/v1/microgrid/forecasts")
    suspend fun createForecast(
        @Body forecast: MicrogridForecastDto,
        @Header("Authorization") authHeader: String? = null
    ): Response<MicrogridForecastDto>

    @PUT("api/v1/microgrid/forecasts/{id}")
    suspend fun updateForecast(
        @Path("id") id: Int,
        @Body forecast: MicrogridForecastDto,
        @Header("Authorization") authHeader: String? = null
    ): Response<MicrogridForecastDto>

    @DELETE("api/v1/microgrid/forecasts/{id}")
    suspend fun deleteForecast(
        @Path("id") id: Int,
        @Header("Authorization") authHeader: String? = null
    ): Response<Unit>
}