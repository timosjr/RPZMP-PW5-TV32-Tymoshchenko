package com.example.pw1_tv_32_tymoshchenko.model

/**
 * Модель запису/прогнозу мікрогріду (Варіант 19), узгоджена з параметрами калькулятора.
 */
data class MicrogridForecastItem(
    val id: Int,
    val dayOrSlot: String,
    val stationName: String,
    val nominalPowerKw: Double,
    val inverterEfficiencyPercent: Double,
    val effectiveGenerationKw: Double,
    val loadKw: Double
) {
    val balanceKw: Double
        get() = effectiveGenerationKw - loadKw
}