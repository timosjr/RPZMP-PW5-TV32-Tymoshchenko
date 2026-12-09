package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridForecastBoardState
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridViewModel

@Composable
fun MicrogridRepositoryScreen(
    navController: NavHostController,
    viewModel: MicrogridViewModel
) {
    val state by viewModel.boardState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MicrogridForecastItem?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            val pageScrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(pageScrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RepositoryHeaderAndControls(
                    state = state,
                    onRefresh = { viewModel.syncWithRemote(forceRefresh = true) },
                    onOpenAddDialog = {
                        viewModel.clearValidationError()
                        showAddDialog = true
                    },
                    onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                    onToggleSortOrder = { viewModel.toggleSortOrder() }
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (state.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Записів у репозиторії немає", color = MaterialTheme.colorScheme.outline)
                    }
                } else {
                    val rows = state.items.chunked(2)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { item ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        RepositoryForecastCard(
                                            item = item,
                                            onEdit = {
                                                viewModel.clearValidationError()
                                                editingItem = item
                                            },
                                            onDelete = { viewModel.deleteForecast(item.id) }
                                        )
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                MenuButton("Повернутися в меню") {
                    navController.navigate(Screen.AdvancedScreen.MainScreen.route)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RepositoryHeaderAndControls(
                    state = state,
                    onRefresh = { viewModel.syncWithRemote(forceRefresh = true) },
                    onOpenAddDialog = {
                        viewModel.clearValidationError()
                        showAddDialog = true
                    },
                    onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                    onToggleSortOrder = { viewModel.toggleSortOrder() }
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (state.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Записів у репозиторії немає", color = MaterialTheme.colorScheme.outline)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.items, key = { it.id }) { item ->
                            RepositoryForecastCard(
                                item = item,
                                onEdit = {
                                    viewModel.clearValidationError()
                                    editingItem = item
                                },
                                onDelete = { viewModel.deleteForecast(item.id) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                MenuButton("Повернутися в меню") {
                    navController.navigate(Screen.AdvancedScreen.MainScreen.route)
                }
            }
        }
    }

    if (showAddDialog) {
        RepositoryEditorDialog(
            title = "Новий запис мікрогріду",
            initialItem = null,
            validationError = state.validationError,
            onDismiss = {
                viewModel.clearValidationError()
                showAddDialog = false
            },
            onConfirm = { slot, station, nominal, efficiency, load ->
                val saved = viewModel.addNewForecast(
                    dayOrSlot = slot,
                    stationName = station,
                    nominalPowerKw = nominal,
                    inverterEfficiencyPercent = efficiency,
                    loadKw = load
                )
                if (saved) {
                    showAddDialog = false
                }
            }
        )
    }

    editingItem?.let { current ->
        RepositoryEditorDialog(
            title = "Редагувати запис #${current.id}",
            initialItem = current,
            validationError = state.validationError,
            onDismiss = {
                viewModel.clearValidationError()
                editingItem = null
            },
            onConfirm = { slot, station, nominal, efficiency, load ->
                val updated = viewModel.updateForecast(
                    existingItem = current,
                    dayOrSlot = slot,
                    stationName = station,
                    nominalPowerKw = nominal,
                    inverterEfficiencyPercent = efficiency,
                    loadKw = load
                )
                if (updated) {
                    editingItem = null
                }
            }
        )
    }
}

@Composable
private fun RepositoryHeaderAndControls(
    state: MicrogridForecastBoardState,
    onRefresh: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSortOrder: () -> Unit
) {
    ScreenTitle("Репозиторій мікрогріду (ПЗ №9)")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = state.syncStatusMessage,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRefresh) {
            Text("Оновити", fontSize = 12.sp)
        }
        Button(onClick = onOpenAddDialog) {
            Text("+ Додати", fontSize = 12.sp)
        }
    }

    if (state.isLoading) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Агрегована аналітика (${state.summary.totalRecords} записів)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Сер. генерація: %.1f кВт | Сер. навантаження: %.1f кВт"
                    .format(state.summary.avgGenerationKw, state.summary.avgLoadKw),
                fontSize = 13.sp
            )
            Text(
                text = "Сер. баланс: %+.1f кВт | Сер. ККД: %.0f%%"
                    .format(state.summary.avgBalanceKw, state.summary.avgEfficiencyPercent),
                fontSize = 13.sp
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            label = { Text("Фільтр за об'єктом або часом") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(onClick = onToggleSortOrder) {
            Text(
                text = if (state.sortDescending) "Баланс ↓" else "Баланс ↑",
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun RepositoryForecastCard(
    item: MicrogridForecastItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.stationName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (item.dayOrSlot.isNotBlank()) {
                        Text(
                            text = item.dayOrSlot,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                Row {
                    TextButton(onClick = onEdit) {
                        Text("Змінити", fontSize = 12.sp)
                    }
                    TextButton(onClick = onDelete) {
                        Text("Видалити", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Потужність: %.1f кВт | ККД: %.0f%%"
                    .format(item.nominalPowerKw, item.inverterEfficiencyPercent),
                fontSize = 13.sp
            )
            Text(
                text = "Генерація: %.1f кВт | Навантаження: %.1f кВт"
                    .format(item.effectiveGenerationKw, item.loadKw),
                fontSize = 13.sp
            )

            val balanceColor = if (item.balanceKw >= 0) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.error
            }
            Text(
                text = "Енергобаланс: %+.1f кВт".format(item.balanceKw),
                fontWeight = FontWeight.SemiBold,
                color = balanceColor,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun RepositoryEditorDialog(
    title: String,
    initialItem: MicrogridForecastItem?,
    validationError: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double?, Double?, Double?) -> Unit
) {
    var slot by remember(initialItem) { mutableStateOf(initialItem?.dayOrSlot ?: "") }
    var station by remember(initialItem) { mutableStateOf(initialItem?.stationName ?: "") }
    var nominalInput by remember(initialItem) {
        mutableStateOf(initialItem?.nominalPowerKw?.toString() ?: "")
    }
    var efficiencyInput by remember(initialItem) {
        mutableStateOf(initialItem?.inverterEfficiencyPercent?.toString() ?: "")
    }
    var loadInput by remember(initialItem) {
        mutableStateOf(initialItem?.loadKw?.toString() ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it },
                    label = { Text("Назва об'єкта мікрогріду") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = slot,
                    onValueChange = { slot = it },
                    label = { Text("Дата або часовий слот") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = nominalInput,
                    onValueChange = { nominalInput = it },
                    label = { Text("Номінальна потужність (кВт)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = efficiencyInput,
                    onValueChange = { efficiencyInput = it },
                    label = { Text("ККД інвертора (%)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = loadInput,
                    onValueChange = { loadInput = it },
                    label = { Text("Навантаження (кВт)") },
                    singleLine = true
                )

                if (validationError != null) {
                    Text(
                        text = validationError,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(
                    slot,
                    station,
                    nominalInput.trim().replace(',', '.').toDoubleOrNull(),
                    efficiencyInput.trim().replace(',', '.').toDoubleOrNull(),
                    loadInput.trim().replace(',', '.').toDoubleOrNull()
                )
            }) {
                Text("Зберегти")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Скасувати")
            }
        }
    )
}