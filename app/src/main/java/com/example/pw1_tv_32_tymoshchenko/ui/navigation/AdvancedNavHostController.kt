package com.example.pw1_tv_32_tymoshchenko.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridRole
import com.example.pw1_tv_32_tymoshchenko.auth.MockJwtCodec
import com.example.pw1_tv_32_tymoshchenko.auth.TokenStorage
import com.example.pw1_tv_32_tymoshchenko.data.local.MicrogridDatabase
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridRepository
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridErrorTestScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridFilterScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridForecastScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridHistoryScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridMainMenuScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridMapScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridNotificationScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridRepositoryScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridSensorMonitorScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridSiteDetailsScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridSitesScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridStreamScreen
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridViewModel
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridChartScreen
import com.example.pw1_tv_32_tymoshchenko.ui.screens.MicrogridTurbineGaugeScreen

// Навігаційний граф застосунку з перевіркою ролей доступу та спільними залежностями
@Composable
fun AdvancedNavHostController(
    navController: NavHostController,
    repository: MicrogridRepository? = null,
    activeRoleName: String? = null,
    hasSavedToken: Boolean = false,
    startDestination: String = Screen.AdvancedScreen.MainScreen.route,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = remember<android.content.Context>(context) { context.applicationContext }
    val tokenStorage = remember<TokenStorage>(appContext) { TokenStorage(appContext) }
    val effectiveRepository = remember<MicrogridRepository>(repository, appContext) {
        repository ?: MicrogridRepository(MicrogridDatabase.getDatabase(appContext).microgridDao())
    }
    val sharedViewModel: MicrogridViewModel = viewModel()

    LaunchedEffect(appContext) {
        sharedViewModel.attachContext(appContext)
    }

    // Записує протермінований токен перед виходом із сесії
    val handleLogoutWithExpiredToken: () -> Unit = {
        val currentClaims = tokenStorage.getToken()?.let { saved ->
            MockJwtCodec.decodeAndValidate(saved).getOrNull()
        }
        val targetRole = currentClaims?.role
            ?: activeRoleName?.let { runCatching { MicrogridRole.valueOf(it) }.getOrNull() }
            ?: MicrogridRole.USER
        val targetSubject = currentClaims?.subject ?: "user"
        val expiredToken = MockJwtCodec.generateToken(
            username = targetSubject,
            role = targetRole,
            ttlMillis = -1_000L,
            nowMs = System.currentTimeMillis() - 60_000L
        )
        tokenStorage.saveToken(expiredToken)
        onLogout()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Головне меню
        composable(Screen.AdvancedScreen.MainScreen.route) {
            MicrogridMainMenuScreen(
                navController = navController,
                onLogout = handleLogoutWithExpiredToken
            )
        }

        // Прогноз та розрахунок ВДЕ
        composable(
            route = "${Screen.AdvancedScreen.SolarForecast.route}/{operatorName}",
            arguments = listOf(
                navArgument("operatorName") {
                    type = NavType.StringType
                    defaultValue = "Черговий"
                }
            )
        ) { backStackEntry ->
            val operatorName = backStackEntry.arguments?.getString("operatorName") ?: "Черговий"
            MicrogridForecastScreen(
                navController = navController,
                operatorName = operatorName,
                viewModel = sharedViewModel,
                repository = effectiveRepository
            )
        }

        // Історія розрахунків (Room)
        composable(Screen.AdvancedScreen.History.route) {
            MicrogridHistoryScreen(
                navController = navController,
                repository = effectiveRepository
            )
        }

        // Репозиторій (доступ лише для ADMIN)
        composable(Screen.AdvancedScreen.RepositoryBoard.route) {
            val savedToken = tokenStorage.getToken()
            val claims = savedToken?.let { MockJwtCodec.decodeAndValidate(it).getOrNull() }
            val currentRole = claims?.role
                ?: activeRoleName?.let { runCatching { MicrogridRole.valueOf(it) }.getOrNull() }
                ?: if (hasSavedToken) MicrogridRole.USER else MicrogridRole.USER

            if (currentRole == MicrogridRole.ADMIN) {
                MicrogridRepositoryScreen(
                    navController = navController,
                    viewModel = sharedViewModel
                )
            } else {
                RoleAccessDeniedCard(
                    requiredRole = MicrogridRole.ADMIN.name,
                    currentRole = currentRole.name,
                    onBackToMenu = {
                        navController.navigate(Screen.AdvancedScreen.MainScreen.route)
                    }
                )
            }
        }

        // Тестування помилок і запитів
        composable(Screen.AdvancedScreen.ErrorTest.route) {
            MicrogridErrorTestScreen(
                navController = navController,
                viewModel = sharedViewModel
            )
        }

        // Потокова телеметрія
        composable(Screen.AdvancedScreen.StreamTelemetry.route) {
            MicrogridStreamScreen(navController = navController)
        }

        // Карта та GPS об'єктів (ПЗ №16)
        composable(Screen.AdvancedScreen.SitesMapGps.route) {
            MicrogridMapScreen(navController = navController)
        }

        // Моніторинг сенсорів мікрогріду (ПЗ №17)
        composable(Screen.AdvancedScreen.SensorMonitor.route) {
            MicrogridSensorMonitorScreen()
        }

        // Центр локальних та інтерактивних сповіщень (ПЗ №18)
        composable(Screen.AdvancedScreen.NotificationCenter.route) {
            MicrogridNotificationScreen()
        }

        // Аналіз потужності та діаграми мікрогріду (ПЗ №19)
        composable(Screen.AdvancedScreen.PowerChart.route) {
            MicrogridChartScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // Кастомний векторний індикатор турбіни/ВЕУ на Canvas (ПЗ №20)
        composable(Screen.AdvancedScreen.TurbineGauge.route) {
            MicrogridTurbineGaugeScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // Каталог об'єктів та картка деталей
        composable(Screen.AdvancedScreen.SitesCatalog.route) {
            var detailSite by remember { mutableStateOf<MicrogridSiteItem?>(null) }
            val currentDetail = detailSite
            if (currentDetail != null) {
                MicrogridSiteDetailsScreen(
                    site = currentDetail,
                    onBack = { detailSite = null }
                )
            } else {
                MicrogridSitesScreen(
                    navController = navController,
                    onOpenSiteDetails = { site -> detailSite = site }
                )
            }
        }

        // Пошук і фільтрація станцій
        composable(Screen.AdvancedScreen.SitesFilter.route) {
            var detailSite by remember { mutableStateOf<MicrogridSiteItem?>(null) }
            val currentDetail = detailSite
            if (currentDetail != null) {
                MicrogridSiteDetailsScreen(
                    site = currentDetail,
                    onBack = { detailSite = null }
                )
            } else {
                MicrogridFilterScreen(
                    navController = navController,
                    onOpenSiteDetails = { site -> detailSite = site }
                )
            }
        }
    }
}

// Картка відмови в доступі при недостатній ролі
@Composable
private fun RoleAccessDeniedCard(
    requiredRole: String,
    currentRole: String,
    onBackToMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Доступ обмежено (403)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Поточна роль: $currentRole. Для доступу до репозиторію мікрогріду потрібна роль $requiredRole.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onBackToMenu) {
                    Text("Повернутися в меню")
                }
            }
        }
    }
}