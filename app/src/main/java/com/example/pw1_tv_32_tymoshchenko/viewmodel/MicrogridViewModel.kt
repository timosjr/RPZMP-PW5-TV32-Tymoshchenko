package com.example.pw1_tv_32_tymoshchenko.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pw1_tv_32_tymoshchenko.data.local.LocalMicrogridDataSource
import com.example.pw1_tv_32_tymoshchenko.data.remote.RemoteMicrogridDataSource
import com.example.pw1_tv_32_tymoshchenko.error.MicrogridErrorHandler
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridCalculator
import com.example.pw1_tv_32_tymoshchenko.data.local.MicrogridEntity
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridRepository
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridForecastRepository
import com.example.pw1_tv_32_tymoshchenko.data.repository.MicrogridSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

data class MicrogridUiState(
    val stationName: String = "",
    val powerInput: String = "",
    val efficiencyInput: String = "",
    val loadInput: String = "",
    val effectivePower: Double = 0.0,
    val energyBalance: Double = 0.0,
    val isLoading: Boolean = false,
    val statusMessage: String = "",
    val isCalculationComplete: Boolean = false
)

data class MicrogridForecastBoardState(
    val items: List<MicrogridForecastItem> = emptyList(),
    val latestForecast: MicrogridForecastItem = MicrogridForecastItem(
        id = 1,
        dayOrSlot = "2026-11-24",
        stationName = "СЕС + АКБ Мікрогрід №19",
        nominalPowerKw = 20.0,
        inverterEfficiencyPercent = 95.0,
        effectiveGenerationKw = 19.0,
        loadKw = 13.5
    ),
    val summary: MicrogridSummary = MicrogridSummary(),
    val searchQuery: String = "",
    val sortDescending: Boolean = true,
    val isLoading: Boolean = false,
    val syncStatusMessage: String = "",
    val operationStatus: String = "Очікування запиту",
    val errorLog: List<String> = emptyList(),
    val snackbarMessage: String? = null,
    val validationError: String? = null
)

class MicrogridViewModel : ViewModel() {
    private val calculator = MicrogridCalculator()
    private val localDataSource = LocalMicrogridDataSource()
    private val remoteDataSource = RemoteMicrogridDataSource()
    private var errorHandler = MicrogridErrorHandler(appContext = null)
    private var forecastRepository = MicrogridForecastRepository(
        localDataSource = localDataSource,
        remoteDataSource = remoteDataSource
    )

    private val _uiState = MutableStateFlow(MicrogridUiState())
    val uiState: StateFlow<MicrogridUiState> = _uiState.asStateFlow()

    private val _boardState = MutableStateFlow(MicrogridForecastBoardState())
    val boardState: StateFlow<MicrogridForecastBoardState> = _boardState.asStateFlow()

    init {
        refreshVisibleList(isFromCache = true)
    }

    /**
     * Підключає контекст застосунку для файлового журналу помилок та перевірки мережі
     * без необхідності використання AndroidViewModel.
     */
    fun attachContext(context: Context) {
        val appCtx = context.applicationContext
        errorHandler = MicrogridErrorHandler(appCtx)
        _boardState.update { it.copy(errorLog = errorHandler.readPersistedLogLines()) }
    }

    fun updateStationName(name: String) {
        _uiState.update { it.copy(stationName = name) }
    }

    fun updatePowerInput(power: String) {
        _uiState.update { it.copy(powerInput = power) }
    }

    fun updateEfficiencyInput(efficiency: String) {
        _uiState.update { it.copy(efficiencyInput = efficiency) }
    }

    fun updateLoadInput(load: String) {
        _uiState.update { it.copy(loadInput = load) }
    }

    fun clearValidationError() {
        _boardState.update { it.copy(validationError = null) }
    }

    fun consumeSnackbarMessage() {
        _boardState.update { it.copy(snackbarMessage = null) }
    }

    fun clearErrorLog() {
        errorHandler.clearPersistedLog()
        _boardState.update {
            it.copy(
                errorLog = emptyList(),
                operationStatus = "Журнал помилок очищено"
            )
        }
    }

    /**
     * Заглушка перевірки розрахунку/даних калькулятора мікрогріду з ретраями
     * та імітацією помилок HTTP 404 / HTTP 500 без звернення до неіснуючого бекенду.
     */
    fun requestMicrogridStubCheck(simulateErrorCode: Int? = null) {
        if (simulateErrorCode == null && !errorHandler.hasActiveInternetConnection()) {
            val offlineInfo = errorHandler.handle(
                throwable = UnknownHostException("Відсутнє з'єднання з мережею"),
                contextTag = "MicrogridStubCheck"
            )
            _boardState.update {
                it.copy(
                    isLoading = false,
                    operationStatus = "Збій: немає з'єднання з інтернетом",
                    syncStatusMessage = offlineInfo.userMessage,
                    errorLog = errorHandler.readPersistedLogLines(),
                    snackbarMessage = offlineInfo.userMessage
                )
            }
            return
        }

        _boardState.update {
            it.copy(
                isLoading = true,
                operationStatus = when (simulateErrorCode) {
                    404 -> "Перевірка запиту калькулятора (імітація HTTP 404)..."
                    500 -> "Повторні спроби запиту до сервісу (імітація HTTP 500)..."
                    else -> "Виконання заглушки розрахунку мікрогріду (retry)..."
                }
            )
        }

        viewModelScope.launch {
            if (simulateErrorCode != null) {
                delay(250.milliseconds)
                val errorInfo = errorHandler.handle(
                    throwable = IOException("HTTP $simulateErrorCode: Імітована помилка сервісу мікрогріду"),
                    contextTag = "MicrogridErrorSim",
                    simulatedHttpCode = simulateErrorCode
                )
                val statusText = when (simulateErrorCode) {
                    404 -> "Збій під час перевірки помилки HTTP 404"
                    500 -> "Збій після повторних спроб (HTTP 500)"
                    else -> "Збій перевірки: ${errorInfo.codeLabel}"
                }
                _boardState.update {
                    it.copy(
                        isLoading = false,
                        operationStatus = statusText,
                        syncStatusMessage = errorInfo.userMessage,
                        errorLog = errorHandler.readPersistedLogLines(),
                        snackbarMessage = errorInfo.userMessage
                    )
                }
                return@launch
            }

            // Заглушка з 2-ю успішною спробою після тимчасового збою
            delay(250.milliseconds)
            errorHandler.handle(
                throwable = IOException("Тимчасова затримка відповіді заглушки мікрогріду"),
                contextTag = "MicrogridStubRetry"
            )
            delay(250.milliseconds)

            val nominal = _uiState.value.powerInput.replace(',', '.').toDoubleOrNull()
                ?.takeIf { it > 0.0 } ?: 20.0
            val efficiency = _uiState.value.efficiencyInput.replace(',', '.').toDoubleOrNull()
                ?.takeIf { it in 1.0..100.0 } ?: 95.0
            val load = _uiState.value.loadInput.replace(',', '.').toDoubleOrNull()
                ?.takeIf { it >= 0.0 } ?: 13.5
            val station = _uiState.value.stationName.trim().ifBlank { "СЕС + АКБ Мікрогрід №19" }

            val effGen = calculator.calculateEffectivePower(nominal.toInt(), efficiency.toInt())
            val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

            val stubItem = MicrogridForecastItem(
                id = (_boardState.value.items.maxOfOrNull { it.id } ?: 0) + 1,
                dayOrSlot = todayDate,
                stationName = station,
                nominalPowerKw = nominal,
                inverterEfficiencyPercent = efficiency,
                effectiveGenerationKw = effGen,
                loadKw = load
            )

            val statusText = "Дані заглушки отримано. Спроба № 2"
            _boardState.update {
                it.copy(
                    isLoading = false,
                    latestForecast = stubItem,
                    operationStatus = statusText,
                    syncStatusMessage = statusText,
                    errorLog = errorHandler.readPersistedLogLines()
                )
            }
        }
    }

    fun performCalculation() {
        val currentState = _uiState.value
        val cleanStation = currentState.stationName.trim()
        val nominalPower = currentState.powerInput.replace(',', '.').toDoubleOrNull()
        val efficiency = currentState.efficiencyInput.replace(',', '.').toDoubleOrNull()
        val load = currentState.loadInput.replace(',', '.').toDoubleOrNull()

        val errorMsg = validateParameters(
            stationName = cleanStation,
            nominalPowerKw = nominalPower,
            inverterEfficiencyPercent = efficiency,
            loadKw = load
        )
        if (errorMsg != null) {
            errorHandler.handle(IllegalArgumentException(errorMsg), contextTag = "CalculatorValidation")
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusMessage = "Помилка вводу: $errorMsg",
                    isCalculationComplete = false
                )
            }
            _boardState.update { it.copy(errorLog = errorHandler.readPersistedLogLines()) }
            return
        }

        val validNominal = nominalPower!!
        val validEfficiency = efficiency!!
        val validLoad = load!!

        _uiState.update {
            it.copy(
                isLoading = true,
                statusMessage = "Обчислення енергобалансу..."
            )
        }

        viewModelScope.launch {
            delay(500.milliseconds)
            val effPower = calculator.calculateEffectivePower(validNominal.toInt(), validEfficiency.toInt())
            val balance = calculator.calculateEnergyBalance(effPower, validLoad)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    effectivePower = effPower,
                    energyBalance = balance,
                    statusMessage = "Розрахунок завершено та додано до репозиторію",
                    isCalculationComplete = true
                )
            }

            val nextId = (_boardState.value.items.maxOfOrNull { it.id } ?: 0) + 1
            val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val forecastItem = MicrogridForecastItem(
                id = nextId,
                dayOrSlot = todayDate,
                stationName = cleanStation,
                nominalPowerKw = validNominal,
                inverterEfficiencyPercent = validEfficiency,
                effectiveGenerationKw = effPower,
                loadKw = validLoad
            )
            forecastRepository.addForecast(forecastItem)
            refreshVisibleList(
                isFromCache = true,
                statusMsg = "Додано розрахунок #$nextId до репозиторію",
                operationMsg = "Розрахунок збережено. Спроба № 1",
                latestForecastOverride = forecastItem
            )
        }
    }

    fun saveCurrentRecord(repository: MicrogridRepository) {
        viewModelScope.launch {
            val entity = MicrogridEntity(
                stationName = _uiState.value.stationName.trim(),
                nominalPower = _uiState.value.powerInput.replace(',', '.').toDoubleOrNull() ?: 0.0,
                efficiency = _uiState.value.efficiencyInput.replace(',', '.').toDoubleOrNull() ?: 0.0,
                load = _uiState.value.loadInput.replace(',', '.').toDoubleOrNull() ?: 0.0,
                effectivePower = _uiState.value.effectivePower,
                energyBalance = _uiState.value.energyBalance
            )
            repository.insert(entity)
        }
    }

    fun syncWithRemote(forceRefresh: Boolean = true) {
        _boardState.update {
            it.copy(
                isLoading = true,
                syncStatusMessage = "Синхронізація репозиторію мікрогріду..."
            )
        }
        viewModelScope.launch {
            delay(300.milliseconds)
            val currentItems = forecastRepository.filterForecasts(_boardState.value.searchQuery)
            refreshVisibleList(
                isFromCache = !forceRefresh,
                statusMsg = "Локальний репозиторій актуальний (${currentItems.size} записів)",
                operationMsg = "Синхронізація завершена. Спроба № 1"
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _boardState.update { it.copy(searchQuery = query) }
        refreshVisibleList(isFromCache = _boardState.value.summary.isFromCache)
    }

    fun toggleSortOrder() {
        _boardState.update { it.copy(sortDescending = !it.sortDescending) }
        refreshVisibleList(isFromCache = _boardState.value.summary.isFromCache)
    }

    fun addNewForecast(
        dayOrSlot: String,
        stationName: String,
        nominalPowerKw: Double?,
        inverterEfficiencyPercent: Double?,
        loadKw: Double?
    ): Boolean {
        val cleanStation = stationName.trim()
        val errorMsg = validateParameters(
            stationName = cleanStation,
            nominalPowerKw = nominalPowerKw,
            inverterEfficiencyPercent = inverterEfficiencyPercent,
            loadKw = loadKw
        )
        if (errorMsg != null) {
            _boardState.update { it.copy(validationError = errorMsg) }
            return false
        }

        val validNominal = nominalPowerKw!!
        val validEfficiency = inverterEfficiencyPercent!!
        val validLoad = loadKw!!
        val effGeneration = calculator.calculateEffectivePower(
            nominalPower = validNominal.toInt(),
            efficiency = validEfficiency.toInt()
        )

        viewModelScope.launch {
            val nextId = (_boardState.value.items.maxOfOrNull { it.id } ?: 0) + 1
            val newItem = MicrogridForecastItem(
                id = nextId,
                dayOrSlot = dayOrSlot.trim().ifEmpty { "2026-11-24" },
                stationName = cleanStation,
                nominalPowerKw = validNominal,
                inverterEfficiencyPercent = validEfficiency,
                effectiveGenerationKw = effGeneration,
                loadKw = validLoad
            )
            forecastRepository.addForecast(newItem)
            refreshVisibleList(
                isFromCache = true,
                statusMsg = "Збережено запис #${newItem.id}",
                operationMsg = "Запис додано. Спроба № 1",
                latestForecastOverride = newItem
            )
        }
        return true
    }

    fun updateForecast(
        existingItem: MicrogridForecastItem,
        dayOrSlot: String,
        stationName: String,
        nominalPowerKw: Double?,
        inverterEfficiencyPercent: Double?,
        loadKw: Double?
    ): Boolean {
        val cleanStation = stationName.trim()
        val errorMsg = validateParameters(
            stationName = cleanStation,
            nominalPowerKw = nominalPowerKw,
            inverterEfficiencyPercent = inverterEfficiencyPercent,
            loadKw = loadKw
        )
        if (errorMsg != null) {
            _boardState.update { it.copy(validationError = errorMsg) }
            return false
        }

        val validNominal = nominalPowerKw!!
        val validEfficiency = inverterEfficiencyPercent!!
        val validLoad = loadKw!!
        val effGeneration = calculator.calculateEffectivePower(
            nominalPower = validNominal.toInt(),
            efficiency = validEfficiency.toInt()
        )

        val updatedItem = existingItem.copy(
            dayOrSlot = dayOrSlot.trim().ifEmpty { existingItem.dayOrSlot },
            stationName = cleanStation,
            nominalPowerKw = validNominal,
            inverterEfficiencyPercent = validEfficiency,
            effectiveGenerationKw = effGeneration,
            loadKw = validLoad
        )

        viewModelScope.launch {
            forecastRepository.updateForecast(updatedItem)
            refreshVisibleList(
                isFromCache = true,
                statusMsg = "Оновлено запис #${updatedItem.id}",
                operationMsg = "Запис оновлено. Спроба № 1",
                latestForecastOverride = updatedItem
            )
        }
        return true
    }

    fun deleteForecast(id: Int) {
        viewModelScope.launch {
            forecastRepository.deleteForecast(id)
            refreshVisibleList(
                isFromCache = true,
                statusMsg = "Видалено запис #$id",
                operationMsg = "Запис видалено. Спроба № 1"
            )
        }
    }

    private fun validateParameters(
        stationName: String,
        nominalPowerKw: Double?,
        inverterEfficiencyPercent: Double?,
        loadKw: Double?
    ): String? {
        if (stationName.isEmpty()) {
            return "Вкажіть назву об'єкта або мікрогріду"
        }
        if (nominalPowerKw == null || nominalPowerKw <= 0.0) {
            return "Номінальна потужність має бути більшою за 0 кВт"
        }
        if (inverterEfficiencyPercent == null || inverterEfficiencyPercent !in 1.0..100.0) {
            return "ККД інвертора має бути в межах від 1% до 100%"
        }
        if (loadKw == null || loadKw < 0.0) {
            return "Навантаження не може бути від'ємним"
        }
        return null
    }

    private fun refreshVisibleList(
        isFromCache: Boolean,
        statusMsg: String? = null,
        operationMsg: String? = null,
        latestForecastOverride: MicrogridForecastItem? = null
    ) {
        val currentQuery = _boardState.value.searchQuery
        val descending = _boardState.value.sortDescending

        val filtered = forecastRepository.filterForecasts(currentQuery)
        val sorted = if (descending) {
            filtered.sortedByDescending { it.balanceKw }
        } else {
            filtered.sortedBy { it.balanceKw }
        }
        val summary = forecastRepository.calculateSummary(sorted, isFromCache = isFromCache)

        _boardState.update {
            it.copy(
                items = sorted,
                latestForecast = latestForecastOverride ?: sorted.firstOrNull() ?: it.latestForecast,
                summary = summary,
                isLoading = false,
                syncStatusMessage = statusMsg ?: it.syncStatusMessage,
                operationStatus = operationMsg ?: it.operationStatus
            )
        }
    }
}