package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.hypot

enum class GaugeColorPalette(val label: String) {
    CLASSIC("Класична"),
    THERMAL("Термальна"),
    CONTRAST("Контрастна")
}

data class MicrogridGaugeUiState(
    val accelX: Float = 0f,
    val accelY: Float = 9.81f,
    val xyMagnitude: Float = 9.81f,
    val gyroZ: Float = 0f,
    val isGyroAvailable: Boolean = false,
    val palette: GaugeColorPalette = GaugeColorPalette.CLASSIC,
    val vectorScale: Float = 1.2f,
    val strokeWidthPx: Float = 8f,
    val showGrid: Boolean = true,
    val isPulseRunning: Boolean = false
)

/**
 * Управляє даними акселерометра і гіроскопа, згладжує показники та керує
 * параметрами візуалізації кастомного індикатора турбіни/ВЕУ мікрогріду (ПЗ №20).
 */
class MicrogridGaugeViewModel : ViewModel() {

    private val accelAlpha = 0.25f
    private var pulseJob: Job? = null

    private val _uiState = MutableStateFlow(MicrogridGaugeUiState())
    val uiState: StateFlow<MicrogridGaugeUiState> = _uiState.asStateFlow()

    fun setGyroAvailability(available: Boolean) {
        _uiState.update { it.copy(isGyroAvailable = available) }
    }

    fun onAccelerometerChanged(x: Float, y: Float) {
        if (x.isNaN() || y.isNaN() || x.isInfinite() || y.isInfinite()) return
        if (x !in -50f..50f || y !in -50f..50f) return

        _uiState.update { state ->
            val smoothX = state.accelX + accelAlpha * (x - state.accelX)
            val smoothY = state.accelY + accelAlpha * (y - state.accelY)
            val magXy = hypot(smoothX.toDouble(), smoothY.toDouble()).toFloat()
            state.copy(
                accelX = smoothX,
                accelY = smoothY,
                xyMagnitude = magXy
            )
        }
    }

    fun onGyroscopeChanged(z: Float) {
        if (z.isNaN() || z.isInfinite() || z !in -30f..30f) return
        _uiState.update { state ->
            if (state.isPulseRunning) state else state.copy(gyroZ = z)
        }
    }

    fun selectPalette(palette: GaugeColorPalette) {
        _uiState.update { it.copy(palette = palette) }
    }

    fun updateVectorScale(scale: Float) {
        _uiState.update { it.copy(vectorScale = scale.coerceIn(0.6f, 2.2f)) }
    }

    fun updateStrokeWidth(widthPx: Float) {
        _uiState.update { it.copy(strokeWidthPx = widthPx.coerceIn(3f, 16f)) }
    }

    fun toggleGrid(show: Boolean) {
        _uiState.update { it.copy(showGrid = show) }
    }

    /**
     * Запускає послідовність демонстраційних значень кутової швидкості навколо осі Z
     * для перевірки плавної анімації векторного індикатора турбіни/ВЕУ.
     */
    fun triggerTestPulse() {
        pulseJob?.cancel()
        pulseJob = viewModelScope.launch {
            _uiState.update { it.copy(isPulseRunning = true) }
            val sequence = listOf(0.45f, 1.15f, -0.85f, 0.36f, 0f)
            for (value in sequence) {
                _uiState.update { it.copy(gyroZ = value) }
                delay(450L)
            }
            _uiState.update { it.copy(isPulseRunning = false) }
        }
    }
}