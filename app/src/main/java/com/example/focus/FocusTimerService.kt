package com.example.focus

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.example.FamsApplication
import com.example.R
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.FocusSessionDTO
import com.example.notifications.FamsNotificationHelper
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service (type: specialUse) showing the live ongoing Focus timer notification
 * with course info, server-anchored elapsed time, Pause/Resume & Stop buttons, and the
 * high-priority 45-min "Still studying?" check-in alert with a Yes button.
 * Survives screen lock; gracefully stops on sign out, session stop, 401, or 3h auto-cap.
 */
class FocusTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var activeSession: FocusSessionDTO? = null
    private var syncedAtMonotonicMs: Long = 0L
    private var serverOffsetMs: Long = 0L
    private var lastServerReconcileMs: Long = 0L
    private var actionInFlight: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        FamsNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SYNC -> {
                val id = intent.getStringExtra(EXTRA_SESSION_ID).orEmpty()
                val code = intent.getStringExtra(EXTRA_COURSE_CODE).orEmpty()
                val name = intent.getStringExtra(EXTRA_COURSE_NAME).orEmpty()
                val status = intent.getStringExtra(EXTRA_STATUS).orEmpty()
                val elapsed = intent.getIntExtra(EXTRA_ELAPSED_SEC, 0)
                val checkinPending = intent.getBooleanExtra(EXTRA_CHECKIN_PENDING, false)
                val checkinPromptedAt = intent.getStringExtra(EXTRA_CHECKIN_PROMPTED_AT)
                val nextCheckinAt = intent.getStringExtra(EXTRA_NEXT_CHECKIN_AT)
                val capAt = intent.getStringExtra(EXTRA_CAP_AT)
                val pauseReason = intent.getStringExtra(EXTRA_PAUSE_REASON)
                val serverNowIso = intent.getStringExtra(EXTRA_SERVER_NOW)

                if (id.isBlank() || (status != "running" && status != "paused")) {
                    stopServiceCleanly()
                    return START_NOT_STICKY
                }

                activeSession = FocusSessionDTO(
                    id = id,
                    courseCode = code,
                    courseName = name,
                    status = status,
                    liveElapsedSeconds = elapsed,
                    checkinPending = checkinPending,
                    checkinPromptedAt = checkinPromptedAt,
                    nextCheckinAt = nextCheckinAt,
                    capAt = capAt,
                    pauseReason = pauseReason,
                )
                syncedAtMonotonicMs = SystemClock.elapsedRealtime()
                lastServerReconcileMs = syncedAtMonotonicMs
                FocusClockUtils.parseIsoMs(serverNowIso)?.let { serverMs ->
                    serverOffsetMs = serverMs - System.currentTimeMillis()
                }

                promoteAndShowOngoing()
                scope.launch { handleCheckinAlertIfNeeded(activeSession) }
                ensureTicker()
            }

            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_SESSION_ID) ?: activeSession?.id ?: return START_NOT_STICKY
                performServerAction(id, "pause")
            }

            ACTION_RESUME -> {
                val id = intent.getStringExtra(EXTRA_SESSION_ID) ?: activeSession?.id ?: return START_NOT_STICKY
                performServerAction(id, "resume")
            }

            ACTION_STOP -> {
                val id = intent.getStringExtra(EXTRA_SESSION_ID) ?: activeSession?.id ?: return START_NOT_STICKY
                performServerAction(id, "stop")
            }

            ACTION_CHECKIN_YES -> {
                val id = intent.getStringExtra(EXTRA_SESSION_ID) ?: activeSession?.id ?: return START_NOT_STICKY
                FamsNotificationHelper.cancelCheckinAlert(this)
                performServerAction(id, "checkin")
            }

            ACTION_CLEAR -> {
                stopServiceCleanly()
            }

            else -> {
                if (activeSession == null) stopServiceCleanly()
            }
        }
        return START_NOT_STICKY
    }

    private fun performServerAction(sessionId: String, kind: String) {
        if (actionInFlight) return
        val app = application as? FamsApplication ?: return
        val repository = app.container.repository
        actionInFlight = true

        scope.launch {
            try {
                val res = when (kind) {
                    "pause" -> repository.pauseFocusSession(sessionId)
                    "resume" -> repository.resumeFocusSession(sessionId)
                    "stop" -> repository.stopFocusSession(sessionId)
                    "checkin" -> repository.confirmFocusCheckin(sessionId)
                    else -> return@launch
                }
                when (res) {
                    is ApiResult.Success -> {
                        val updated = res.data.session
                        if (updated.status == "running" || updated.status == "paused") {
                            activeSession = updated
                            syncedAtMonotonicMs = SystemClock.elapsedRealtime()
                            lastServerReconcileMs = syncedAtMonotonicMs
                            if (!updated.checkinPending) {
                                FamsNotificationHelper.cancelCheckinAlert(this@FocusTimerService)
                            }
                            promoteAndShowOngoing()
                            handleCheckinAlertIfNeeded(updated)
                            ensureTicker()
                            FocusSyncBus.emit(FocusSyncEvent.SessionUpdated(updated))
                        } else {
                            FocusSyncBus.emit(FocusSyncEvent.SessionUpdated(null))
                            val notice = if (res.data.autoStopped) {
                                "Session automatically stopped at the 3-hour limit."
                            } else null
                            FocusSyncBus.emit(FocusSyncEvent.RefreshRequested(notice))
                            stopServiceCleanly()
                        }
                    }

                    is ApiResult.Error -> {
                        if (res.failure is ApiFailure.Unauthorized) {
                            FocusSyncBus.emit(FocusSyncEvent.SessionExpired)
                            stopServiceCleanly()
                        } else {
                            // Server unreachable or transient error: stay quiet and refresh later.
                            promoteAndShowOngoing()
                            FocusSyncBus.emit(FocusSyncEvent.RefreshRequested())
                        }
                    }
                }
            } finally {
                actionInFlight = false
            }
        }
    }

    private fun ensureTicker() {
        tickJob?.cancel()
        val session = activeSession ?: return
        if (session.status != "running") return

        tickJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val current = activeSession ?: break
                if (current.status != "running") break

                val nowMono = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                updateOngoingNotificationOnly(current, nowMono)

                // Trigger server check-in reconcile right when crossing nextCheckinAt or capAt,
                // or gently every 60s while running.
                val nextCheckinSec = FocusClockUtils.secondsUntilServerTimestamp(
                    current.nextCheckinAt,
                    serverOffsetMs,
                    nowWall,
                )
                val capSec = FocusClockUtils.secondsUntilServerTimestamp(
                    current.capAt,
                    serverOffsetMs,
                    nowWall,
                )
                val crossedCheckin = !current.checkinPending && nextCheckinSec == 0 && current.nextCheckinAt != null
                val crossedCap = capSec == 0 && current.capAt != null
                val periodicDue = (nowMono - lastServerReconcileMs) >= 60_000L

                if (crossedCheckin || crossedCap || periodicDue) {
                    lastServerReconcileMs = nowMono
                    reconcileWithServer()
                }
            }
        }
    }

    private suspend fun reconcileWithServer() {
        val app = application as? FamsApplication ?: return
        when (val res = app.container.repository.getFocusReport()) {
            is ApiResult.Success -> {
                val report = res.data.data
                FocusClockUtils.parseIsoMs(report?.serverNow)?.let { serverMs ->
                    serverOffsetMs = serverMs - System.currentTimeMillis()
                }
                val serverActive = report?.activeSession
                if (serverActive == null || (serverActive.status != "running" && serverActive.status != "paused")) {
                    FocusSyncBus.emit(FocusSyncEvent.SessionUpdated(null))
                    FocusSyncBus.emit(FocusSyncEvent.RefreshRequested(report?.lastNotice?.message))
                    stopServiceCleanly()
                    return
                }
                activeSession = serverActive
                syncedAtMonotonicMs = SystemClock.elapsedRealtime()
                if (!serverActive.checkinPending) {
                    FamsNotificationHelper.cancelCheckinAlert(this)
                }
                updateOngoingNotificationOnly(serverActive, syncedAtMonotonicMs)
                handleCheckinAlertIfNeeded(serverActive)
                FocusSyncBus.emit(FocusSyncEvent.SessionUpdated(serverActive))
            }

            is ApiResult.Error -> {
                if (res.failure is ApiFailure.Unauthorized) {
                    FocusSyncBus.emit(FocusSyncEvent.SessionExpired)
                    stopServiceCleanly()
                }
                // Offline/unreachable: stay completely quiet.
            }
        }
    }

    private suspend fun handleCheckinAlertIfNeeded(session: FocusSessionDTO?) {
        if (session == null || !session.checkinPending || session.status != "running") {
            return
        }
        val app = application as? FamsApplication ?: return
        val key = "${session.id}_${session.checkinPromptedAt ?: "pending"}"
        val lastKey = app.container.repository.getLastPromptedCheckinKey()
        if (lastKey == key) return

        app.container.repository.setLastPromptedCheckinKey(key)
        if (!FamsNotificationHelper.hasNotificationPermission(this)) return

        val yesIntent = Intent(this, FocusTimerService::class.java).apply {
            action = ACTION_CHECKIN_YES
            putExtra(EXTRA_SESSION_ID, session.id)
        }
        val yesPending = PendingIntent.getService(
            this,
            3110,
            yesIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val alert = NotificationCompat.Builder(this, FamsNotificationHelper.CHANNEL_FOCUS_CHECKIN)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.checkin_alert_title))
            .setContentText(getString(R.string.checkin_alert_body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(getString(R.string.checkin_alert_body)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(
                FamsNotificationHelper.openTabPendingIntent(
                    context = this,
                    requestCode = FamsNotificationHelper.NOTIF_ID_FOCUS_CHECKIN,
                    tabRoute = "study",
                ),
            )
            .addAction(
                android.R.drawable.ic_input_add,
                getString(R.string.notif_action_yes_studying),
                yesPending,
            )
            .build()

        try {
            NotificationManagerCompat.from(this).notify(FamsNotificationHelper.NOTIF_ID_FOCUS_CHECKIN, alert)
        } catch (_: SecurityException) {
            // Permission revoked; stay quiet.
        }
    }

    private fun buildOngoingNotification(session: FocusSessionDTO, nowMonoMs: Long): android.app.Notification {
        val elapsedSec = FocusClockUtils.computeLiveElapsedSeconds(session, syncedAtMonotonicMs, nowMonoMs)
        val elapsedText = FormatUtils.formatElapsed(elapsedSec)
        val isPaused = session.status == "paused"
        val title = "${session.courseCode} · ${session.courseName}"
        val statusLabel = when {
            isPaused && session.pauseReason == "checkin_timeout" -> "Paused (check-in timeout)"
            isPaused -> "Paused"
            session.checkinPending -> "Still studying? Confirm soon"
            else -> "Studying"
        }
        val content = "$statusLabel · $elapsedText"

        val builder = NotificationCompat.Builder(this, FamsNotificationHelper.CHANNEL_FOCUS_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(
                FamsNotificationHelper.openTabPendingIntent(
                    context = this,
                    requestCode = FamsNotificationHelper.NOTIF_ID_FOCUS_TIMER,
                    tabRoute = "study",
                ),
            )

        if (isPaused) {
            builder.addAction(
                android.R.drawable.ic_media_play,
                getString(R.string.notif_action_resume),
                actionPendingIntent(ACTION_RESUME, session.id, 3121),
            )
        } else {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.notif_action_pause),
                actionPendingIntent(ACTION_PAUSE, session.id, 3122),
            )
        }
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.notif_action_stop),
            actionPendingIntent(ACTION_STOP, session.id, 3123),
        )
        return builder.build()
    }

    private fun actionPendingIntent(action: String, sessionId: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, FocusTimerService::class.java).apply {
            this.action = action
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun promoteAndShowOngoing() {
        val session = activeSession ?: return
        val notif = buildOngoingNotification(session, SystemClock.elapsedRealtime())
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, FamsNotificationHelper.NOTIF_ID_FOCUS_TIMER, notif, fgsType)
        } catch (_: Exception) {
            // If foreground promotion fails (e.g. OS restriction), stop gracefully instead of crashing.
            stopSelf()
        }
    }

    private fun updateOngoingNotificationOnly(session: FocusSessionDTO, nowMonoMs: Long) {
        if (!FamsNotificationHelper.hasNotificationPermission(this)) return
        val notif = buildOngoingNotification(session, nowMonoMs)
        try {
            NotificationManagerCompat.from(this).notify(FamsNotificationHelper.NOTIF_ID_FOCUS_TIMER, notif)
        } catch (_: SecurityException) {
            // Stay quiet if permission revoked.
        }
    }

    private fun stopServiceCleanly() {
        tickJob?.cancel()
        tickJob = null
        activeSession = null
        FamsNotificationHelper.cancelTimerNotifications(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.example.focus.SYNC"
        const val ACTION_PAUSE = "com.example.focus.PAUSE"
        const val ACTION_RESUME = "com.example.focus.RESUME"
        const val ACTION_STOP = "com.example.focus.STOP"
        const val ACTION_CHECKIN_YES = "com.example.focus.CHECKIN_YES"
        const val ACTION_CLEAR = "com.example.focus.CLEAR"

        private const val EXTRA_SESSION_ID = "extra_session_id"
        private const val EXTRA_COURSE_CODE = "extra_course_code"
        private const val EXTRA_COURSE_NAME = "extra_course_name"
        private const val EXTRA_STATUS = "extra_status"
        private const val EXTRA_ELAPSED_SEC = "extra_elapsed_sec"
        private const val EXTRA_CHECKIN_PENDING = "extra_checkin_pending"
        private const val EXTRA_CHECKIN_PROMPTED_AT = "extra_checkin_prompted_at"
        private const val EXTRA_NEXT_CHECKIN_AT = "extra_next_checkin_at"
        private const val EXTRA_CAP_AT = "extra_cap_at"
        private const val EXTRA_PAUSE_REASON = "extra_pause_reason"
        private const val EXTRA_SERVER_NOW = "extra_server_now"

        fun syncSession(
            context: Context,
            session: FocusSessionDTO?,
            serverNowIso: String?,
        ) {
            if (session == null || (session.status != "running" && session.status != "paused")) {
                stop(context)
                return
            }
            if (!FamsNotificationHelper.hasNotificationPermission(context)) {
                // Respect denied POST_NOTIFICATIONS permission; in-app timer keeps working.
                return
            }
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_SYNC
                putExtra(EXTRA_SESSION_ID, session.id)
                putExtra(EXTRA_COURSE_CODE, session.courseCode)
                putExtra(EXTRA_COURSE_NAME, session.courseName)
                putExtra(EXTRA_STATUS, session.status)
                putExtra(EXTRA_ELAPSED_SEC, session.liveElapsedSeconds)
                putExtra(EXTRA_CHECKIN_PENDING, session.checkinPending)
                putExtra(EXTRA_CHECKIN_PROMPTED_AT, session.checkinPromptedAt)
                putExtra(EXTRA_NEXT_CHECKIN_AT, session.nextCheckinAt)
                putExtra(EXTRA_CAP_AT, session.capAt)
                putExtra(EXTRA_PAUSE_REASON, session.pauseReason)
                putExtra(EXTRA_SERVER_NOW, serverNowIso)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
                // Gracefully avoid crashing on background start restrictions.
            }
        }

        fun stop(context: Context) {
            FamsNotificationHelper.cancelTimerNotifications(context)
            try {
                context.stopService(Intent(context, FocusTimerService::class.java))
            } catch (_: Exception) {
                // Ignore safely.
            }
        }
    }
}
