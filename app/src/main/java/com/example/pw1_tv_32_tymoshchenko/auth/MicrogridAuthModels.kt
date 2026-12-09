package com.example.pw1_tv_32_tymoshchenko.auth

import android.util.Base64
import org.json.JSONObject

/**
 * Ролі користувачів мікрогріду, що кодуються у payload тестового токена
 * та визначають доступ до частин інтерфейсу (RBAC на стороні клієнта).
 */
enum class MicrogridRole(val title: String) {
    ADMIN("Адміністратор"),
    USER("Користувач")
}

data class MockUser(
    val username: String,
    val password: String,
    val role: MicrogridRole,
    val displayName: String
)

data class DecodedToken(
    val subject: String,
    val role: MicrogridRole,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val rawToken: String
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
}

data class ProtectedMicrogridReport(
    val sectorName: String,
    val generationKw: Double,
    val loadKw: Double,
    val batterySocPercent: Int,
    val statusNote: String
)

/**
 * Допоміжний генератор і парсер тестового JWT-подібного токена (header.payload.signature).
 * Зберігає роль користувача та час закінчення дії (TTL) у Base64-кодованому payload.
 */
object MockJwtCodec {
    private const val HEADER_B64 = "eyJhbGciOiJOT05FIiwidHlwIjoiSldUIn0"
    private const val SIGNATURE = "mock_sig_v19"

    fun generateToken(
        username: String,
        role: MicrogridRole,
        ttlMillis: Long = 10 * 60 * 1000L, // за замовчуванням 10 хвилин
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val payloadJson = JSONObject().apply {
            put("sub", username)
            put("role", role.name)
            put("iat", nowMs)
            put("exp", nowMs + ttlMillis)
        }.toString()

        val payloadB64 = Base64.encodeToString(
            payloadJson.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$HEADER_B64.$payloadB64.$SIGNATURE"
    }

    fun decodeAndValidate(token: String?, nowMs: Long = System.currentTimeMillis()): Result<DecodedToken> {
        if (token.isNullOrBlank()) {
            return Result.failure(SecurityException("Токен відсутній (401 Unauthorized)"))
        }
        val parts = token.split(".")
        if (parts.size != 3 || parts[2] != SIGNATURE) {
            return Result.failure(SecurityException("Некоректний формат або підпис токена"))
        }
        return try {
            val decodedBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP)
            val json = JSONObject(String(decodedBytes, Charsets.UTF_8))
            val sub = json.optString("sub", "")
            val roleStr = json.optString("role", "")
            val iat = json.optLong("iat", 0L)
            val exp = json.optLong("exp", 0L)

            if (sub.isBlank() || roleStr.isBlank() || exp <= 0L) {
                return Result.failure(SecurityException("Пошкоджене корисне навантаження токена"))
            }

            val role = runCatching { MicrogridRole.valueOf(roleStr) }
                .getOrElse { return Result.failure(SecurityException("Невідома роль у токені: $roleStr")) }

            val decoded = DecodedToken(
                subject = sub,
                role = role,
                issuedAtMs = iat,
                expiresAtMs = exp,
                rawToken = token
            )

            if (decoded.isExpired(nowMs)) {
                Result.failure(TokenExpiredException("Термін дії токена вичерпано. Виконайте повторний вхід."))
            } else {
                Result.success(decoded)
            }
        } catch (e: Exception) {
            Result.failure(SecurityException("Помилка декодування токена: ${e.message}", e))
        }
    }
}

class TokenExpiredException(message: String) : RuntimeException(message)