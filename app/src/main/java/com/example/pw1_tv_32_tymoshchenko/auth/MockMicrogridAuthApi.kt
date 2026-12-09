package com.example.pw1_tv_32_tymoshchenko.auth

import kotlinx.coroutines.delay

/**
 * Виняток розмежування прав доступу (імітація HTTP 403 Forbidden).
 * Виникає тоді, коли токен валідний і не прострочений, але роль користувача (наприклад, USER)
 * не має прав на виконання адміністративної дії в мікрогріді.
 */
class AccessForbiddenException(message: String) : RuntimeException(message)

/**
 * Тестовий (mocked) шар автентифікації, валідації токенів та RBAC для мікрогріду (Варіант 19).
 *
 * Архітектурне рішення:
 * - Відокремлює «серверну» перевірку облікових даних, терміну дії токена (TTL), цілісності токена
 *   та прав ролей (ADMIN / USER) від ViewModel та Compose UI.
 * - Дозволяє моделювати як успішні запити з Bearer-токеном, так і помилки при відсутності токена,
 *   простроченому токені, некоректному токені або недостатніх правах ролі (403).
 */
class MockMicrogridAuthApi {

    private val users = listOf(
        MockUser(
            username = "admin",
            password = "123",
            role = MicrogridRole.ADMIN,
            displayName = "Головний диспетчер мікрогріду"
        ),
        MockUser(
            username = "user",
            password = "123",
            role = MicrogridRole.USER,
            displayName = "Оператор ВДЕ-сектору"
        )
    )

    /**
     * Аутентифікація користувача за логіном і паролем.
     * При успіху генерує токен із закодованою роллю (ADMIN або USER) і часом життя.
     * При помилці повертає Result.failure з описом невалідних облікових даних.
     */
    suspend fun login(username: String, password: String): Result<String> {
        delay(250L)
        val matched = users.find {
            it.username.equals(username.trim(), ignoreCase = true) && it.password == password
        } ?: return Result.failure(
            IllegalArgumentException("Невірний логін або пароль. Спробуйте admin/123 або user/123.")
        )

        val token = MockJwtCodec.generateToken(
            username = matched.username,
            role = matched.role
        )
        return Result.success(token)
    }

    /**
     * Захищений ресурс телеметрії мікрогріду.
     * Перевіряє наявність заголовка Authorization, коректність формату/підпису токена та його термін дії.
     * Якщо токен відсутній, пошкоджений або прострочений — запит відхиляється з помилкою.
     */
    suspend fun fetchProtectedMicrogridData(
        authorizationHeader: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<ProtectedMicrogridReport> {
        delay(200L)
        val rawToken = authorizationHeader?.removePrefix("Bearer ")?.trim()
        val decodedResult = MockJwtCodec.decodeAndValidate(rawToken, nowMs)

        return decodedResult.map { claims ->
            val roleLabel = claims.role.title
            ProtectedMicrogridReport(
                sectorName = "Мікрогрід Варіант 19 — Сектор ВДЕ-А",
                generationKw = 148.6,
                loadKw = 112.4,
                batterySocPercent = 84,
                statusNote = "Авторизовано як ${claims.subject} ($roleLabel). Надлишок +36.2 кВт спрямовано на АКБ/мережу."
            )
        }
    }

    /**
     * Захищена адміністративна команда керування шиною балансування мікрогріду.
     * Спочатку перевіряє валідність і строк дії токена, а потім звіряє роль із токена:
     * лише MicrogridRole.ADMIN має право змінювати баланс шини; для USER повертається 403 Forbidden.
     */
    suspend fun executeAdminBalanceSwitch(
        authorizationHeader: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<String> {
        delay(200L)
        val rawToken = authorizationHeader?.removePrefix("Bearer ")?.trim()
        val decoded = MockJwtCodec.decodeAndValidate(rawToken, nowMs).getOrElse {
            return Result.failure(it)
        }

        if (decoded.role != MicrogridRole.ADMIN) {
            return Result.failure(
                AccessForbiddenException(
                    "403 Forbidden: керування шиною балансування доступне лише ролі «Адміністратор»."
                )
            )
        }

        return Result.success(
            "Команду балансування мікрогріду виконано адміністратором «${decoded.subject}»."
        )
    }
}