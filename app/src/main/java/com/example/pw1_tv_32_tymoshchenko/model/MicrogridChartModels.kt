package com.example.pw1_tv_32_tymoshchenko.model

enum class ChartTimeRange(val label: String) {
    HOURS("Години"),
    DAYS("Дні"),
    WEEKS("Тижні"),
    NODES("Вузли ВДЕ")
}

data class MicrogridChartPoint(
    val index: Int,
    val label: String,
    val actualPowerKw: Float,
    val forecastPowerKw: Float
)

data class MicrogridChartUiState(
    val timeRange: ChartTimeRange = ChartTimeRange.HOURS,
    val points: List<MicrogridChartPoint> = emptyList(),
    val averagePowerKw: Float = 0f,
    val peakPowerKw: Float = 0f,
    val minPowerKw: Float = 0f,
    val selectedIndex: Int? = null,
    val zoomScale: Float = 1f
)