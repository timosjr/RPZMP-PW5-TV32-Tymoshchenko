package com.example.pw1_tv_32_tymoshchenko

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridRole
import com.example.pw1_tv_32_tymoshchenko.auth.MockJwtCodec
import com.example.pw1_tv_32_tymoshchenko.auth.TokenStorage
import com.example.pw1_tv_32_tymoshchenko.data.local.MicrogridDatabase
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridRepository
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.AdvancedNavHostController
import com.example.pw1_tv_32_tymoshchenko.ui.screens.AuthScreen
import com.example.pw1_tv_32_tymoshchenko.ui.theme.PW1_TV32_TymoshchenkoTheme

// Головна активність застосунку: керує станом авторизації та навігацією
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PW1_TV32_TymoshchenkoTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val appContext = applicationContext
                    // Сховище JWT-токена та репозиторій локальної БД Room
                    val tokenStorage = remember<TokenStorage>(appContext) {
                        TokenStorage(appContext)
                    }
                    val roomRepository = remember<MicrogridRepository>(appContext) {
                        MicrogridRepository(MicrogridDatabase.getDatabase(appContext).microgridDao())
                    }

                    // Стан входу користувача та його активна роль
                    var isAuthenticated by rememberSaveable { mutableStateOf(false) }
                    var activeRoleName by rememberSaveable { mutableStateOf<String?>(null) }
                    val navController = rememberNavController()

                    // Записує протермінований токен і скидає сесію при виході
                    val handleLogoutWithExpiredToken: () -> Unit = {
                        val currentRole = runCatching {
                            activeRoleName?.let { MicrogridRole.valueOf(it) }
                        }.getOrNull() ?: MicrogridRole.USER

                        val currentSubject = if (currentRole == MicrogridRole.ADMIN) "admin" else "user"
                        val expiredToken = MockJwtCodec.generateToken(
                            username = currentSubject,
                            role = currentRole,
                            ttlMillis = -1_000L,
                            nowMs = System.currentTimeMillis() - 60_000L
                        )
                        tokenStorage.saveToken(expiredToken)
                        activeRoleName = null
                        isAuthenticated = false
                    }

                    // Перемикання між екраном входу та основним навігаційним графом
                    if (!isAuthenticated) {
                        AuthScreen(
                            onAuthSuccess = { role: MicrogridRole ->
                                activeRoleName = role.name
                                isAuthenticated = true
                            }
                        )
                    } else {
                        AdvancedNavHostController(
                            navController = navController,
                            repository = roomRepository,
                            activeRoleName = activeRoleName,
                            hasSavedToken = !tokenStorage.getToken().isNullOrBlank(),
                            onLogout = handleLogoutWithExpiredToken
                        )
                    }
                }
            }
        }
    }
}