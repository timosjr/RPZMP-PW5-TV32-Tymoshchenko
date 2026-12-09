package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridFilterViewModel
import com.example.pw1_tv_32_tymoshchenko.viewmodel.SiteSortCriterion

/**
 * Екран пошуку, багаторівневої фільтрації та сортування об'єктів мікрогріду (ПЗ №15).
 */
@Composable
fun MicrogridFilterScreen(
    navController: NavHostController,
    viewModel: MicrogridFilterViewModel = viewModel(),
    onOpenSiteDetails: (MicrogridSiteItem) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val typeScrollState = rememberScrollState()
    val statusScrollState = rememberScrollState()
    val sortScrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenTitle("Пошук і фільтрація станцій (ПЗ №15)")

        // Поле пошуку за назвою або робочим параметром
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Пошук за назвою або параметром") },
            placeholder = { Text("Наприклад: Подільський або SOC") }
        )

        // Рівень фільтрації 1: за типом установки
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(typeScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            uiState.availableTypes.forEach { type ->
                FilterChip(
                    selected = uiState.selectedType == type,
                    onClick = { viewModel.onTypeSelected(type) },
                    label = { Text(text = type, maxLines = 1, softWrap = false, fontSize = 12.sp) }
                )
            }
        }

        // Рівень фільтрації 2: за статусом роботи
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(statusScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            uiState.availableStatuses.forEach { status ->
                FilterChip(
                    selected = uiState.selectedStatus == status,
                    onClick = { viewModel.onStatusSelected(status) },
                    label = { Text(text = status, maxLines = 1, softWrap = false, fontSize = 12.sp) }
                )
            }
        }

        // Сортування за обраним критерієм (назва, тип, потужність)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(sortScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SiteSortCriterion.entries.forEach { criterion ->
                val isCurrent = uiState.sortCriterion == criterion
                val shortLabel = when (criterion) {
                    SiteSortCriterion.NAME -> "Назва"
                    SiteSortCriterion.TYPE -> "Тип"
                    SiteSortCriterion.POWER -> "Потужність"
                }
                val arrow = if (isCurrent) {
                    if (uiState.sortAscending) " ↑" else " ↓"
                } else {
                    ""
                }
                OutlinedButton(
                    onClick = { viewModel.onSortCriterionSelected(criterion) }
                ) {
                    Text(
                        text = "$shortLabel$arrow",
                        maxLines = 1,
                        softWrap = false,
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        // Лічильник знайдених об'єктів та кнопка скидання фільтрів
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Знайдено об'єктів: ${uiState.filteredSites.size}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (
                uiState.searchQuery.isNotBlank() ||
                uiState.selectedType != "Усі типи" ||
                uiState.selectedStatus != "Усі статуси"
            ) {
                TextButton(onClick = viewModel::resetFilters) {
                    Text("Скинути фільтри", fontSize = 12.sp)
                }
            }
        }

        // Повідомлення, якщо після пошуку чи фільтрації немає збігів
        if (uiState.filteredSites.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "За заданими критеріями пошуку або фільтрів об'єктів не знайдено.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Динамічний список відфільтрованих і відсортованих карток
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = uiState.filteredSites,
                    key = { it.id }
                ) { site ->
                    val isSelected = uiState.selectedSiteId == site.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.onSiteClick(site.id) },
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (isSelected) 6.dp else 2.dp
                        ),
                        border = if (isSelected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = site.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${site.forecastPowerKw.toInt()} кВт",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Тип: ${site.type} • Статус: ${site.status}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Параметр: ${site.operatingParamLabel}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = site.description,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Нижня картка вибраної станції; автоматично ховається, якщо фільтр приховав елемент
        AnimatedVisibility(
            visible = uiState.selectedSite != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            uiState.selectedSite?.let { activeSite ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Обрано: ${activeSite.name}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearSelection) {
                                Text("Згорнути", fontSize = 12.sp)
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.25f)
                        )

                        Text(
                            text = "Тип: ${activeSite.type} | Статус: ${activeSite.status}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Потужність: ${activeSite.forecastPowerKw} кВт (${activeSite.operatingParamLabel})",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = activeSite.description,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Button(
                            onClick = { onOpenSiteDetails(activeSite) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Відкрити повну картку об'єкта", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        MenuButton("Повернутися в меню") {
            navController.navigate(Screen.AdvancedScreen.MainScreen.route)
        }
    }
}