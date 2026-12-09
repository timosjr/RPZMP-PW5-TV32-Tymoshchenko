package com.example.pw1_tv_32_tymoshchenko.data.remote

import com.example.pw1_tv_32_tymoshchenko.auth.AccessForbiddenException
import com.example.pw1_tv_32_tymoshchenko.data.remote.api.MicrogridApiService
import com.example.pw1_tv_32_tymoshchenko.data.remote.api.MicrogridForecastDto
import com.example.pw1_tv_32_tymoshchenko.data.remote.api.RetrofitClient
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * Результат мережевого запиту із зазначенням фактичної кількості виконаних спроб (retry).
 */
data class RemoteFetchOutcome<T>(
    val data: T,
    val attemptsUsed: Int
)

/**
 * Віддалене джерело даних (Remote Data Source) на базі Retrofit та Gson.
 * Виконує запити асинхронно на Dispatchers.IO, підтримує імітацію HTTP-помилок
 * та повторні спроби (retry) при тимчасових збоях з'єднання або серверних помилках 5xx.
 */
class RemoteMicrogridDataSource(
    private val apiService: MicrogridApiService = RetrofitClient.createService(),
    private val maxRetries: Int = 2,
    private val retryDelayMs: Long = 350L
) {

    suspend fun fetchAllWithRetry(
        authHeader: String? = null,
        simulateErrorCode: Int? = null,
        simulateTransientFailuresBeforeSuccess: Int = 0
    ): Result<RemoteFetchOutcome<List<MicrogridForecastItem>>> =
        withContext(Dispatchers.IO) {
            var simulatedTransientLeft = simulateTransientFailuresBeforeSuccess

            executeWithRetryDetailed { attemptNumber ->
                if (simulateErrorCode != null) {
                    if (simulateErrorCode in 500..599 && simulatedTransientLeft > 0) {
                        simulatedTransientLeft--
                        return@executeWithRetryDetailed Result.failure(
                            mapHttpResponseError(simulateErrorCode, "Тимчасовий збій сервера")
                        )
                    }
                    return@executeWithRetryDetailed Result.failure(
                        mapHttpResponseError(simulateErrorCode, "Імітована помилка сервера")
                    )
                }

                if (simulatedTransientLeft > 0) {
                    simulatedTransientLeft--
                    return@executeWithRetryDetailed Result.failure(
                        IOException("Тимчасова помилка сервера (HTTP 503)")
                    )
                }

                val response = apiService.getForecasts(authHeader)
                if (response.isSuccessful) {
                    val mapped = response.body().orEmpty().map { it.toDomain() }
                    Result.success(mapped)
                } else {
                    Result.failure(mapHttpResponseError(response.code(), response.message()))
                }
            }
        }

    suspend fun fetchAll(authHeader: String? = null): Result<List<MicrogridForecastItem>> =
        fetchAllWithRetry(authHeader = authHeader).map { it.data }

    suspend fun addForecast(
        item: MicrogridForecastItem,
        authHeader: String? = null
    ): Result<MicrogridForecastItem> =
        withContext(Dispatchers.IO) {
            executeWithRetrySimple {
                val dto = MicrogridForecastDto.fromDomain(item)
                val response = apiService.createForecast(dto, authHeader)
                if (response.isSuccessful) {
                    Result.success(response.body()?.toDomain() ?: item)
                } else {
                    Result.failure(mapHttpResponseError(response.code(), response.message()))
                }
            }
        }

    suspend fun updateForecast(
        id: Int,
        item: MicrogridForecastItem,
        authHeader: String? = null
    ): Result<MicrogridForecastItem> =
        withContext(Dispatchers.IO) {
            executeWithRetrySimple {
                val dto = MicrogridForecastDto.fromDomain(item)
                val response = apiService.updateForecast(id, dto, authHeader)
                if (response.isSuccessful) {
                    Result.success(response.body()?.toDomain() ?: item)
                } else {
                    Result.failure(mapHttpResponseError(response.code(), response.message()))
                }
            }
        }

    suspend fun deleteForecast(
        id: Int,
        authHeader: String? = null
    ): Result<Boolean> =
        withContext(Dispatchers.IO) {
            executeWithRetrySimple {
                val response = apiService.deleteForecast(id, authHeader)
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    Result.failure(mapHttpResponseError(response.code(), response.message()))
                }
            }
        }

    private suspend fun <T> executeWithRetryDetailed(
        block: suspend (attemptNumber: Int) -> Result<T>
    ): Result<RemoteFetchOutcome<T>> {
        var attempt = 0
        var lastThrowable: Throwable? = null

        while (attempt <= maxRetries) {
            val currentAttempt = attempt + 1
            try {
                val result = block(currentAttempt)
                if (result.isSuccess) {
                    val value = result.getOrThrow()
                    return Result.success(RemoteFetchOutcome(data = value, attemptsUsed = currentAttempt))
                }
                val error = result.exceptionOrNull()
                if (!isRetryable(error) || attempt == maxRetries) {
                    return Result.failure(
                        error ?: IOException("Помилка виконання мережевого запиту")
                    )
                }
                lastThrowable = error
            } catch (e: Exception) {
                if (!isRetryable(e) || attempt == maxRetries) {
                    return Result.failure(IOException(mapErrorMessage(e), e))
                }
                lastThrowable = e
            }

            attempt++
            delay(retryDelayMs * attempt)
        }

        return Result.failure(IOException(mapErrorMessage(lastThrowable), lastThrowable))
    }

    private suspend fun <T> executeWithRetrySimple(block: suspend () -> Result<T>): Result<T> =
        executeWithRetryDetailed { _ -> block() }.map { it.data }

    private fun isRetryable(throwable: Throwable?): Boolean {
        if (throwable == null) return false
        if (throwable is AccessForbiddenException) return false
        if (throwable is IOException) {
            val msg = throwable.message.orEmpty()
            return !msg.contains("HTTP 400") &&
                    !msg.contains("HTTP 401") &&
                    !msg.contains("HTTP 403") &&
                    !msg.contains("HTTP 404")
        }
        if (throwable is HttpException) return throwable.code() in 500..599 || throwable.code() == 429
        val message = throwable.message.orEmpty()
        return message.contains("HTTP 5") || message.contains("Тимчасова помилка сервера")
    }

    private fun mapHttpResponseError(code: Int, message: String?): Throwable {
        val detail = message?.takeIf { it.isNotBlank() } ?: "помилка відповіді сервера"
        return when (code) {
            403 -> AccessForbiddenException("403 Forbidden: недостатньо прав доступу ($detail)")
            else -> IOException(formatHttpError(code, detail))
        }
    }

    private fun formatHttpError(code: Int, message: String?): String {
        val detail = message?.takeIf { it.isNotBlank() } ?: "помилка відповіді сервера"
        return when (code) {
            400 -> "HTTP 400: Некоректний запит ($detail)"
            401 -> "HTTP 401: Помилка автентифікації ($detail)"
            403 -> "HTTP 403: Доступ заборонено ($detail)"
            404 -> "HTTP 404: Ресурс не знайдено ($detail)"
            in 500..599 -> "HTTP $code: Тимчасова помилка сервера ($detail)"
            else -> "HTTP $code: Помилка відповіді сервера ($detail)"
        }
    }

    private fun mapErrorMessage(throwable: Throwable?): String {
        return when (throwable) {
            null -> "Невідома помилка мережі"
            is AccessForbiddenException -> throwable.message ?: "403 Forbidden"
            is IOException -> throwable.message?.takeIf { it.isNotBlank() }
                ?: "Відсутнє з'єднання з сервером або перевищено час очікування"
            is HttpException -> formatHttpError(throwable.code(), throwable.message())
            else -> throwable.message ?: "Помилка обробки даних API"
        }
    }
}