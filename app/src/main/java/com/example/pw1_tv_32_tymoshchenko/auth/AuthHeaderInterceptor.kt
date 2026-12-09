package com.example.pw1_tv_32_tymoshchenko.auth

import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp Interceptor для автоматичної підстановки Bearer-токена у заголовки запитів (ПЗ №11).
 *
 * Архітектурне рішення:
 * - Перехоплює вихідний HTTP-запит до його відправлення через Retrofit/OkHttp.
 * - Якщо токен існує і не порожній, додає заголовок `Authorization: Bearer <token>` в одному місці,
 *   уникаючи дублювання логіки авторизації в кожному методі API-клієнта.
 * - Якщо токен відсутній або пошкоджений, запит іде без валідного заголовка, і захищений
 *   ендпоінт/сервер повертає відповідну помилку доступу (401 / прострочений або некоректний токен).
 */
class AuthHeaderInterceptor(
    private val tokenProvider: () -> String?
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = tokenProvider()

        val requestWithHeader = if (!token.isNullOrBlank()) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }
        return chain.proceed(requestWithHeader)
    }
}