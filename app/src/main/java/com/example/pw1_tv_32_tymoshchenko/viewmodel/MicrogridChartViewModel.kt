package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pw1_tv_32_tymoshchenko.model.ChartTimeRange
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridChartPoint
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridChartUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt
import kotlin.random.Random

// Керує даними, статистикою та масштабом графіка мікрогріду через StateFlow
class MicrogridChartViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(
        buildStateForRange(ChartTimeRange.HOURS, seedOffset = 0, zoomScale = 1f)
    )
    val uiState: StateFlow<MicrogridChartUiState> = _uiState.asStateFlow()

    private var refreshCounter = 0

    fun selectTimeRange(range: ChartTimeRange) {
        val currentZoom = _uiState.value.zoomScale
        _uiState.value = buildStateForRange(range, refreshCounter, currentZoom)
    }

    fun refreshData() {
        refreshCounter += 1
        val current = _uiState.value
        _uiState.value = buildStateForRange(current.timeRange, refreshCounter, current.zoomScale)
    }

    fun selectPoint(index: Int?) {
        _uiState.update { it.copy(selectedIndex = index) }
    }

    fun updateZoomScale(scale: Float) {
        _uiState.update { it.copy(zoomScale = scale.coerceIn(1f, 2.5f)) }
    }

    private fun buildStateForRange(
        range: ChartTimeRange,
        seedOffset: Int,
        zoomScale: Float
    ): MicrogridChartUiState {
        val rng = Random(1900 + range.ordinal * 37 + seedOffset * 13)
        val rawPoints = when (range) {
            ChartTimeRange.HOURS -> List(12) { idx ->
                val hour = idx * 2
                val base = 65f + 45f * kotlin.math.sin((idx / 11.0) * Math.PI).toFloat()
                val actual = (base + rng.nextFloat() * 14f - 6f).round1()
                val forecast = (actual + rng.nextFloat() * 12f - 5f).coerceAtLeast(15f).round1()
                MicrogridChartPoint(idx, String.format("%02d:00", hour), actual, forecast)
            }
            ChartTimeRange.DAYS -> (1..7).map { day ->
                val actual = (180f + rng.nextFloat() * 110f).round1()
                val forecast = (actual + rng.nextFloat() * 35f - 15f).coerceAtLeast(80f).round1()
                MicrogridChartPoint(day - 1, "День $day", actual, forecast)
            }
            ChartTimeRange.WEEKS -> (1..4).map { week ->
                val actual = (820f + rng.nextFloat() * 260f).round1()
                val forecast = (actual + rng.nextFloat() * 90f - 40f).coerceAtLeast(500f).round1()
                MicrogridChartPoint(week - 1, "Тижд. $week", actual, forecast)
            }
            ChartTimeRange.NODES -> {
                val names = listOf("СЕС-1", "ВЕС-2", "АКБ-вузол", "Інвертор", "Навантаження")
                val bases = listOf(115f, 95f, 70f, 105f, 88f)
                names.mapIndexed { idx, name ->
                    val actual = (bases[idx] + rng.nextFloat() * 20f - 10f).coerceAtLeast(20f).round1()
                    val forecast = (actual + rng.nextFloat() * 16f - 8f).coerceAtLeast(20f).round1()
                    MicrogridChartPoint(idx, name, actual, forecast)
                }
            }
        }

        val values = rawPoints.map { it.actualPowerKw }
        val avg = if (values.isNotEmpty()) values.average().toFloat().round1() else 0f
        val peak = values.maxOrNull()?.round1() ?: 0f
        val min = values.minOrNull()?.round1() ?: 0f

        return MicrogridChartUiState(
            timeRange = range,
            points = rawPoints,
            averagePowerKw = avg,
            peakPowerKw = peak,
            minPowerKw = min,
            selectedIndex = null,
            zoomScale = zoomScale
        )
    }

    private fun Float.round1(): Float = (this * 10f).roundToInt() / 10f
}