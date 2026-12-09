package com.example.pw1_tv_32_tymoshchenko.model

import android.hardware.Sensor

/**
 * Категорії телеметричних/пристроєвих сенсорів, адаптовані під моніторинг мікрогріду з ВДЕ.
 */
enum class MicrogridSensorKind(
    val id: String,
    val title: String,
    val roleDescription: String,
    val unit: String,
    val sensorType: Int,
    val minValidValue: Float,
    val maxValidValue: Float,
    val scaleMaxValue: Float
) {
    INVERTER_VIBRATION(
        id = "inverter_vibration",
        title = "Вібрація інвертора / ВЕУ",
        roleDescription = "Модуль прискорення за 3 осями (оцінка вібростану вузла)",
        unit = "м/с²",
        sensorType = Sensor.TYPE_ACCELEROMETER,
        minValidValue = 0f,
        maxValidValue = 60f,
        scaleMaxValue = 25f
    ),
    SOLAR_IRRADIANCE_LUX(
        id = "solar_lux",
        title = "Освітленість СЕС-поля",
        roleDescription = "Датчик освітленості (індикатор сонячної інсоляції)",
        unit = "лк",
        sensorType = Sensor.TYPE_LIGHT,
        minValidValue = 0f,
        maxValidValue = 120_000f,
        scaleMaxValue = 40_000f
    ),
    AMBIENT_TEMP(
        id = "ambient_temp",
        title = "Температура блоку / середовища",
        roleDescription = "Датчик температури навколишнього середовища",
        unit = "°C",
        sensorType = Sensor.TYPE_AMBIENT_TEMPERATURE,
        minValidValue = -45f,
        maxValidValue = 95f,
        scaleMaxValue = 60f
    ),
    BAROMETRIC_PRESSURE(
        id = "baro_pressure",
        title = "Атмосферний тиск (ВДЕ-вузол)",
        roleDescription = "Барометричний тиск для погодного контексту ВДЕ",
        unit = "гПа",
        sensorType = Sensor.TYPE_PRESSURE,
        minValidValue = 700f,
        maxValidValue = 1150f,
        scaleMaxValue = 1100f
    )
}

enum class SensorThresholdFilter(val label: String) {
    ALL("Усі"),
    ABOVE_THRESHOLD("Вище порога"),
    WITHIN_THRESHOLD("У межах порога")
}

enum class SensorSortOrder(val label: String) {
    NAME("Назва"),
    DESCENDING("Спадання"),
    ASCENDING("Зростання")
}

enum class SensorReadingStatus {
    UNAVAILABLE,
    WAITING_DATA,
    NORMAL,
    THRESHOLD_EXCEEDED
}

data class MicrogridSensorReading(
    val kind: MicrogridSensorKind,
    val isAvailable: Boolean,
    val rawValue: Float? = null,
    val smoothedValue: Float? = null,
    val rejectedCount: Int = 0,
    val status: SensorReadingStatus = if (isAvailable) SensorReadingStatus.WAITING_DATA else SensorReadingStatus.UNAVAILABLE
)

data class MicrogridSensorUiState(
    val readings: List<MicrogridSensorReading> = emptyList(),
    val selectedSensorIds: Set<String> = MicrogridSensorKind.entries.map { it.id }.toSet(),
    val warningThreshold: Float = 25f,
    val thresholdFilter: SensorThresholdFilter = SensorThresholdFilter.ALL,
    val sortOrder: SensorSortOrder = SensorSortOrder.NAME,
    val totalRejectedReadings: Int = 0
)