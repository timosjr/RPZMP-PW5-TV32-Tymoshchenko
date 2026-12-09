package com.example.pw1_tv_32_tymoshchenko.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.pw1_tv_32_tymoshchenko.R
import android.annotation.SuppressLint

object MicrogridNotificationHelper {

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_MESSAGE = "extra_message"
    const val EXTRA_CATEGORY = "extra_category"
    const val ACTION_CONFIRM = "com.example.pw1_tv_32_tymoshchenko.ACTION_CONFIRM_ALERT"
    const val ACTION_SNOOZE_10S = "com.example.pw1_tv_32_tymoshchenko.ACTION_SNOOZE_10S"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val alertChannel = NotificationChannel(
                MicrogridAlertCategory.THRESHOLD_ALERT.channelId,
                MicrogridAlertCategory.THRESHOLD_ALERT.channelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Сповіщення про перевищення порогів мікрогріду та ВДЕ"
            }

            val maintenanceChannel = NotificationChannel(
                MicrogridAlertCategory.MAINTENANCE_REMINDER.channelId,
                MicrogridAlertCategory.MAINTENANCE_REMINDER.channelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Планові нагадування про огляд інверторів, СЕС та АКБ"
            }

            manager.createNotificationChannel(alertChannel)
            manager.createNotificationChannel(maintenanceChannel)
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun showInteractiveNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        category: MicrogridAlertCategory,
        status: MicrogridNotificationStatus = MicrogridNotificationStatus.ACTIVE
    ) {
        ensureChannels(context)

        MicrogridNotificationStore.upsertItem(
            MicrogridNotificationLogItem(
                notificationId = notificationId,
                title = title,
                message = message,
                category = category,
                status = status,
                timestamp = MicrogridNotificationStore.currentTimeFormatted()
            )
        )

        if (!canPostNotifications(context)) return

        val confirmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_CONFIRM
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE_10S
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_CATEGORY, category.name)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIcon = if (R.mipmap.ic_launcher != 0) {
            R.mipmap.ic_launcher
        } else {
            android.R.drawable.ic_dialog_info
        }

        val notification = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(
                if (category == MicrogridAlertCategory.THRESHOLD_ALERT) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .addAction(0, "Підтвердити", confirmPendingIntent)
            .addAction(0, "Відкласти на 10 с", snoozePendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}

/**
 * Обробляє натискання дій «Підтвердити» та «Відкласти на 10 с» безпосередньо зі сповіщення.
 */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(MicrogridNotificationHelper.EXTRA_NOTIFICATION_ID, -1)
        if (notificationId == -1) return

        when (intent.action) {
            MicrogridNotificationHelper.ACTION_CONFIRM -> {
                MicrogridNotificationHelper.cancelNotification(context, notificationId)
                MicrogridNotificationStore.updateStatus(
                    notificationId = notificationId,
                    newStatus = MicrogridNotificationStatus.CONFIRMED
                )
            }

            MicrogridNotificationHelper.ACTION_SNOOZE_10S -> {
                MicrogridNotificationHelper.cancelNotification(context, notificationId)
                MicrogridNotificationStore.updateStatus(
                    notificationId = notificationId,
                    newStatus = MicrogridNotificationStatus.SNOOZED
                )
                val title = intent.getStringExtra(MicrogridNotificationHelper.EXTRA_TITLE)
                    ?: "Сповіщення мікрогріду"
                val message = intent.getStringExtra(MicrogridNotificationHelper.EXTRA_MESSAGE)
                    ?: "Повторне нагадування щодо стану ВДЕ"
                val categoryName = intent.getStringExtra(MicrogridNotificationHelper.EXTRA_CATEGORY)
                val category = runCatching {
                    categoryName?.let { MicrogridAlertCategory.valueOf(it) }
                }.getOrNull() ?: MicrogridAlertCategory.THRESHOLD_ALERT

                MicrogridNotificationScheduler.scheduleNotification(
                    context = context,
                    notificationId = notificationId,
                    title = title,
                    message = message,
                    category = category,
                    delaySeconds = 10L,
                    markAsScheduled = false
                )
            }
        }
    }
}