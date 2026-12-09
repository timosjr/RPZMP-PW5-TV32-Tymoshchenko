package com.example.pw1_tv_32_tymoshchenko.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

object MicrogridNotificationScheduler {

    fun scheduleNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        category: MicrogridAlertCategory,
        delaySeconds: Long,
        markAsScheduled: Boolean = true
    ) {
        if (markAsScheduled) {
            MicrogridNotificationStore.upsertItem(
                MicrogridNotificationLogItem(
                    notificationId = notificationId,
                    title = title,
                    message = message,
                    category = category,
                    status = MicrogridNotificationStatus.SCHEDULED,
                    timestamp = MicrogridNotificationStore.currentTimeFormatted()
                )
            )
        }

        val inputData = Data.Builder()
            .putInt(MicrogridNotificationHelper.EXTRA_NOTIFICATION_ID, notificationId)
            .putString(MicrogridNotificationHelper.EXTRA_TITLE, title)
            .putString(MicrogridNotificationHelper.EXTRA_MESSAGE, message)
            .putString(MicrogridNotificationHelper.EXTRA_CATEGORY, category.name)
            .build()

        val request = OneTimeWorkRequestBuilder<MicrogridNotificationWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setInputData(inputData)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "microgrid_notif_$notificationId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}

class MicrogridNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val notificationId = inputData.getInt(
            MicrogridNotificationHelper.EXTRA_NOTIFICATION_ID,
            MicrogridNotificationStore.nextNotificationId()
        )
        val title = inputData.getString(MicrogridNotificationHelper.EXTRA_TITLE)
            ?: "Подія мікрогріду"
        val message = inputData.getString(MicrogridNotificationHelper.EXTRA_MESSAGE)
            ?: "Оновлення стану об'єкта ВДЕ"
        val categoryName = inputData.getString(MicrogridNotificationHelper.EXTRA_CATEGORY)
        val category = runCatching {
            categoryName?.let { MicrogridAlertCategory.valueOf(it) }
        }.getOrNull() ?: MicrogridAlertCategory.MAINTENANCE_REMINDER

        // Невелика гарантія коректного оновлення стану у сховищі
        delay(100L)
        MicrogridNotificationHelper.showInteractiveNotification(
            context = applicationContext,
            notificationId = notificationId,
            title = title,
            message = message,
            category = category,
            status = MicrogridNotificationStatus.ACTIVE
        )
        return Result.success()
    }
}