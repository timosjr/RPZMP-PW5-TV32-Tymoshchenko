package com.example.pw1_tv_32_tymoshchenko.auth

import android.content.Context
import android.content.SharedPreferences

/**
 * Локальне сховище токена на базі SharedPreferences (ПЗ №11, Варіант 19).
 *
 * Архітектурне рішення:
 * - Інкапсулює доступ до локального сховища від UI та ViewModel, що дозволяє
 *   зберігати токен між перезапусками застосунку та централізовано керувати його життєвим циклом.
 * - Використовується разом із ViewModel і шаром запитів, щоб токен не зберігався лише в оперативній
 *   пам'яті екрана і міг автоматично підставлятися у заголовки запитів.
 */
class TokenStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("microgrid_auth_prefs", Context.MODE_PRIVATE)

    /** Зберігає згенерований або оновлений (зокрема прострочений для тесту) токен у локальному сховищі. */
    fun saveToken(token: String) {
        prefs.edit().putString(KEY_ACCESS_TOKEN, token).apply()
    }

    /** Повертає збережений токен або null, якщо токен відсутній. */
    fun getToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    /** Повністю видаляє токен із локального сховища при очищенні сесії. */
    fun clearToken() {
        prefs.edit().remove(KEY_ACCESS_TOKEN).apply()
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
    }
}