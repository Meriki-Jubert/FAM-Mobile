package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.network.NotificationDTO

object FamsNotificationHelper {
    const val CHANNEL_FOCUS_TIMER = "fams_focus_timer"
    const val CHANNEL_FOCUS_CHECKIN = "fams_focus_checkin"
    const val CHANNEL_APP_UPDATES = "fams_app_updates"

    const val NOTIF_ID_FOCUS_TIMER = 3101
    const val NOTIF_ID_FOCUS_CHECKIN = 3102
    const val NOTIF_ID_APP_BASE = 4000

    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val timerChannel = NotificationChannel(
            CHANNEL_FOCUS_TIMER,
            context.getString(R.string.channel_focus_timer_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_focus_timer_desc)
            setShowBadge(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val checkinChannel = NotificationChannel(
            CHANNEL_FOCUS_CHECKIN,
            context.getString(R.string.channel_focus_checkin_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_focus_checkin_desc)
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_APP_UPDATES,
            context.getString(R.string.channel_app_updates_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_app_updates_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        manager.createNotificationChannel(timerChannel)
        manager.createNotificationChannel(checkinChannel)
        manager.createNotificationChannel(updatesChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openTabPendingIntent(
        context: Context,
        requestCode: Int,
        tabRoute: String?,
        openInbox: Boolean = false,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!tabRoute.isNullOrBlank()) putExtra(EXTRA_OPEN_TAB, tabRoute)
            if (openInbox) putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun postAppNotification(context: Context, dto: NotificationDTO) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val mappedTab = when (dto.targetTab?.lowercase()) {
            "results" -> "results"
            "gpa" -> "gpa"
            "focus" -> "study"
            "home" -> "overview"
            else -> null
        }
        val notifId = NOTIF_ID_APP_BASE + (dto.id.hashCode() and 0x0FFF)
        val notification = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(dto.title.ifBlank { "FAMS update" })
            .setContentText(dto.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(dto.message))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(
                openTabPendingIntent(
                    context = context,
                    requestCode = notifId,
                    tabRoute = mappedTab,
                    openInbox = mappedTab == null,
                ),
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; stay quiet.
        }
    }

    fun cancelCheckinAlert(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_FOCUS_CHECKIN)
        } catch (_: Exception) {
            // Ignore safely.
        }
    }

    fun cancelTimerNotifications(context: Context) {
        try {
            val nm = NotificationManagerCompat.from(context)
            nm.cancel(NOTIF_ID_FOCUS_TIMER)
            nm.cancel(NOTIF_ID_FOCUS_CHECKIN)
        } catch (_: Exception) {
            // Ignore safely.
        }
    }
}
