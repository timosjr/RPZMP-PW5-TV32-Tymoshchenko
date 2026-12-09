package com.example.pw1_tv_32_tymoshchenko.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.screens.defaultMicrogridSites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Критерії сортування об'єктів мікрогріду.
 */
enum class SiteSortCriterion(val label: String) {
    NAME("За назвою"),
    TYPE("За типом"),
    POWER("За потужністю")
}

/**
 * Стан екрана пошуку, фільтрації та сортування (ПЗ №15).
 */
data class MicrogridFilterUiState(
    val allSites: List<MicrogridSiteItem> = defaultMicrogridSites(),
    val searchQuery: String = "",
    val selectedType: String = "Усі типи",
    val selectedStatus: String = "Усі статуси",
    val sortCriterion: SiteSortCriterion = SiteSortCriterion.NAME,
    val sortAscending: Boolean = true,
    val selectedSiteId: Int? = null
) {
    // Варіанти фільтра за типом установки
    val availableTypes: List<String>
        get() = listOf("Усі типи") + allSites.map { it.type }.distinct()

    // Варіанти фільтра за статусом роботи
    val availableStatuses: List<String>
        get() = listOf("Усі статуси") + allSites.map { it.status }.distinct()

    // Список після пошуку, багаторівневої фільтрації та сортування
    val filteredSites: List<MicrogridSiteItem>
        get() {
            val query = searchQuery.trim().lowercase()

            val filtered = allSites.filter { site ->
                val matchesQuery = query.isEmpty() ||
                        site.name.lowercase().contains(query) ||
                        site.operatingParamLabel.lowercase().contains(query)

                val matchesType = selectedType == "Усі типи" || site.type == selectedType
                val matchesStatus = selectedStatus == "Усі статуси" || site.status == selectedStatus

                matchesQuery && matchesType && matchesStatus
            }

            return when (sortCriterion) {
                SiteSortCriterion.NAME -> if (sortAscending) {
                    filtered.sortedBy { it.name.lowercase() }
                } else {
                    filtered.sortedByDescending { it.name.lowercase() }
                }

                SiteSortCriterion.TYPE -> if (sortAscending) {
                    filtered.sortedBy { it.type.lowercase() }
                } else {
                    filtered.sortedByDescending { it.type.lowercase() }
                }

                SiteSortCriterion.POWER -> if (sortAscending) {
                    filtered.sortedBy { it.forecastPowerKw }
                } else {
                    filtered.sortedByDescending { it.forecastPowerKw }
                }
            }
        }

    // Якщо фільтр приховав обрану станцію — вона не буде активною
    val selectedSite: MicrogridSiteItem?
        get() = filteredSites.firstOrNull { it.id == selectedSiteId }
}

/**
 * ViewModel для керування пошуком, фільтрами, сортуванням та вибором станції.
 */
class MicrogridFilterViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MicrogridFilterUiState())
    val uiState: StateFlow<MicrogridFilterUiState> = _uiState.asStateFlow()

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            val updated = state.copy(searchQuery = query)
            updated.copy(selectedSiteId = updated.selectedSite?.id)
        }
    }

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

    fun onSortCriterionSelected(criterion: SiteSortCriterion) {
        _uiState.update { state ->
            if (state.sortCriterion == criterion) {
                state.copy(sortAscending = !state.sortAscending)
            } else {
                state.copy(
                    sortCriterion = criterion,
                    sortAscending = criterion != SiteSortCriterion.POWER
                )
            }
        }
    }

    fun onSiteClick(siteId: Int) {
        _uiState.update { state ->
            state.copy(selectedSiteId = if (state.selectedSiteId == siteId) null else siteId)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedSiteId = null) }
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedType = "Усі типи",
                selectedStatus = "Усі статуси",
                selectedSiteId = null
            )
        }
    }
}