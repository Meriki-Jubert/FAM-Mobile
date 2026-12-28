package com.example.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.FamsApplication
import com.example.data.network.ApiResult
import java.util.concurrent.TimeUnit

/**
 * Periodic 15-minute (Android minimum) background sync for FAMS server notifications.
 * - Zero Firebase / push services.
 * - Shows each new unread server notification as a phone notification ONCE ONLY.
 * - If server is unreachable, TLS fails, or user is signed out: stays completely quiet.
 */
class NotificationsSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FamsApplication ?: return Result.success()
        val repository = app.container.repository

        // Fetch unread notifications quietly over home Wi-Fi.
        val response = repository.listNotifications(limit = 30, unreadOnly = true)
        if (response !is ApiResult.Success) {
            // Server unreachable / offline / 401 / 403 / TLS error -> stay quiet!
            return Result.success()
        }

        val unread = response.data.notifications.filter { !it.isRead }
        if (unread.isEmpty()) {
            if (!repository.isNotificationsBaselineSeeded()) {
                repository.markNotificationsSeen(emptyList(), markBaselineSeeded = true)
            }
            return Result.success()
        }

        val seeded = repository.isNotificationsBaselineSeeded()
        val seenIds = repository.getSeenNotificationIds()

        if (!seeded) {
            // First baseline sync: remember existing unread IDs without spamming old alerts.
            repository.markNotificationsSeen(unread.map { it.id }, markBaselineSeeded = true)
            return Result.success()
        }

        val brandNew = unread.filterNot { it.id in seenIds }
        if (brandNew.isNotEmpty()) {
            if (FamsNotificationHelper.hasNotificationPermission(applicationContext)) {
                brandNew.asReversed().forEach { dto ->
                    FamsNotificationHelper.postAppNotification(applicationContext, dto)
                }
            }
            repository.markNotificationsSeen(brandNew.map { it.id }, markBaselineSeeded = true)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "fams_notifications_sync_15m"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<NotificationsSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
