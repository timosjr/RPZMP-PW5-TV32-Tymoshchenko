package com.example.pw1_tv_32_tymoshchenko.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pw1_tv_32_tymoshchenko.viewmodel.GaugeColorPalette
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridGaugeViewModel
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class GaugePaletteColors(
    val arcColor: Color,
    val xVectorColor: Color,
    val yVectorColor: Color,
    val gyroVectorColor: Color,
    val gridColor: Color
)

private fun colorsForPalette(palette: GaugeColorPalette): GaugePaletteColors = when (palette) {
    GaugeColorPalette.CLASSIC -> GaugePaletteColors(
        arcColor = Color(0xFF2E7D32),
        xVectorColor = Color(0xFFD32F2F),
        yVectorColor = Color(0xFF1976D2),
        gyroVectorColor = Color(0xFFF57C00),
        gridColor = Color(0x33607D8B)
    )
    GaugeColorPalette.THERMAL -> GaugePaletteColors(
        arcColor = Color(0xFFEF6C00),
        xVectorColor = Color(0xFF6A1B9A),
        yVectorColor = Color(0xFFD84315),
        gyroVectorColor = Color(0xFF00838F),
        gridColor = Color(0x33BF360C)
    )
    GaugeColorPalette.CONTRAST -> GaugePaletteColors(
        arcColor = Color(0xFF00695C),
        xVectorColor = Color(0xFFC2185B),
        yVectorColor = Color(0xFF00838F),
        gyroVectorColor = Color(0xFF283593),
        gridColor = Color(0x4437474F)
    )
}

@Composable
fun MicrogridTurbineGaugeScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: MicrogridGaugeViewModel = viewModel()
) {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val uiState by viewModel.uiState.collectAsState()

    // Підключаємо акселерометр і гіроскоп на час активності екрана
    DisposableEffect(sensorManager) {
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        viewModel.setGyroAvailability(gyroSensor != null)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val safeEvent = event ?: return
                when (safeEvent.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        if (safeEvent.values.size >= 2) {
                            viewModel.onAccelerometerChanged(safeEvent.values[0], safeEvent.values[1])
                        }
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        if (safeEvent.values.size >= 3) {
                            viewModel.onGyroscopeChanged(safeEvent.values[2])
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        gyroSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val animAccelX by animateFloatAsState(targetValue = uiState.accelX, label = "animAccelX")
    val animAccelY by animateFloatAsState(targetValue = uiState.accelY, label = "animAccelY")
    val animMagXy by animateFloatAsState(targetValue = uiState.xyMagnitude, label = "animMagXy")
    val animGyroZ by animateFloatAsState(targetValue = uiState.gyroZ, label = "animGyroZ")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Векторний індикатор турбіни / ВЕУ (ПЗ №20)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Кастомний Canvas-компонент за даними акселерометра і гіроскопа",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Акселерометр: X = %.2f | Y = %.2f м/с²",
                        animAccelX,
                        animAccelY
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Модуль прискорення в площині XY: %.2f м/с²",
                        animMagXy
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                val gyroNote = if (uiState.isGyroAvailable) "" else " (доступний тестовий імпульс)"
                Text(
                    text = String.format(
                        Locale.US,
                        "Кутова швидкість навколо осі Z: %.2f рад/с%s",
                        animGyroZ,
                        gyroNote
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        MicrogridVectorGauge(
            accelX = animAccelX,
            accelY = animAccelY,
            xyMagnitude = animMagXy,
            gyroZ = animGyroZ,
            palette = uiState.palette,
            vectorScale = uiState.vectorScale,
            strokeWidthPx = uiState.strokeWidthPx,
            showGrid = uiState.showGrid,
            modifier = Modifier.size(230.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Налаштування індикатора",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GaugeColorPalette.entries.forEach { palette ->
                        FilterChip(
                            selected = uiState.palette == palette,
                            onClick = { viewModel.selectPalette(palette) },
                            label = { Text(palette.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = String.format(Locale.US, "Масштаб векторів: %.1fx", uiState.vectorScale),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = uiState.vectorScale,
                    onValueChange = { viewModel.updateVectorScale(it) },
                    valueRange = 0.6f..2.2f
                )

                Text(
                    text = "Товщина ліній: ${uiState.strokeWidthPx.roundToInt()} px",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = uiState.strokeWidthPx,
                    onValueChange = { viewModel.updateStrokeWidth(it) },
                    valueRange = 3f..16f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Показувати координатну сітку",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = uiState.showGrid,
                        onCheckedChange = { viewModel.toggleGrid(it) }
                    )
                }
            }
        }

        Button(
            onClick = { viewModel.triggerTestPulse() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (uiState.isPulseRunning) "Тестовий імпульс виконується..." else "Запустити тестовий імпульс"
            )
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Повернутися в меню")
        }
    }
}

/**
 * Користувацький Canvas-компонент: відображає модуль прискорення в площині XY
 * на круговій шкалі, вектори X та Y і вектор кутової швидкості навколо осі Z.
 */
@Composable
fun MicrogridVectorGauge(
    accelX: Float,
    accelY: Float,
    xyMagnitude: Float,
    gyroZ: Float,
    palette: GaugeColorPalette,
    vectorScale: Float,
    strokeWidthPx: Float,
    showGrid: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = colorsForPalette(palette)

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) * 0.42f

        // Фонове коло та дуга модуля прискорення XY (нормуємо до 20 м/с²)
        drawCircle(
            color = colors.gridColor.copy(alpha = 0.25f),
            radius = radius,
            center = center,
            style = Stroke(width = 2f)
        )

        if (showGrid) {
            drawCircle(
                color = colors.gridColor,
                radius = radius * 0.5f,
                center = center,
                style = Stroke(width = 1.5f)
            )
            drawLine(
                color = colors.gridColor,
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1.5f
            )
            drawLine(
                color = colors.gridColor,
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 1.5f
            )
        }

        val sweepAngle = (xyMagnitude / 20f).coerceIn(0f, 1f) * 360f
        drawArc(
            color = colors.arcColor,
            startAngle = -90f,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
        )

        val unitPxPerAccel = (radius / 12f) * vectorScale

        // Вектор прискорення по осі X
        val endX = Offset(
            x = (center.x + accelX * unitPxPerAccel).coerceIn(center.x - radius, center.x + radius),
            y = center.y
        )
        drawLine(
            color = colors.xVectorColor,
            start = center,
            end = endX,
            strokeWidth = strokeWidthPx * 0.75f,
            cap = StrokeCap.Round
        )
        drawCircle(color = colors.xVectorColor, radius = strokeWidthPx * 0.65f, center = endX)

        // Вектор прискорення по осі Y (вгору на екрані при додатньому Y)
        val endY = Offset(
            x = center.x,
            y = (center.y - accelY * unitPxPerAccel).coerceIn(center.y - radius, center.y + radius)
        )
        drawLine(
            color = colors.yVectorColor,
            start = center,
            end = endY,
            strokeWidth = strokeWidthPx * 0.75f,
            cap = StrokeCap.Round
        )
        drawCircle(color = colors.yVectorColor, radius = strokeWidthPx * 0.65f, center = endY)

        // Вектор кутової швидкості навколо осі Z (напрямок визначається знаком gyroZ)
        val gyroAngleRad = (-gyroZ * 1.6f).toDouble()
        val gyroLength = (radius * 0.72f * (vectorScale / 1.2f)).coerceIn(20f, radius * 0.95f)
        val endGyro = Offset(
            x = center.x + (cos(gyroAngleRad) * gyroLength).toFloat(),
            y = center.y + (sin(gyroAngleRad) * gyroLength).toFloat()
        )
        drawLine(
            color = colors.gyroVectorColor,
            start = center,
            end = endGyro,
            strokeWidth = strokeWidthPx * 0.65f,
            cap = StrokeCap.Round
        )
        drawCircle(color = colors.gyroVectorColor, radius = strokeWidthPx * 0.55f, center = endGyro)

        // Центральний вузол ротора/осі
        drawCircle(
            color = Color(0xFF263238),
            radius = strokeWidthPx * 0.6f,
            center = center
        )
    }
}