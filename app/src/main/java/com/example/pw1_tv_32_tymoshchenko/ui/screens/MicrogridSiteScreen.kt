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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.components.InfoRow
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Початковий набір об'єктів мікрогріду з відновлюваними джерелами (Варіант 19).
 */
fun defaultMicrogridSites(): List<MicrogridSiteItem> = listOf(
    MicrogridSiteItem(
        id = 1,
        name = "Подільський СЕС-вузол №1",
        type = "Сонячна + АКБ",
        status = "Активний",
        description = "Сонячний масив з літій-залізо-фосфатним накопичувачем для згладжування піків.",
        forecastPowerKw = 1450.0,
        operatingParamLabel = "SOC АКБ: 84%",
        latitude = 49.2331,
        longitude = 28.4682
    ),
    MicrogridSiteItem(
        id = 2,
        name = "Карпатський ВЕС-кластер №2",
        type = "Вітрова + Гібрид",
        status = "Активний",
        description = "Вітрогенераторний кластер із резервним інверторним контуром.",
        forecastPowerKw = 2300.0,
        operatingParamLabel = "Швидкість вітру: 8.4 м/с",
        latitude = 48.3161,
        longitude = 24.5004
    ),
    MicrogridSiteItem(
        id = 3,
        name = "Дніпровський мікрогрід №3",
        type = "Гібрид (СЕС+ВЕС+АКБ)",
        status = "Активний",
        description = "Балансувальний вузол із прогнозуванням генерації та автоматичним перемиканням режимів.",
        forecastPowerKw = 1920.0,
        operatingParamLabel = "Резерв: 610 кВт",
        latitude = 48.4647,
        longitude = 35.0462
    ),
    MicrogridSiteItem(
        id = 4,
        name = "Буковинський СЕС-модуль №4",
        type = "Сонячна станція",
        status = "На обслуговуванні",
        description = "Планова перевірка стринг-інверторів та калібрування датчиків освітленості.",
        forecastPowerKw = 1100.0,
        operatingParamLabel = "Інсоляція: 520 Вт/м²",
        latitude = 48.2917,
        longitude = 25.9352
    ),
    MicrogridSiteItem(
        id = 5,
        name = "Поліський гібридний вузол №5",
        type = "Мікрогідро + АКБ",
        status = "Активний",
        description = "Автономний вузол стабільної базової генерації з акумуляторним буфером.",
        forecastPowerKw = 2750.0,
        operatingParamLabel = "Рівень буфера: 91%",
        latitude = 51.4982,
        longitude = 27.6001
    )
)

@Composable
fun MicrogridSitesScreen(
    navController: NavHostController,
    sites: List<MicrogridSiteItem> = remember { defaultMicrogridSites() },
    onOpenSiteDetails: (MicrogridSiteItem) -> Unit = {}
) {
    // Стан сортування: false — за номером вузла, true — за прогнозованою потужністю
    var sortByPower by remember { mutableStateOf(false) }

    // Формуємо відсортований список об'єктів при зміні вхідних даних або критерію сортування
    val displayedSites = remember(sites, sortByPower) {
        if (sortByPower) {
            sites.sortedByDescending { it.forecastPowerKw }
        } else {
            sites.sortedBy { it.id }
        }
    }

    // Обраний об'єкт: синхронізує верхню панель, список LazyColumn та нижню картку деталей
    var selectedSite by remember(displayedSites) { mutableStateOf<MicrogridSiteItem?>(null) }

    val listState = rememberLazyListState()
    val topScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    // Геометрія верхньої панелі та кожного елемента для центрування обраної станції
    var topRowWidth by remember { mutableIntStateOf(0) }
    val chipBounds = remember { mutableStateMapOf<Int, Pair<Float, Int>>() }

    LaunchedEffect(selectedSite?.id, topRowWidth, displayedSites) {
        val activeId = selectedSite?.id ?: return@LaunchedEffect
        val bounds = chipBounds[activeId] ?: return@LaunchedEffect
        if (topRowWidth <= 0) return@LaunchedEffect

        val chipCenter = bounds.first + bounds.second / 2f
        val targetScroll = (chipCenter - topRowWidth / 2f)
            .roundToInt()
            .coerceIn(0, topScrollState.maxValue)
        topScrollState.animateScrollTo(targetScroll)
    }

    fun selectAndScrollTo(site: MicrogridSiteItem) {
        selectedSite = if (selectedSite?.id == site.id) null else site
        val targetIndex = displayedSites.indexOfFirst { it.id == site.id }
        if (targetIndex >= 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(index = targetIndex)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenTitle("Об'єкти мікрогріду (ПЗ №14)")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Об'єктів: ${displayedSites.size}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            OutlinedButton(
                onClick = { sortByPower = !sortByPower }
            ) {
                Text(
                    text = if (sortByPower) "За потужністю ↓" else "За номером",
                    fontSize = 12.sp
                )
            }
        }

        if (displayedSites.isNotEmpty()) {
            // Верхня смуга вибору/мапи з автоцентруванням обраної станції та прокруткою списку
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size -> topRowWidth = size.width }
                    .horizontalScroll(topScrollState),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                displayedSites.forEach { site ->
                    val isSelected = selectedSite?.id == site.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectAndScrollTo(site) },
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            chipBounds[site.id] = coordinates.positionInParent().x to coordinates.size.width
                        },
                        label = {
                            Text(
                                text = "#${site.id} ${site.name.substringBefore(" №")}",
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
        }

        // Обробка випадку, коли дані відсутні або список порожній
        if (displayedSites.isEmpty()) {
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
                        text = "Немає доступних об'єктів мікрогріду для відображення.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            // Динамічний список карток об'єктів мікрогріду
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = displayedSites,
                    key = { _, item -> item.id }
                ) { _, site ->
                    val isSelected = selectedSite?.id == site.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedSite = if (isSelected) null else site
                            },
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
                                text = "${site.type} • ${site.status}",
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

        // Панель детальної інформації, що плавно виїжджає знизу при натисканні на об'єкт
        AnimatedVisibility(
            visible = selectedSite != null,
            enter = slideInVertically(initialOffsetY = { fullHeight -> fullHeight }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { fullHeight -> fullHeight }) + fadeOut()
        ) {
            selectedSite?.let { activeSite ->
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
                                text = activeSite.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { selectedSite = null }) {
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
                            text = "Прогнозована потужність: ${activeSite.forecastPowerKw} кВт (${activeSite.operatingParamLabel})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Координати: %.4f, %.4f".format(activeSite.latitude, activeSite.longitude),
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
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1E5631),
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "Відкрити повну картку об'єкта",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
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

@Composable
fun MicrogridSiteDetailsScreen(
    site: MicrogridSiteItem,
    onBack: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenTitle("Деталі об'єкта мікрогріду")

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoRow(label = "Назва", value = site.name)
                    InfoRow(label = "Тип установки", value = site.type)
                    InfoRow(label = "Статус", value = site.status)
                    InfoRow(label = "Прогнозована потужність", value = "${site.forecastPowerKw} кВт")
                    InfoRow(label = "Параметр режиму", value = site.operatingParamLabel)
                    InfoRow(
                        label = "Координати",
                        value = "%.4f, %.4f".format(site.latitude, site.longitude)
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    )

                    Text(
                        text = "Опис",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = site.description,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 18.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Назад до списку")
            }
        }
    }
}