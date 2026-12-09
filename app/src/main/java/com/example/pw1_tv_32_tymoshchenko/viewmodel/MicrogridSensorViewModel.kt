package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSensorKind
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSensorReading
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSensorUiState
import com.example.pw1_tv_32_tymoshchenko.model.SensorReadingStatus
import com.example.pw1_tv_32_tymoshchenko.model.SensorSortOrder
import com.example.pw1_tv_32_tymoshchenko.model.SensorThresholdFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.sqrt

/**
 * Управляє станом сенсорів мікрогріду: перевіряє коректність значень,
 * застосовує експоненційне згладжування та формує відфільтрований/відсортований список.
 */
class MicrogridSensorViewModel : ViewModel() {

    private val smoothingAlpha: Float = 0.28f

    private val rawStateByKind = MutableStateFlow(
        MicrogridSensorKind.entries.associateWith { kind: MicrogridSensorKind ->
            MicrogridSensorReading(
                kind = kind,
                isAvailable = false,
                status = SensorReadingStatus.UNAVAILABLE
            )
        }
    )

    private val _uiState: MutableStateFlow<MicrogridSensorUiState> =
        MutableStateFlow(MicrogridSensorUiState())
    val uiState: StateFlow<MicrogridSensorUiState> = _uiState.asStateFlow()

    init {
        recomputeUiState()
    }

    fun registerAvailableSensors(availableTypes: Set<Int>) {
        val currentThreshold: Float = _uiState.value.warningThreshold
        rawStateByKind.update { current: Map<MicrogridSensorKind, MicrogridSensorReading> ->
            current.mapValues { (kind: MicrogridSensorKind, reading: MicrogridSensorReading) ->
                val available: Boolean = kind.sensorType in availableTypes
                val smoothed: Float? = reading.smoothedValue
                val nextStatus: SensorReadingStatus = when {
                    !available -> SensorReadingStatus.UNAVAILABLE
                    smoothed == null -> SensorReadingStatus.WAITING_DATA
                    smoothed > currentThreshold -> SensorReadingStatus.THRESHOLD_EXCEEDED
                    else -> SensorReadingStatus.NORMAL
                }
                reading.copy(isAvailable = available, status = nextStatus)
            }
        }
        recomputeUiState()
    }

    fun onSensorValuesChanged(sensorType: Int, values: FloatArray) {
        val kind: MicrogridSensorKind =
            MicrogridSensorKind.entries.firstOrNull { it.sensorType == sensorType } ?: return

        val extractedValue: Float = when (kind) {
            MicrogridSensorKind.INVERTER_VIBRATION -> {
                if (values.size < 3) return
                sqrt(values[0] * values[0] + values[1] * values[1] + values[2] * values[2])
            }
            else -> {
                if (values.isEmpty()) return
                values[0]
            }
        }

        val isValid: Boolean = !extractedValue.isNaN() &&
                !extractedValue.isInfinite() &&
                extractedValue >= kind.minValidValue &&
                extractedValue <= kind.maxValidValue

        val currentThreshold: Float = _uiState.value.warningThreshold

        rawStateByKind.update { current: Map<MicrogridSensorKind, MicrogridSensorReading> ->
            val prev: MicrogridSensorReading = current[kind]
                ?: MicrogridSensorReading(kind = kind, isAvailable = true)

            if (!isValid) {
                val updatedRejected: Int = prev.rejectedCount + 1
                _uiState.update { state: MicrogridSensorUiState ->
                    state.copy(totalRejectedReadings = state.totalRejectedReadings + 1)
                }
                current + (kind to prev.copy(rejectedCount = updatedRejected))
            } else {
                val prevSmooth: Float? = prev.smoothedValue
                val nextSmoothed: Float = if (prevSmooth != null) {
                    prevSmooth + smoothingAlpha * (extractedValue - prevSmooth)
                } else {
                    extractedValue
                }

                val status: SensorReadingStatus = if (nextSmoothed > currentThreshold) {
                    SensorReadingStatus.THRESHOLD_EXCEEDED
                } else {
                    SensorReadingStatus.NORMAL
                }

                current + (
                        kind to prev.copy(
                            isAvailable = true,
                            rawValue = extractedValue,
                            smoothedValue = nextSmoothed,
                            status = status
                        )
                        )
            }
        }
        recomputeUiState()
    }

    fun toggleSensorSelection(sensorId: String) {
        _uiState.update { state: MicrogridSensorUiState ->
            val updated: MutableSet<String> = state.selectedSensorIds.toMutableSet()
            if (sensorId in updated) {
                if (updated.size > 1) updated.remove(sensorId)
            } else {
                updated.add(sensorId)
            }
            state.copy(selectedSensorIds = updated)
        }
        recomputeUiState()
    }

    fun updateThreshold(newThreshold: Float) {
        _uiState.update { state: MicrogridSensorUiState ->
            state.copy(warningThreshold = newThreshold)
        }
        recomputeUiState()
    }

    fun updateFilter(filter: SensorThresholdFilter) {
        _uiState.update { state: MicrogridSensorUiState ->
            state.copy(thresholdFilter = filter)
        }
        recomputeUiState()
    }

    fun updateSortOrder(order: SensorSortOrder) {
        _uiState.update { state: MicrogridSensorUiState ->
            state.copy(sortOrder = order)
        }
        recomputeUiState()
    }

    private fun recomputeUiState() {
        val snapshotByKind: Map<MicrogridSensorKind, MicrogridSensorReading> = rawStateByKind.value
        _uiState.update { state: MicrogridSensorUiState ->
            val threshold: Float = state.warningThreshold
            val filtered: List<MicrogridSensorReading> = snapshotByKind.values
                .filter { reading: MicrogridSensorReading -> reading.kind.id in state.selectedSensorIds }
                .map { reading: MicrogridSensorReading ->
                    val smoothed: Float? = reading.smoothedValue
                    val updatedStatus: SensorReadingStatus = when {
                        !reading.isAvailable -> SensorReadingStatus.UNAVAILABLE
                        smoothed == null -> SensorReadingStatus.WAITING_DATA
                        smoothed > threshold -> SensorReadingStatus.THRESHOLD_EXCEEDED
                        else -> SensorReadingStatus.NORMAL
                    }
                    reading.copy(status = updatedStatus)
                }
                .filter { reading: MicrogridSensorReading ->
                    val smoothed: Float? = reading.smoothedValue
                    when (state.thresholdFilter) {
                        SensorThresholdFilter.ALL -> true
                        SensorThresholdFilter.ABOVE_THRESHOLD -> smoothed != null && smoothed > threshold
                        SensorThresholdFilter.WITHIN_THRESHOLD -> smoothed != null && smoothed <= threshold
                    }
                }

            val sorted: List<MicrogridSensorReading> = when (state.sortOrder) {
                SensorSortOrder.NAME -> filtered.sortedBy { it.kind.title }
                SensorSortOrder.DESCENDING -> filtered.sortedByDescending { it.smoothedValue ?: Float.NEGATIVE_INFINITY }
                SensorSortOrder.ASCENDING -> filtered.sortedBy { it.smoothedValue ?: Float.POSITIVE_INFINITY }
            }

            state.copy(readings = sorted)
        }
    }
}