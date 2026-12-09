package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Стан екрана асинхронного моніторингу мікрогріду з ВДЕ (ПЗ №13, просунутий рівень).
 */
data class MicrogridStreamUiState(
    val calibratedGenerationKw: Float = 0f,
    val loadKw: Float = 0f,
    val batteryForecastKw: Float = 0f,
    val netBalanceKw: Float = 0f,
    val statusMessage: String = "Очікування телеметрії мікрогріду...",
    val isError: Boolean = false,
    val isSensorDisconnected: Boolean = false,
    val retryCount: Int = 0,
    val filteredOutCount: Int = 0
)

class MicrogridStreamViewModel : ViewModel() {

    // Прапорець активного збою датчика: заморожує потоки до натискання "Повторне підключення"
    private val sensorFaultActive = MutableStateFlow(false)

    // Лічильник спроб відновлення зв'язку
    private val reconnectAttempts = MutableStateFlow(0)

    // Лічильник відсіяних значень (нижче порогу стабільної генерації)
    private val _filteredCount = MutableStateFlow(0)

    private val _uiState = MutableStateFlow(MicrogridStreamUiState())
    val uiState: StateFlow<MicrogridStreamUiState> = _uiState.asStateFlow()

    /**
     * Потік 1: телеметрія генерації ВДЕ (СЕС + ВЕС) та поточного навантаження.
     * Під час збою (sensorFaultActive = true) призупиняє генерацію нових даних.
     */
    private val generationTelemetryFlow: Flow<Pair<Float, Float>> = flow {
        while (true) {
            delay(1000L)
            if (!sensorFaultActive.value) {
                val rawGeneration = Random.nextFloat() * 160f
                val rawLoad = 45f + Random.nextFloat() * 85f
                emit(rawGeneration to rawLoad)
            }
        }
    }
        .map { (rawGen, load) ->
            (rawGen * 1.04f) to load
        }
        .filter { (calibratedGen, _) ->
            if (sensorFaultActive.value) return@filter false
            val passed = calibratedGen >= 20f
            if (!passed) {
                _filteredCount.update { it + 1 }
            }
            passed
        }
        .catch { e ->
            _uiState.update {
                it.copy(
                    isError = true,
                    statusMessage = "Критичний збій потоку: ${e.message}"
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0f to 0f
        )

    /**
     * Потік 2: асинхронний потік прогнозу балансу/потужності накопичувача (АКБ).
     * Під час збою також призупиняється, щоб усі показники залишалися зафіксованими.
     */
    private val batteryForecastFlow: Flow<Float> = flow {
        while (true) {
            delay(1500L)
            if (!sensorFaultActive.value) {
                val forecast = -20f + Random.nextFloat() * 80f
                emit(forecast)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = 0f
    )

    init {
        observeMicrogridStreams()
    }

    private fun observeMicrogridStreams() {
        viewModelScope.launch {
            combine(
                generationTelemetryFlow,
                batteryForecastFlow,
                sensorFaultActive,
                reconnectAttempts,
                _filteredCount
            ) { (calibratedGen, load), forecast, hasFault, attempts, filtered ->
                if (hasFault) {
                    val previous = _uiState.value
                    previous.copy(
                        statusMessage = "Втрата зв'язку з контролером шини ВДЕ. Потрібне повторне підключення",
                        isError = true,
                        isSensorDisconnected = true,
                        retryCount = attempts,
                        filteredOutCount = filtered
                    )
                } else {
                    val netBalance = calibratedGen + forecast - load
                    MicrogridStreamUiState(
                        calibratedGenerationKw = calibratedGen,
                        loadKw = load,
                        batteryForecastKw = forecast,
                        netBalanceKw = netBalance,
                        statusMessage = if (attempts > 0) {
                            "Зв'язок відновлено (спроба #$attempts). Телеметрію об'єднано"
                        } else {
                            "Телеметрію отримано та об'єднано"
                        },
                        isError = false,
                        isSensorDisconnected = false,
                        retryCount = attempts,
                        filteredOutCount = filtered
                    )
                }
            }.collect { combinedState ->
                _uiState.value = combinedState
            }
        }
    }

    /**
     * Імітує збій датчика телеметрії та заморожує показники до натискання "Повторне підключення".
     */
    fun simulateSensorFault() {
        sensorFaultActive.value = true
    }

    /**
     * Виконує повторне підключення датчика та відновлює подачу телеметрії.
     */
    fun reconnectSensor() {
        reconnectAttempts.update { it + 1 }
        sensorFaultActive.value = false
    }
}