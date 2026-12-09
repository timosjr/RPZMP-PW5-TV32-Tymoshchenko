package com.example.pw1_tv_32_tymoshchenko.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Стан екрана автентифікації та доступу до захищених ресурсів мікрогріду (ПЗ №11).
 */
data class AuthUiState(
    val usernameInput: String = "",
    val passwordInput: String = "",
    val token: String? = null,
    val decodedToken: DecodedToken? = null,
    val isTokenExpired: Boolean = false,
    val isLoading: Boolean = false,
    val protectedReport: ProtectedMicrogridReport? = null,
    val adminActionMessage: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * ViewModel керує процесом логіну, збереженням та валідацією токена через TokenStorage
 * і передає у Compose UI реактивний стан (роль користувача, захищені дані та помилки).
 */
class MicrogridAuthViewModel(
    private val tokenStorage: TokenStorage,
    private val authApi: MockMicrogridAuthApi = MockMicrogridAuthApi()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        restoreSessionFromStorage()
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(usernameInput = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(passwordInput = value, errorMessage = null) }
    }

    fun fillDemoCredentials(username: String, password: String) {
        _uiState.update {
            it.copy(
                usernameInput = username,
                passwordInput = password,
                errorMessage = null
            )
        }
    }

    fun restoreSessionFromStorage() {
        val savedToken = tokenStorage.getToken()
        if (savedToken.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    token = null,
                    decodedToken = null,
                    isTokenExpired = false,
                    statusMessage = "Сесію не знайдено. Увійдіть як admin/123 або user/123."
                )
            }
            return
        }

        MockJwtCodec.decodeAndValidate(savedToken)
            .onSuccess { claims ->
                _uiState.update {
                    it.copy(
                        token = savedToken,
                        decodedToken = claims,
                        isTokenExpired = false,
                        errorMessage = null,
                        statusMessage = "Активна сесія: ${claims.subject} (${claims.role.title})"
                    )
                }
            }
            .onFailure { throwable ->
                val expired = throwable is TokenExpiredException
                _uiState.update {
                    it.copy(
                        token = savedToken,
                        decodedToken = null,
                        isTokenExpired = expired,
                        errorMessage = throwable.message,
                        statusMessage = if (expired) {
                            "Токен прострочений — потрібен повторний вхід"
                        } else {
                            "Некоректний токен"
                        }
                    )
                }
            }
    }

    fun login() {
        val user = _uiState.value.usernameInput.trim()
        val pass = _uiState.value.passwordInput

        if (user.isBlank() || pass.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Помилка валідації: логін і пароль не можуть бути порожніми.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, adminActionMessage = null)
            }

            authApi.login(user, pass)
                .onSuccess { generatedToken ->
                    tokenStorage.saveToken(generatedToken)
                    val claims = MockJwtCodec.decodeAndValidate(generatedToken).getOrNull()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            token = generatedToken,
                            decodedToken = claims,
                            isTokenExpired = false,
                            passwordInput = "",
                            statusMessage = "Успішний вхід (${claims?.role?.title ?: "Користувач"}). Токен збережено."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Помилка автентифікації"
                        )
                    }
                }
        }
    }

    fun loadProtectedMicrogridData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val authHeader = _uiState.value.token?.let { "Bearer $it" }

            authApi.fetchProtectedMicrogridData(authHeader)
                .onSuccess { report ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            protectedReport = report,
                            isTokenExpired = false,
                            statusMessage = "Отримано захищені дані мікрогріду."
                        )
                    }
                }
                .onFailure { err ->
                    val expired = err is TokenExpiredException
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            protectedReport = null,
                            isTokenExpired = expired,
                            errorMessage = err.message ?: "Доступ заборонено"
                        )
                    }
                }
        }
    }

    fun runAdminBalanceSwitch() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, adminActionMessage = null)
            }
            val authHeader = _uiState.value.token?.let { "Bearer $it" }

            authApi.executeAdminBalanceSwitch(authHeader)
                .onSuccess { message ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            adminActionMessage = message,
                            statusMessage = "Адміністративну команду виконано."
                        )
                    }
                }
                .onFailure { err ->
                    val expired = err is TokenExpiredException
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTokenExpired = expired,
                            errorMessage = err.message ?: "Недостатньо прав доступу"
                        )
                    }
                }
        }
    }

    fun simulateExpiredToken() {
        val currentRole = _uiState.value.decodedToken?.role ?: MicrogridRole.USER
        val currentSub = _uiState.value.decodedToken?.subject ?: "user"
        val pastTime = System.currentTimeMillis() - 60_000L
        val expiredToken = MockJwtCodec.generateToken(
            username = currentSub,
            role = currentRole,
            ttlMillis = -1_000L,
            nowMs = pastTime
        )
        tokenStorage.saveToken(expiredToken)
        _uiState.update {
            it.copy(
                token = expiredToken,
                decodedToken = null,
                isTokenExpired = true,
                protectedReport = null,
                adminActionMessage = null,
                errorMessage = "Токен прострочений! Виконайте повторний вхід або перевірте захищений запит."
            )
        }
    }

    fun logout() {
        tokenStorage.clearToken()
        _uiState.update {
            AuthUiState(
                statusMessage = "Вихід виконано. Токен видалено з локального сховища."
            )
        }
    }
}

class MicrogridAuthViewModelFactory(
    private val tokenStorage: TokenStorage,
    private val authApi: MockMicrogridAuthApi = MockMicrogridAuthApi()
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MicrogridAuthViewModel::class.java)) {
            return MicrogridAuthViewModel(tokenStorage, authApi) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}