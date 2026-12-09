package com.example.pw1_tv_32_tymoshchenko.model

/**
 * Модель енергетичного об'єкта мікрогріду з відновлюваними джерелами (Варіант 19, ПЗ №14).
 */
data class MicrogridSiteItem(
    val id: Int,
    val name: String,
    val type: String,
    val status: String,
    val description: String,
    val forecastPowerKw: Double,
    val operatingParamLabel: String,
    val latitude: Double,
    val longitude: Double
)