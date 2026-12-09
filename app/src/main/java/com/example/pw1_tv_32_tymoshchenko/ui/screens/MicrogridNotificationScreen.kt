package com.example.pw1_tv_32_tymoshchenko.ui.screens

import android.Manifest
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationHelper
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationStatus
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationStore
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridNotificationViewModel
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun MicrogridNotificationScreen(
    modifier: Modifier = Modifier,
    viewModel: MicrogridNotificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val storeLogs by MicrogridNotificationStore.items.collectAsState()

    LaunchedEffect(storeLogs) {
        viewModel.syncLogs(storeLogs)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(context) {
        MicrogridNotificationHelper.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !MicrogridNotificationHelper.canPostNotifications(context)
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentTemp by rememberUpdatedState(uiState.ambientTempC)
    val currentVib by rememberUpdatedState(uiState.vibrationMagnitude)

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val tempSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val safeEvent = event ?: return
                when (safeEvent.sensor.type) {
                    Sensor.TYPE_AMBIENT_TEMPERATURE -> {
                        val t = safeEvent.values.firstOrNull()
                        if (t != null && !t.isNaN() && t in -45f..120f) {
                            viewModel.updateSensorTelemetry(context, t, currentVib)
                        }
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        if (safeEvent.values.size >= 3) {
                            val mag = sqrt(
                                safeEvent.values[0] * safeEvent.values[0] +
                                        safeEvent.values[1] * safeEvent.values[1] +
                                        safeEvent.values[2] * safeEvent.values[2]
                            )
                            viewModel.updateSensorTelemetry(context, currentTemp, mag)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        tempSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Центр сповіщень мікрогріду",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Локальні та інтерактивні сповіщення подій ВДЕ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Показники сенсорів пристрою",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = uiState.ambientTempC?.let {
                            String.format(Locale.US, "Температура середовища: %.1f °C", it)
                        } ?: "Температура середовища: 24.5 °C (демонстраційне значення)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = uiState.vibrationMagnitude?.let {
                            String.format(Locale.US, "Вібрація (модуль прискорення): %.2f м/с²", it)
                        } ?: "Вібрація (модуль прискорення): 9.81 м/с² (демонстраційне значення)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Сповіщати за температури понад 60 °C",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.autoTempAlertEnabled,
                            onCheckedChange = { viewModel.setAutoTempAlertEnabled(it) }
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Сповіщення порогів і тривог", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = uiState.alertCategoryEnabled,
                    onCheckedChange = { viewModel.setAlertCategoryEnabled(it) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Регламентні нагадування ВДЕ", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = uiState.maintenanceCategoryEnabled,
                    onCheckedChange = { viewModel.setMaintenanceCategoryEnabled(it) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.sendNow(context) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Сповістити зараз")
                }
                Button(
                    onClick = { viewModel.scheduleIn5Seconds(context) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Через 5 с (WorkManager)")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.sendTwoNotifications(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Надіслати 2 сповіщення")
            }
        }

        uiState.statusBanner?.let { banner ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.consumeStatusBanner() }) {
                            Text("OK")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Журнал сповіщень (${uiState.logs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.logs.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearLogs() }) {
                        Text("Очистити")
                    }
                }
            }
        }

        items(uiState.logs, key = { it.notificationId }) { item ->
            val cardColor = when (item.status) {
                MicrogridNotificationStatus.ACTIVE -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                MicrogridNotificationStatus.SNOOZED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                MicrogridNotificationStatus.SCHEDULED,
                MicrogridNotificationStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = cardColor)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = item.timestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.message,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Статус: ${item.status.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}