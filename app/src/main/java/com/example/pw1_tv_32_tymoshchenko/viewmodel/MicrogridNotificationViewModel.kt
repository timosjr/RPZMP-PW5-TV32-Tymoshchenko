package com.example.pw1_tv_32_tymoshchenko.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridAlertCategory
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationHelper
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationLogItem
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationScheduler
import com.example.pw1_tv_32_tymoshchenko.notifications.MicrogridNotificationStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class MicrogridNotificationUiState(
    val ambientTempC: Float? = null,
    val vibrationMagnitude: Float? = null,
    val autoTempAlertEnabled: Boolean = false,
    val alertCategoryEnabled: Boolean = true,
    val maintenanceCategoryEnabled: Boolean = true,
    val statusBanner: String? = null,
    val logs: List<MicrogridNotificationLogItem> = emptyList()
)

class MicrogridNotificationViewModel : ViewModel() {

    private var lastAutoAlertElapsedMs: Long = 0L
    private val autoAlertCooldownMs: Long = 15_000L

    private val _uiState = MutableStateFlow(MicrogridNotificationUiState())
    val uiState: StateFlow<MicrogridNotificationUiState> = _uiState.asStateFlow()

    fun syncLogs(logs: List<MicrogridNotificationLogItem>) {
        _uiState.update { it.copy(logs = logs) }
    }

    fun setAutoTempAlertEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoTempAlertEnabled = enabled) }
    }

    fun setAlertCategoryEnabled(enabled: Boolean) {
        _uiState.update { it.copy(alertCategoryEnabled = enabled) }
    }

    fun setMaintenanceCategoryEnabled(enabled: Boolean) {
        _uiState.update { it.copy(maintenanceCategoryEnabled = enabled) }
    }

    fun consumeStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun updateSensorTelemetry(context: Context, tempC: Float?, vibration: Float?) {
        _uiState.update {
            it.copy(
                ambientTempC = tempC,
                vibrationMagnitude = vibration
            )
        }

        val current = _uiState.value
        val effectiveTemp = tempC ?: 24.5f // Позначене демонстраційне значення при відсутності сенсора
        if (current.autoTempAlertEnabled && current.alertCategoryEnabled && effectiveTemp > 60f) {
            val nowMs = android.os.SystemClock.elapsedRealtime()
            if (nowMs - lastAutoAlertElapsedMs >= autoAlertCooldownMs) {
                lastAutoAlertElapsedMs = nowMs
                val id = MicrogridNotificationStore.nextNotificationId()
                val text = String.format(
                    Locale.US,
                    "Температура вузла мікрогріду %.1f °C (> 60.0 °C). Вібрація: %.2f м/с²",
                    effectiveTemp,
                    vibration ?: 9.81f
                )
                MicrogridNotificationHelper.showInteractiveNotification(
                    context = context,
                    notificationId = id,
                    title = "Перевищено поріг температури ВДЕ (#$id)",
                    message = text,
                    category = MicrogridAlertCategory.THRESHOLD_ALERT
                )
                _uiState.update {
                    it.copy(statusBanner = "Автосповіщення надіслано (#$id)")
                }
            }
        }
    }

    fun sendNow(context: Context) {
        val state = _uiState.value
        val tempDisplay = state.ambientTempC?.let { String.format(Locale.US, "%.1f °C", it) }
            ?: "24.5 °C (демо)"
        val vibDisplay = state.vibrationMagnitude?.let { String.format(Locale.US, "%.2f м/с²", it) }
            ?: "9.81 м/с² (демо)"

        val id = MicrogridNotificationStore.nextNotificationId()
        MicrogridNotificationHelper.showInteractiveNotification(
            context = context,
            notificationId = id,
            title = "Контроль шини мікрогріду (#$id)",
            message = "Температура: $tempDisplay. Вібрація інвертора: $vibDisplay",
            category = MicrogridAlertCategory.THRESHOLD_ALERT
        )
        _uiState.update { it.copy(statusBanner = "Сповіщення #$id надіслано") }
    }

    fun scheduleIn5Seconds(context: Context) {
        val id = MicrogridNotificationStore.nextNotificationId()
        MicrogridNotificationScheduler.scheduleNotification(
            context = context,
            notificationId = id,
            title = "Огляд інвертора та АКБ (#$id)",
            message = "Планове нагадування про перевірку балансу генерації ВДЕ",
            category = MicrogridAlertCategory.MAINTENANCE_REMINDER,
            delaySeconds = 5L,
            markAsScheduled = true
        )
        _uiState.update {
            it.copy(statusBanner = "Сповіщення «Регламентне нагадування» заплановано через 5 с")
        }
    }

    fun sendTwoNotifications(context: Context) {
        val id1 = MicrogridNotificationStore.nextNotificationId()
        val id2 = MicrogridNotificationStore.nextNotificationId()

        MicrogridNotificationHelper.showInteractiveNotification(
            context = context,
            notificationId = id1,
            title = "СЕС-інвертор №1 (#$id1)",
            message = "Перевірка інсоляції та стабільності вихідної напруги мікрогріду",
            category = MicrogridAlertCategory.THRESHOLD_ALERT
        )
        MicrogridNotificationHelper.showInteractiveNotification(
            context = context,
            notificationId = id2,
            title = "Накопичувач АКБ №2 (#$id2)",
            message = "Регламентний контроль рівня заряду та теплового режиму",
            category = MicrogridAlertCategory.MAINTENANCE_REMINDER
        )
        _uiState.update { it.copy(statusBanner = "Надіслано 2 сповіщення (#$id1 та #$id2)") }
    }

    fun clearLogs() {
        MicrogridNotificationStore.clearAll()
        _uiState.update { it.copy(statusBanner = "Журнал сповіщень очищено") }
    }
}