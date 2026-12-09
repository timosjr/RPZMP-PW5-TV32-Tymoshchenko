package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pw1_tv_32_tymoshchenko.model.ChartTimeRange
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridChartPoint
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridChartViewModel
import java.util.Locale

@Composable
fun MicrogridChartScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: MicrogridChartViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedPoint = uiState.selectedIndex?.let { idx -> uiState.points.getOrNull(idx) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Аналіз потужності мікрогріду (ПЗ №19)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Комбінований графік факту/моделі та прогнозу ВДЕ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Перемикач часового інтервалу або вузлів мікрогріду
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChartTimeRange.entries.forEach { range ->
                FilterChip(
                    selected = uiState.timeRange == range,
                    onClick = { viewModel.selectTimeRange(range) },
                    label = { Text(range.label) }
                )
            }
        }

        // Агреговані показники потужності
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatSummaryCard(
                title = "Середнє",
                value = String.format(Locale.US, "%.1f кВт", uiState.averagePowerKw),
                modifier = Modifier.weight(1f)
            )
            StatSummaryCard(
                title = "Пікове",
                value = String.format(Locale.US, "%.1f кВт", uiState.peakPowerKw),
                modifier = Modifier.weight(1f)
            )
            StatSummaryCard(
                title = "Мінімум",
                value = String.format(Locale.US, "%.1f кВт", uiState.minPowerKw),
                modifier = Modifier.weight(1f)
            )
        }

        // Інтерактивна підказка при виборі точки або стовпчика
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (selectedPoint != null) {
                    Text(
                        text = "Обрано: ${selectedPoint.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Потужність: %.1f кВт | Прогноз: %.1f кВт",
                            selectedPoint.actualPowerKw,
                            selectedPoint.forecastPowerKw
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = "Натисніть на стовпчик або точку графіка, щоб переглянути деталі",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Масштабування графіка
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Масштаб графіка", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format(Locale.US, "%.1fx", uiState.zoomScale),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = uiState.zoomScale,
                    onValueChange = { viewModel.updateZoomScale(it) },
                    valueRange = 1f..2.5f
                )
            }
        }

        // Комбінований стовпчиково-лінійний графік
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                CombinedPowerChart(
                    points = uiState.points,
                    averageKw = uiState.averagePowerKw,
                    peakKw = uiState.peakPowerKw,
                    selectedIndex = uiState.selectedIndex,
                    zoomScale = uiState.zoomScale,
                    onSelectIndex = { viewModel.selectPoint(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "■ Потужність (кВт)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF1E88E5)
                    )
                    Text(
                        text = "— Прогноз (кВт)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE53935)
                    )
                    Text(
                        text = "-- Сер. / Пік",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = { viewModel.refreshData() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Оновити дані")
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Повернутися в меню")
        }
    }
}

@Composable
private fun StatSummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CombinedPowerChart(
    points: List<MicrogridChartPoint>,
    averageKw: Float,
    peakKw: Float,
    selectedIndex: Int?,
    zoomScale: Float,
    onSelectIndex: (Int?) -> Unit
) {
    if (points.isEmpty()) return

    val maxVal = ((maxOf(peakKw, points.maxOf { maxOf(it.actualPowerKw, it.forecastPowerKw) })) * 1.15f)
        .coerceAtLeast(10f)
    val baseWidthDp = (340f * zoomScale).dp
    val chartHeightDp = 230.dp

    val horizontalScroll = rememberScrollState()

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScroll)
        ) {
            Canvas(
                modifier = Modifier
                    .width(baseWidthDp)
                    .height(chartHeightDp)
                    .pointerInput(points, zoomScale) {
                        detectTapGestures { offset ->
                            val count = points.size
                            if (count == 0) return@detectTapGestures
                            val stepX = size.width / count.toFloat()
                            val hitIdx = (offset.x / stepX).toInt().coerceIn(0, count - 1)
                            onSelectIndex(if (selectedIndex == hitIdx) null else hitIdx)
                        }
                    }
            ) {
                val count = points.size
                val stepX = size.width / count.toFloat()
                val barWidth = (stepX * 0.52f).coerceAtLeast(6f)
                val bottomPadding = 28.dp.toPx()
                val topPadding = 12.dp.toPx()
                val usableHeight = (size.height - bottomPadding - topPadding).coerceAtLeast(1f)

                fun yForValue(v: Float): Float {
                    val ratio = (v / maxVal).coerceIn(0f, 1f)
                    return topPadding + usableHeight * (1f - ratio)
                }

                // Стовпчики потужності
                points.forEachIndexed { idx, point ->
                    val centerX = stepX * (idx + 0.5f)
                    val topY = yForValue(point.actualPowerKw)
                    val barHeight = (size.height - bottomPadding - topY).coerceAtLeast(2f)
                    val barColor = if (idx == selectedIndex) Color(0xFF0D47A1) else Color(0xFF42A5F5)

                    drawRect(
                        color = barColor,
                        topLeft = Offset(centerX - barWidth / 2f, topY),
                        size = Size(barWidth, barHeight)
                    )
                }

                // Горизонтальні лінії середнього та пікового значень
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                drawLine(
                    color = Color(0xFF2E7D32),
                    start = Offset(0f, yForValue(averageKw)),
                    end = Offset(size.width, yForValue(averageKw)),
                    strokeWidth = 2f,
                    pathEffect = dash
                )
                drawLine(
                    color = Color(0xFFD84315),
                    start = Offset(0f, yForValue(peakKw)),
                    end = Offset(size.width, yForValue(peakKw)),
                    strokeWidth = 2f,
                    pathEffect = dash
                )

                // Лінія прогнозу поверх стовпчиків
                if (points.size >= 2) {
                    val linePath = Path()
                    points.forEachIndexed { idx, point ->
                        val x = stepX * (idx + 0.5f)
                        val y = yForValue(point.forecastPowerKw)
                        if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                    }
                    drawPath(
                        path = linePath,
                        color = Color(0xFFE53935),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }

                points.forEachIndexed { idx, point ->
                    val x = stepX * (idx + 0.5f)
                    val y = yForValue(point.forecastPowerKw)
                    drawCircle(
                        color = if (idx == selectedIndex) Color(0xFFB71C1C) else Color(0xFFE53935),
                        radius = if (idx == selectedIndex) 7f else 5f,
                        center = Offset(x, y)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScroll),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, point ->
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIndex) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}