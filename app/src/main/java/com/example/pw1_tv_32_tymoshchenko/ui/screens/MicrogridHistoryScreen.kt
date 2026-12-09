package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridRepository
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Екран історії розрахунків із Room із фільтрацією за енергобалансом
@Composable
fun MicrogridHistoryScreen(
    navController: NavHostController,
    repository: MicrogridRepository
) {
    // Реактивний список записів з локальної БД Room
    val historyList by repository.allRecords.collectAsState(initial = emptyList())

    // Режим фільтрації: "ALL", "SURPLUS" або "DEFICIT"
    var filterMode by remember { mutableStateOf("ALL") }

    val filteredList = when (filterMode) {
        "SURPLUS" -> historyList.filter { it.energyBalance >= 0 }
        "DEFICIT" -> historyList.filter { it.energyBalance < 0 }
        else -> historyList
    }

    val dateFormat = remember { SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScreenTitle("Історія розрахунків (Room)")
        Spacer(modifier = Modifier.height(8.dp))

        // Кнопки перемикання фільтра енергобалансу
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { filterMode = "ALL" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (filterMode == "ALL") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text("Усі", fontSize = 12.sp)
            }
            Button(
                onClick = { filterMode = "SURPLUS" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (filterMode == "SURPLUS") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text("Надлишок", fontSize = 12.sp)
            }
            Button(
                onClick = { filterMode = "DEFICIT" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (filterMode == "DEFICIT") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text("Дефіцит", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("Записів за цим фільтром немає", color = MaterialTheme.colorScheme.outline)
            }
        } else {
            // Прокручуваний список збережених записів
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredList, key = { it.id }) { record ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Об'єкт: ${record.stationName}",
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = dateFormat.format(Date(record.timestamp)),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "Потужність: ${record.nominalPower} | ККД: ${record.efficiency}%")
                            Text(
                                text = "Генерація: %.1f | Навантаження: %.1f".format(
                                    record.effectivePower,
                                    record.load
                                )
                            )
                            val balanceStr = if (record.energyBalance >= 0) {
                                "+%.1f (надлишок)".format(record.energyBalance)
                            } else {
                                "%.1f (дефіцит)".format(record.energyBalance)
                            }
                            Text(
                                text = "Баланс: $balanceStr",
                                color = if (record.energyBalance >= 0) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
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