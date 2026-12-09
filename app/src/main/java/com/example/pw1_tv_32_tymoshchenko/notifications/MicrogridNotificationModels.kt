package com.example.pw1_tv_32_tymoshchenko.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MicrogridAlertCategory(
    val channelId: String,
    val channelName: String,
    val label: String
) {
    THRESHOLD_ALERT(
        channelId = "microgrid_alert_channel",
        channelName = "Тривоги порогів мікрогріду",
        label = "Тривога датчика"
    ),
    MAINTENANCE_REMINDER(
        channelId = "microgrid_maintenance_channel",
        channelName = "Регламентні роботи ВДЕ",
        label = "Регламентне нагадування"
    )
}

enum class MicrogridNotificationStatus(val label: String) {
    ACTIVE("Активне"),
    SCHEDULED("Заплановано"),
    SNOOZED("Відкладено на 10 с"),
    CONFIRMED("Підтверджено")
}

data class MicrogridNotificationLogItem(
    val notificationId: Int,
    val title: String,
    val message: String,
    val category: MicrogridAlertCategory,
    val status: MicrogridNotificationStatus,
    val timestamp: String
)

/**
 * Потокобезпечне сховище стану журналу сповіщень у пам'яті (StateFlow),
 * спільне для UI, Worker та BroadcastReceiver інтерактивних дій.
 */
object MicrogridNotificationStore {
    private val _items = MutableStateFlow<List<MicrogridNotificationLogItem>>(emptyList())
    val items: StateFlow<List<MicrogridNotificationLogItem>> = _items.asStateFlow()

    private var idCounter = 3000

    fun nextNotificationId(): Int {
        idCounter += 1
        return idCounter
    }

    fun currentTimeFormatted(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    fun upsertItem(item: MicrogridNotificationLogItem) {
        _items.update { current ->
            val existingIndex = current.indexOfFirst { it.notificationId == item.notificationId }
            if (existingIndex >= 0) {
                current.toMutableList().apply { set(existingIndex, item) }
            } else {
                listOf(item) + current
            }
        }
    }

    fun updateStatus(notificationId: Int, newStatus: MicrogridNotificationStatus) {
        _items.update { current ->
            current.map { item ->
                if (item.notificationId == notificationId) {
                    item.copy(status = newStatus, timestamp = currentTimeFormatted())
                } else {
                    item
                }
            }
        }
    }

    fun clearAll() {
        _items.value = emptyList()
    }
}