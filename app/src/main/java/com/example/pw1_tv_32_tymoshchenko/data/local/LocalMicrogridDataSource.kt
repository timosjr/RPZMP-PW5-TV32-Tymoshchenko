package com.example.pw1_tv_32_tymoshchenko.data.local

import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem

/**
 * Локальне джерело даних (Local Data Source) для кешування прогнозів та розрахунків
 * мікрогріду і роботи з ними в офлайн-режимі.
 */
class LocalMicrogridDataSource {
    private val items = mutableListOf<MicrogridForecastItem>()

    fun getAll(): List<MicrogridForecastItem> = items.toList()

    fun replaceAll(newItems: List<MicrogridForecastItem>) {
        items.clear()
        items.addAll(newItems)
    }

    fun insert(item: MicrogridForecastItem) {
        val index = items.indexOfFirst { it.id == item.id }
        if (index >= 0) {
            items[index] = item
        } else {
            items.add(item)
        }
    }

    fun update(item: MicrogridForecastItem) {
        val index = items.indexOfFirst { it.id == item.id }
        if (index >= 0) {
            items[index] = item
        } else {
            items.add(item)
        }
    }

    fun delete(id: Int) {
        items.removeAll { it.id == id }
    }

    fun clear() {
        items.clear()
    }

    fun filterByQuery(query: String): List<MicrogridForecastItem> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return items.toList()
        return items.filter {
            it.stationName.contains(cleanQuery, ignoreCase = true) ||
                    it.dayOrSlot.contains(cleanQuery, ignoreCase = true)
        }
    }

    fun sortByBalance(descending: Boolean = false): List<MicrogridForecastItem> {
        return if (descending) {
            items.sortedByDescending { it.balanceKw }
        } else {
            items.sortedBy { it.balanceKw }
        }
    }
}