package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.screens.defaultMicrogridSites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Координати точки в градусах широти та довготи.
 */
data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double
)

/**
 * Стан екрана мапи та GPS для ПЗ №16 (просунутий рівень).
 */
data class MicrogridMapUiState(
    val allSites: List<MicrogridSiteItem> = defaultMicrogridSites(),
    val selectedType: String = "Усі типи",
    val selectedStatus: String = "Усі статуси",
    val sortPowerDescending: Boolean = true,
    val selectedSiteId: Int? = null,
    val hasLocationPermission: Boolean = false,
    val currentLocation: GeoCoordinates? = null,
    val locationStatusText: String = "Очікування дозволу на геолокацію"
) {
    val availableTypes: List<String>
        get() = listOf("Усі типи") + allSites.map { it.type }.distinct()

    val availableStatuses: List<String>
        get() = listOf("Усі статуси") + allSites.map { it.status }.distinct()

    val visibleSites: List<MicrogridSiteItem>
        get() {
            val filtered = allSites.filter { site ->
                val matchesType = selectedType == "Усі типи" || site.type == selectedType
                val matchesStatus = selectedStatus == "Усі статуси" || site.status == selectedStatus
                matchesType && matchesStatus
            }
            return if (sortPowerDescending) {
                filtered.sortedByDescending { it.forecastPowerKw }
            } else {
                filtered.sortedBy { it.forecastPowerKw }
            }
        }

    // Якщо поточний фільтр приховав раніше обраний об'єкт — скидаємо виділення
    val selectedSite: MicrogridSiteItem?
        get() = visibleSites.firstOrNull { it.id == selectedSiteId }
}

/**
 * ViewModel для ПЗ №16: фільтрація, сортування, синхронізація списку та карти, координати GPS.
 */
class MicrogridMapViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MicrogridMapUiState())
    val uiState: StateFlow<MicrogridMapUiState> = _uiState.asStateFlow()

    fun onTypeSelected(type: String) {
        _uiState.update { state ->
            val updated = state.copy(selectedType = type)
            updated.copy(selectedSiteId = updated.selectedSite?.id)
        }
    }

    fun onStatusSelected(status: String) {
        _uiState.update { state ->
            val updated = state.copy(selectedStatus = status)
            updated.copy(selectedSiteId = updated.selectedSite?.id)
        }
    }

    fun togglePowerSort() {
        _uiState.update { it.copy(sortPowerDescending = !it.sortPowerDescending) }
    }

    fun selectSite(siteId: Int?) {
        _uiState.update { it.copy(selectedSiteId = siteId) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasLocationPermission = granted,
                locationStatusText = if (granted) {
                    state.currentLocation?.let {
                        "Координати: %.4f, %.4f".format(it.latitude, it.longitude)
                    } ?: "Визначення координат GPS..."
                } else {
                    "Дозвіл на точне місцеположення не надано"
                }
            )
        }
    }

    fun updateCurrentLocation(latitude: Double, longitude: Double) {
        _uiState.update { state ->
            val coords = GeoCoordinates(latitude = latitude, longitude = longitude)
            state.copy(
                currentLocation = coords,
                locationStatusText = "Координати: %.4f, %.4f".format(latitude, longitude)
            )
        }
    }

    fun updateLocationStatus(status: String) {
        _uiState.update { it.copy(locationStatusText = status) }
    }
}