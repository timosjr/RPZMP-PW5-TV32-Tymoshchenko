package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridViewModel

// Екран перевірки запитів, імітації помилок 404/500 та перегляду журналу збоїв
@Composable
fun MicrogridErrorTestScreen(
    navController: NavHostController,
    viewModel: MicrogridViewModel
) {
    val state by viewModel.boardState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Показує одноразові сповіщення зі стану ViewModel
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(message = msg)
            viewModel.consumeSnackbarMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenTitle("Перевірка помилок мікрогріду")

            Spacer(modifier = Modifier.height(8.dp))

            // Запит успішної перевірки розрахунку (заглушка)
            Button(
                onClick = { viewModel.requestMicrogridStubCheck(simulateErrorCode = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF3E568C)
                )
            ) {
                Text(
                    text = "Перевірити розрахунок мікрогріду (заглушка)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Кнопки імітації помилок HTTP 404 та 500
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.requestMicrogridStubCheck(simulateErrorCode = 404) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text(
                        text = "Імітувати 404",
                        color = Color(0xFF4A4E58),
                        fontWeight = FontWeight.Medium
                    )
                }

                Button(
                    onClick = { viewModel.requestMicrogridStubCheck(simulateErrorCode = 500) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB3261E)
                    )
                ) {
                    Text(
                        text = "Імітувати 500",
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
            }

            Text(
                text = "Статус операції: ${state.operationStatus}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Картка з останнім розрахованим балансом потужності
            val item = state.latestForecast
            val balanceText = if (item.balanceKw >= 0) {
                "Надлишок потужності: %+.1f кВт".format(item.balanceKw)
            } else {
                "Дефіцит потужності: %.1f кВт".format(item.balanceKw)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFDCE4F5)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Розрахунок мікрогріду (заглушка)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A233A)
                    )
                    Text(
                        text = "Об'єкт: ${item.stationName}",
                        fontSize = 14.sp,
                        color = Color(0xFF1A233A)
                    )
                    Text(
                        text = "Дата: ${item.dayOrSlot}",
                        fontSize = 14.sp,
                        color = Color(0xFF1A233A)
                    )
                    Text(
                        text = "Номінал: ${"%.1f".format(item.nominalPowerKw)} кВт | ККД: ${"%.0f".format(item.inverterEfficiencyPercent)}%",
                        fontSize = 14.sp,
                        color = Color(0xFF1A233A)
                    )
                    Text(
                        text = "Ефективна генерація: ${"%.1f".format(item.effectiveGenerationKw)} кВт | Навантаження: ${"%.1f".format(item.loadKw)} кВт",
                        fontSize = 14.sp,
                        color = Color(0xFF1A233A)
                    )
                    Text(
                        text = "Баланс: $balanceText",
                        fontSize = 14.sp,
                        color = Color(0xFF1A233A)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Журнал зафіксованих помилок та кнопка його очищення
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Журнал помилок",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = { viewModel.clearErrorLog() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Очистити",
                        color = Color(0xFF3E568C),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFE5E6EA)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.errorLog.isEmpty()) {
                        Text(
                            text = "Помилок не зафіксовано",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.errorLog.forEach { entry ->
                            Text(
                                text = entry,
                                fontSize = 13.sp,
                                color = Color(0xFFB3261E)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            MenuButton("Повернутися в меню") {
                navController.navigate(Screen.AdvancedScreen.MainScreen.route)
            }
        }
    }
}