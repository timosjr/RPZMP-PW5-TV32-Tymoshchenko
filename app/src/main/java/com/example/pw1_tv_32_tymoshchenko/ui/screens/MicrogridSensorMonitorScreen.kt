package com.example.pw1_tv_32_tymoshchenko.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSensorKind
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSensorReading
import com.example.pw1_tv_32_tymoshchenko.model.SensorReadingStatus
import com.example.pw1_tv_32_tymoshchenko.model.SensorSortOrder
import com.example.pw1_tv_32_tymoshchenko.model.SensorThresholdFilter
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridSensorViewModel
import java.util.Locale

@Composable
fun MicrogridSensorMonitorScreen(
    modifier: Modifier = Modifier,
    viewModel: MicrogridSensorViewModel = viewModel()
) {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val uiState by viewModel.uiState.collectAsState()

    // Підключення слухачів сенсорів на час життя екрана та автоматичне відключення при виході
    DisposableEffect(sensorManager) {
        val activeSensors = MicrogridSensorKind.entries.mapNotNull { kind ->
            sensorManager.getDefaultSensor(kind.sensorType)?.let { kind to it }
        }
        viewModel.registerAvailableSensors(activeSensors.map { it.second.type }.toSet())

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val safeEvent = event ?: return
                viewModel.onSensorValuesChanged(safeEvent.sensor.type, safeEvent.values)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        activeSensors.forEach { (_, sensor) ->
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Моніторинг сенсорів мікрогріду (ВДЕ)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Показники датчиків у реальному часі зі згладжуванням та контролем порога",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text(
                text = "Вибір сенсорів мікрогріду",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MicrogridSensorKind.entries.forEach { kind ->
                    val selected = kind.id in uiState.selectedSensorIds
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleSensorSelection(kind.id) },
                        label = { Text(kind.title) }
                    )
                }
            }
        }

        item {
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
                        Text(
                            text = "Поріг попередження",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", uiState.warningThreshold),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = uiState.warningThreshold,
                        onValueChange = { viewModel.updateThreshold(it) },
                        valueRange = 0f..1200f
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorThresholdFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.thresholdFilter == filter,
                            onClick = { viewModel.updateFilter(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = uiState.sortOrder == order,
                            onClick = { viewModel.updateSortOrder(order) },
                            label = { Text(order.label) }
                        )
                    }
                }
            }
        }

        items(uiState.readings, key = { it.kind.id }) { reading ->
            SensorReadingCard(
                reading = reading,
                threshold = uiState.warningThreshold
            )
        }

        if (uiState.totalRejectedReadings > 0) {
            item {
                Text(
                    text = "Відхилено некоректних показників: ${uiState.totalRejectedReadings}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SensorReadingCard(
    reading: MicrogridSensorReading,
    threshold: Float
) {
    val isExceeded = reading.status == SensorReadingStatus.THRESHOLD_EXCEEDED
    val containerColor = when (reading.status) {
        SensorReadingStatus.THRESHOLD_EXCEEDED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        SensorReadingStatus.UNAVAILABLE -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val statusText = when (reading.status) {
        SensorReadingStatus.THRESHOLD_EXCEEDED -> "Поріг перевищено"
        SensorReadingStatus.NORMAL -> "У межах порога"
        SensorReadingStatus.WAITING_DATA -> "Очікування"
        SensorReadingStatus.UNAVAILABLE -> "Недоступний"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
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
                    text = reading.kind.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isExceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = reading.kind.roleDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when {
                !reading.isAvailable -> {
                    Text(
                        text = "Сенсор відсутній на пристрої або в емуляторі",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                reading.smoothedValue == null || reading.rawValue == null -> {
                    Text(
                        text = "Очікування коректних показників...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                else -> {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Згладжене: %.2f %s",
                            reading.smoothedValue,
                            reading.kind.unit
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Початкове значення: %.2f %s (поріг: %.1f)",
                            reading.rawValue,
                            reading.kind.unit,
                            threshold
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val progress = (reading.smoothedValue / reading.kind.scaleMaxValue).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        }
    }
}