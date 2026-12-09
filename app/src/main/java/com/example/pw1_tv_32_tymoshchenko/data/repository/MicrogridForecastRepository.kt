package com.example.pw1_tv_32_tymoshchenko.data.repository

import com.example.pw1_tv_32_tymoshchenko.data.local.LocalMicrogridDataSource
import com.example.pw1_tv_32_tymoshchenko.data.remote.RemoteMicrogridDataSource
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridForecastItem

/**
 * Агрегована модель аналітики для відображення зведених показників мікрогріду.
 */
data class MicrogridSummary(
    val totalRecords: Int = 0,
    val avgGenerationKw: Double = 0.0,
    val avgLoadKw: Double = 0.0,
    val avgBalanceKw: Double = 0.0,
    val avgEfficiencyPercent: Double = 0.0,
    val isFromCache: Boolean = false
)

/**
 * Центральний Repository, який поєднує LocalMicrogridDataSource та RemoteMicrogridDataSource
 * (Retrofit + Gson). Забезпечує TTL-кешування, безпечний fallback при недоступності сервера,
 * пошук, сортування та агрегацію показників.
 */
class MicrogridForecastRepository(
    private val localDataSource: LocalMicrogridDataSource,
    private val remoteDataSource: RemoteMicrogridDataSource,
    private val cacheTtlMs: Long = 5 * 60 * 1000L
) {
    private var lastFetchTimestampMs: Long = 0L

    suspend fun getForecasts(forceRefresh: Boolean = false): Result<List<MicrogridForecastItem>> {
        val now = System.currentTimeMillis()
        val cachedItems = localDataSource.getAll()
        val isCacheFresh = cachedItems.isNotEmpty() && (now - lastFetchTimestampMs) < cacheTtlMs

        if (!forceRefresh && isCacheFresh) {
            return Result.success(cachedItems)
        }

        val remoteResult = remoteDataSource.fetchAll()
        return if (remoteResult.isSuccess) {
            val remoteItems = remoteResult.getOrDefault(emptyList())
            if (remoteItems.isNotEmpty()) {
                localDataSource.replaceAll(remoteItems)
                lastFetchTimestampMs = now
                Result.success(remoteItems)
            } else if (cachedItems.isNotEmpty()) {
                Result.failure(
                    Exception("Віддалене джерело не повернуло даних; збережено локальні записи")
                )
            } else {
                Result.success(emptyList())
            }
        } else {
            val reason = remoteResult.exceptionOrNull()?.message ?: "немає з'єднання"
            Result.failure(
                Exception("Віддалене джерело недоступне ($reason). Локальні дані збережено")
            )
        }
    }

    suspend fun addForecast(item: MicrogridForecastItem): Result<MicrogridForecastItem> {
        localDataSource.insert(item)
        val remoteResult = remoteDataSource.addForecast(item)
        return if (remoteResult.isSuccess) {
            val serverItem = remoteResult.getOrElse { item }
            localDataSource.insert(serverItem)
            Result.success(serverItem)
        } else {
            Result.success(item)
        }
    }

    suspend fun updateForecast(item: MicrogridForecastItem): Result<MicrogridForecastItem> {
        localDataSource.update(item)
        val remoteResult = remoteDataSource.updateForecast(item.id, item)
        return if (remoteResult.isSuccess) {
            val serverItem = remoteResult.getOrElse { item }
            localDataSource.update(serverItem)
            Result.success(serverItem)
        } else {
            Result.success(item)
        }
    }

    suspend fun deleteForecast(id: Int): Result<Boolean> {
        localDataSource.delete(id)
        remoteDataSource.deleteForecast(id)
        return Result.success(true)
    }

    fun filterForecasts(query: String): List<MicrogridForecastItem> =
        localDataSource.filterByQuery(query)

    fun sortForecastsByBalance(descending: Boolean = false): List<MicrogridForecastItem> =
        localDataSource.sortByBalance(descending)

    fun calculateSummary(
        items: List<MicrogridForecastItem>,
        isFromCache: Boolean = false
    ): MicrogridSummary {
        if (items.isEmpty()) {
            return MicrogridSummary(isFromCache = isFromCache)
        }
        return MicrogridSummary(
            totalRecords = items.size,
            avgGenerationKw = items.map { it.effectiveGenerationKw }.average(),
            avgLoadKw = items.map { it.loadKw }.average(),
            avgBalanceKw = items.map { it.balanceKw }.average(),
            avgEfficiencyPercent = items.map { it.inverterEfficiencyPercent }.average(),
            isFromCache = isFromCache
        )
    }
}