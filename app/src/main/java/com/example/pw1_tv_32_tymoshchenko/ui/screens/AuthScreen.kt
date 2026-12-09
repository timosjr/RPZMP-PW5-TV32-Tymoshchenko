package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridAuthViewModel
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridAuthViewModelFactory
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridRole
import com.example.pw1_tv_32_tymoshchenko.auth.TokenStorage

/**
 * Екран авторизації та реєстрації оператора мікрогріду (Варіант 19).
 */
@Composable
fun AuthScreen(
    onAuthSuccess: (MicrogridRole) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokenStorage = remember { TokenStorage(context.applicationContext) }
    val authViewModel: MicrogridAuthViewModel = viewModel(
        factory = remember { MicrogridAuthViewModelFactory(tokenStorage) }
    )

    val uiState by authViewModel.uiState.collectAsState()

    var isLoginMode by rememberSaveable { mutableStateOf(true) }
    var confirmPasswordInput by rememberSaveable { mutableStateOf("") }
    var localMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isLocalError by rememberSaveable { mutableStateOf(false) }
    var isSubmittingLogin by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isSubmittingLogin, uiState.isLoading, uiState.decodedToken, uiState.errorMessage) {
        if (isSubmittingLogin && !uiState.isLoading) {
            val role = uiState.decodedToken?.role
            if (role != null && !uiState.isTokenExpired && !uiState.token.isNullOrBlank() && uiState.errorMessage == null) {
                isSubmittingLogin = false
                onAuthSuccess(role)
            } else if (uiState.errorMessage != null) {
                isSubmittingLogin = false
            }
        }
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AuthHeader(isLoginMode = isLoginMode)

            OutlinedTextField(
                value = uiState.usernameInput,
                onValueChange = {
                    localMessage = null
                    isLocalError = false
                    isSubmittingLogin = false
                    authViewModel.onUsernameChange(it)
                },
                label = { Text("Логін") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.passwordInput,
                onValueChange = {
                    localMessage = null
                    isLocalError = false
                    isSubmittingLogin = false
                    authViewModel.onPasswordChange(it)
                },
                label = { Text("Пароль") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isLoginMode) {
                OutlinedTextField(
                    value = confirmPasswordInput,
                    onValueChange = {
                        localMessage = null
                        isLocalError = false
                        confirmPasswordInput = it
                    },
                    label = { Text("Підтвердіть пароль") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    if (!isLoginMode) {
                        if (uiState.usernameInput.isBlank() ||
                            uiState.passwordInput.isBlank() ||
                            confirmPasswordInput.isBlank()
                        ) {
                            localMessage = "Заповніть усі поля для реєстрації."
                            isLocalError = true
                            return@Button
                        }
                        if (uiState.passwordInput != confirmPasswordInput) {
                            localMessage = "Паролі не збігаються."
                            isLocalError = true
                            return@Button
                        }
                        localMessage = "Локальний профіль підготовлено. Увійдіть за допомогою облікових даних."
                        isLocalError = false
                        isLoginMode = true
                        confirmPasswordInput = ""
                    } else {
                        if (uiState.usernameInput.isBlank() || uiState.passwordInput.isBlank()) {
                            localMessage = "Введіть логін і пароль перед входом."
                            isLocalError = true
                            isSubmittingLogin = false
                            return@Button
                        }
                        localMessage = null
                        isLocalError = false
                        isSubmittingLogin = true
                        authViewModel.login()
                    }
                },
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isLoginMode) "Увійти" else "Створити профіль")
            }

            TextButton(
                onClick = {
                    isLoginMode = !isLoginMode
                    localMessage = null
                    isLocalError = false
                    isSubmittingLogin = false
                    confirmPasswordInput = ""
                }
            ) {
                Text(
                    if (isLoginMode) "Перемкнути на форму реєстрації"
                    else "Повернутися до входу"
                )
            }

            val activeError = localMessage?.takeIf { isLocalError } ?: uiState.errorMessage
            val activeInfo = localMessage?.takeIf { !isLocalError } ?: uiState.statusMessage

            if (activeError != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (activeInfo != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeInfo,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AuthHeader(isLoginMode: Boolean) {
    Text(
        text = if (isLoginMode) "Авторизація: Мікрогрід ВДЕ" else "Реєстрація: Мікрогрід ВДЕ",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary
    )
}