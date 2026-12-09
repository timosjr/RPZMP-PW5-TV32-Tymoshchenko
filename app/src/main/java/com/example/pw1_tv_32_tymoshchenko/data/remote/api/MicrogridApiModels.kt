package com.example.pw1_tv_32_tymoshchenko.data.remote.api

import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem
import com.google.gson.annotations.SerializedName

/**
 * DTO-модель запису мікрогріду для серіалізації/десеріалізації JSON через Gson.
 * Анотації @SerializedName гарантують стабільний мапінг JSON-полів незалежно від рефакторингу Kotlin-властивостей.
 */
data class MicrogridForecastDto(
    @SerializedName("id")
    val id: Int,
    @SerializedName("day_or_slot")
    val dayOrSlot: String,
    @SerializedName("station_name")
    val stationName: String,
    @SerializedName("nominal_power_kw")
    val nominalPowerKw: Double,
    @SerializedName("inverter_efficiency_percent")
    val inverterEfficiencyPercent: Double,
    @SerializedName("effective_generation_kw")
    val effectiveGenerationKw: Double,
    @SerializedName("load_kw")
    val loadKw: Double
) {
    fun toDomain(): MicrogridForecastItem = MicrogridForecastItem(
        id = id,
        dayOrSlot = dayOrSlot,
        stationName = stationName,
        nominalPowerKw = nominalPowerKw,
        inverterEfficiencyPercent = inverterEfficiencyPercent,
        effectiveGenerationKw = effectiveGenerationKw,
        loadKw = loadKw
    )

    companion object {
        fun fromDomain(item: MicrogridForecastItem): MicrogridForecastDto = MicrogridForecastDto(
            id = item.id,
            dayOrSlot = item.dayOrSlot,
            stationName = item.stationName,
            nominalPowerKw = item.nominalPowerKw,
            inverterEfficiencyPercent = item.inverterEfficiencyPercent,
            effectiveGenerationKw = item.effectiveGenerationKw,
            loadKw = item.loadKw
        )
    }
}

/**
 * Обгортка відповіді REST API зі списком записів та метаданими (якщо сервер повертає об'єкт).
 */
data class MicrogridForecastsResponse(
    @SerializedName("items")
    val items: List<MicrogridForecastDto> = emptyList(),
    @SerializedName("source")
    val source: String? = null
)