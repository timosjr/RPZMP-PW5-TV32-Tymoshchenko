package com.example.pw1_tv_32_tymoshchenko.error

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.pw1_tv_32_tymoshchenko.auth.AccessForbiddenException
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Структурований опис помилки мережевого запиту чи операції мікрогріду.
 */
data class MicrogridErrorInfo(
    val codeLabel: String,
    val userMessage: String,
    val logLine: String,
    val isRetryable: Boolean
)

/**
 * Централізований обробник помилок (ПЗ №12, просунутий рівень):
 * - перевіряє наявність активного інтернет-з'єднання перед запитом;
 * - класифікує мережеві збої, некоректні відповіді сервера / JSON та HTTP-коди;
 * - формує зрозумілі повідомлення для UI;
 * - записує помилки в Logcat та у файл у внутрішньому сховищі застосунку.
 */
class MicrogridErrorHandler(
    private val appContext: Context? = null
) {
    private val logFile: File? by lazy {
        appContext?.let { ctx ->
            val dir = File(ctx.filesDir, "error_logs").apply {
                if (!exists()) mkdirs()
            }
            File(dir, "microgrid_errors.log")
        }
    }

    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val fullDateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    /**
     * Перевіряє наявність активного мережевого підключення з доступом до інтернету
     * перед виконанням мережевого запиту.
     */
    fun hasActiveInternetConnection(): Boolean {
        val ctx = appContext ?: return true
        val connectivityManager =
            ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun handle(
        throwable: Throwable?,
        contextTag: String = "MicrogridRequest",
        simulatedHttpCode: Int? = null
    ): MicrogridErrorInfo {
        val nowTime = timeFormatter.format(Date())
        val nowFull = fullDateFormatter.format(Date())

        val info = when {
            simulatedHttpCode == 404 -> MicrogridErrorInfo(
                codeLabel = "HTTP 404",
                userMessage = "HTTP 404: Прогноз або ресурс мікрогріду не знайдено",
                logLine = "[$nowTime] HTTP 404: Прогноз або ресурс мікрогріду не знайдено",
                isRetryable = false
            )
            simulatedHttpCode == 500 -> MicrogridErrorInfo(
                codeLabel = "HTTP 500",
                userMessage = "HTTP 500: Внутрішня помилка сервера телеметрії, спробуйте пізніше",
                logLine = "[$nowTime] HTTP 500: Внутрішня помилка сервера телеметрії",
                isRetryable = true
            )
            simulatedHttpCode == 503 -> MicrogridErrorInfo(
                codeLabel = "HTTP 503",
                userMessage = "HTTP 503: Сервіс телеметрії тимчасово перевантажений",
                logLine = "[$nowTime] HTTP 503: Сервіс телеметрії тимчасово перевантажений",
                isRetryable = true
            )
            throwable is AccessForbiddenException -> MicrogridErrorInfo(
                codeLabel = "HTTP 403",
                userMessage = "HTTP 403: Недостатньо прав доступу для виконання операції",
                logLine = "[$nowTime] HTTP 403: Доступ заборонено (${throwable.message.orEmpty()})",
                isRetryable = false
            )
            throwable is UnknownHostException -> MicrogridErrorInfo(
                codeLabel = "NO_INTERNET",
                userMessage = "Відсутнє з'єднання з інтернетом або сервер недоступний",
                logLine = "[$nowTime] NO_INTERNET: Не вдалося знайти хост сервера",
                isRetryable = true
            )
            throwable is SocketTimeoutException -> MicrogridErrorInfo(
                codeLabel = "TIMEOUT",
                userMessage = "Перевищено час очікування відповіді від сервера",
                logLine = "[$nowTime] TIMEOUT: Перевищено час очікування запиту",
                isRetryable = true
            )
            throwable is JsonParseException || throwable is MalformedJsonException -> MicrogridErrorInfo(
                codeLabel = "INVALID_JSON",
                userMessage = "Некоректна відповідь сервера: помилка формату JSON",
                logLine = "[$nowTime] INVALID_JSON: ${throwable.message ?: "Помилка парсингу відповіді"}",
                isRetryable = false
            )
            throwable is HttpException -> {
                val msg = messageForHttpCode(throwable.code(), throwable.message())
                MicrogridErrorInfo(
                    codeLabel = "HTTP ${throwable.code()}",
                    userMessage = msg,
                    logLine = "[$nowTime] $msg",
                    isRetryable = throwable.code() in 500..599 || throwable.code() == 429
                )
            }
            throwable is IOException -> {
                val raw = throwable.message.orEmpty()
                val extractedCode = Regex("HTTP\\s+(\\d{3})").find(raw)?.groupValues?.get(1)?.toIntOrNull()
                if (extractedCode != null) {
                    val msg = messageForHttpCode(extractedCode, raw)
                    MicrogridErrorInfo(
                        codeLabel = "HTTP $extractedCode",
                        userMessage = msg,
                        logLine = "[$nowTime] $msg",
                        isRetryable = extractedCode in 500..599 || extractedCode == 429
                    )
                } else {
                    val clean = raw.ifBlank { "Помилка мережевого з'єднання" }
                    MicrogridErrorInfo(
                        codeLabel = "NET_IO",
                        userMessage = "Мережева помилка: $clean",
                        logLine = "[$nowTime] NET_IO: $clean",
                        isRetryable = true
                    )
                }
            }
            else -> {
                val clean = throwable?.message?.takeIf { it.isNotBlank() } ?: "Невідома помилка запиту"
                MicrogridErrorInfo(
                    codeLabel = "ERROR",
                    userMessage = clean,
                    logLine = "[$nowTime] ERROR: $clean",
                    isRetryable = false
                )
            }
        }

        Log.e(contextTag, "${info.logLine} | retryable=${info.isRetryable}", throwable)
        appendToFile(fullStamp = nowFull, info = info, contextTag = contextTag)
        return info
    }

    fun readPersistedLogLines(maxLines: Int = 50): List<String> {
        val file = logFile ?: return emptyList()
        if (!file.exists()) return emptyList()
        return runCatching {
            file.readLines()
                .filterNot { it.isBlank() }
                .takeLast(maxLines)
                .mapNotNull { line ->
                    val idx = line.indexOf(']')
                    val afterFirst = if (idx >= 0 && idx + 1 < line.length) line.substring(idx + 1).trim() else line
                    val secondStart = afterFirst.indexOf('[')
                    if (secondStart >= 0) afterFirst.substring(secondStart) else line
                }
        }.getOrDefault(emptyList())
    }

    fun clearPersistedLog() {
        logFile?.let { file ->
            if (file.exists()) {
                runCatching { file.writeText("") }
            }
        }
    }

    private fun appendToFile(fullStamp: String, info: MicrogridErrorInfo, contextTag: String) {
        val file = logFile ?: return
        runCatching {
            file.appendText("[$fullStamp] [$contextTag] ${info.logLine}\n")
        }
    }

    private fun messageForHttpCode(code: Int, detail: String?): String {
        val cleanDetail = detail?.takeIf { it.isNotBlank() }
        return when (code) {
            400 -> "HTTP 400: Некоректні параметри запиту${cleanDetail?.let { " ($it)" } ?: ""}"
            401 -> "HTTP 401: Токен недійсний або прострочений — виконайте повторний вхід"
            403 -> "HTTP 403: Доступ заборонено — недостатньо прав ролі"
            404 -> "HTTP 404: Прогноз або ресурс мікрогріду не знайдено"
            429 -> "HTTP 429: Забагато запитів до сервера — повторіть пізніше"
            500 -> "HTTP 500: Внутрішня помилка сервера телеметрії"
            502 -> "HTTP 502: Помилка шлюзу при зверненні до сервісу мікрогріду"
            503 -> "HTTP 503: Сервіс телеметрії тимчасово перевантажений"
            in 500..599 -> "HTTP $code: Тимчасова помилка на стороні сервера"
            else -> "HTTP $code: Помилка відповіді сервера${cleanDetail?.let { " ($it)" } ?: ""}"
        }
    }
}