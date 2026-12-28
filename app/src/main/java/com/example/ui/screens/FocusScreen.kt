package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.StudentLiveStatus
import com.example.data.network.UserRole
import com.example.notifications.FamsNotificationHelper
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.StatusDot
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.FocusUiState
import com.example.ui.viewmodel.FocusViewModel

@Composable
fun FocusScreen(
    role: UserRole?,
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = FamsTheme.colors
    val isStudent = role == UserRole.STUDENT

    var hasNotifPermission by remember {
        mutableStateOf(FamsNotificationHelper.hasNotificationPermission(context))
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        permissionRequestedOnce = true
        if (granted) {
            viewModel.syncForegroundServiceIfNeeded()
        }
    }

    LaunchedEffect(Unit) {
        hasNotifPermission = FamsNotificationHelper.hasNotificationPermission(context)
    }

    if (uiState.showAddCourseDialog && isStudent) {
        AddFocusCourseDialog(
            isSaving = uiState.isActionInFlight,
            error = uiState.addCourseError,
            onDismiss = viewModel::dismissAddCourseDialog,
            onSave = viewModel::addCustomCourse,
        )
    }

    if (uiState.showGoalsDialog && isStudent && uiState.report != null) {
        EditFocusGoalsDialog(
            current = uiState.report.goals,
            isSaving = uiState.isActionInFlight,
            error = uiState.goalsError,
            onDismiss = viewModel::dismissGoalsDialog,
            onSave = viewModel::saveGoals,
        )
    }

    if (uiState.sessionToDelete != null && isStudent) {
        DeleteFocusSessionDialog(
            session = uiState.sessionToDelete,
            isDeleting = uiState.isActionInFlight,
            onDismiss = viewModel::dismissDeleteSession,
            onConfirm = viewModel::confirmDeleteSession,
        )
    }

    Box(
        modifier = modifier.fillMaxSize().testTag("focus_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.focus_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = stringResource(
                                if (isStudent) R.string.focus_subtitle_student else R.string.focus_subtitle_readonly,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = { viewModel.load(isRefresh = true) },
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier.testTag("focus_refresh_button"),
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Focus", tint = colors.textSecondary)
                        }
                    }
                }
            }

            // Android 13+ notification permission card (non-blocking)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                item {
                    FamsCard(
                        containerColor = colors.warningBg,
                        borderColor = colors.warningBorder,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("notif_permission_banner"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = colors.warningText,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.notifications_permission_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.warningText,
                                )
                                Text(
                                    text = stringResource(
                                        if (permissionRequestedOnce) R.string.notifications_permission_denied_body
                                        else R.string.notifications_permission_body,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.warningText,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!permissionRequestedOnce) {
                                        TextButton(
                                            onClick = {
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            },
                                            modifier = Modifier.testTag("notif_permission_allow_button"),
                                        ) {
                                            Text(stringResource(R.string.notifications_permission_allow), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                            try {
                                                context.startActivity(settingsIntent)
                                            } catch (_: Exception) {
                                                val appIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                }
                                                context.startActivity(appIntent)
                                            }
                                        },
                                        modifier = Modifier.testTag("notif_permission_settings_button"),
                                    ) {
                                        Text(stringResource(R.string.notifications_open_settings))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.error.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.error) }
            }
            if (!uiState.actionMessage.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.SUCCESS, message = uiState.actionMessage) }
            }

            // Parent/Admin: live "Who's studying now" banner/cards
            if (!isStudent && uiState.liveStatuses.isNotEmpty()) {
                item {
                    LiveStatusesCard(statuses = uiState.liveStatuses)
                }
            }

            // Parent/Admin: student selector pills
            if (!isStudent && uiState.students.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.students.forEach { st ->
                            val selected = uiState.selectedStudentId == st.id
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.selectStudent(st.id) },
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = st.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    }
                }
                return@LazyColumn
            }

            val report = uiState.report
            if (report == null) {
                item {
                    FamsCard {
                        Text("No study data available", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isStudent) "Add a course to start your first focus session."
                            else "Link a student account to view study hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                return@LazyColumn
            }

            // Server auto-stop / check-in timeout notice
            report.lastNotice?.takeIf { it.message.isNotBlank() }?.let { notice ->
                item {
                    FamsAlertBanner(
                        tone = AlertTone.WARNING,
                        title = if (notice.code == "auto_3h") "Session capped at 3 hours" else "Check-in timed out",
                        message = notice.message,
                    )
                }
            }

            val active = report.activeSession

            // Student: 45-min "Still studying?" check-in prompt card
            if (isStudent && active != null && active.checkinPending && active.status == "running") {
                item {
                    FamsCard(
                        containerColor = colors.warningBg,
                        borderColor = colors.warningBorder,
                        modifier = Modifier.testTag("focus_checkin_card"),
                    ) {
                        Text(
                            text = stringResource(R.string.checkin_alert_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.warningText,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.checkin_alert_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warningText,
                        )
                        uiState.checkinDeadlineInSeconds?.let { rem ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Auto-pauses in ${FormatUtils.formatElapsed(rem)}",
                                style = monoTextStyle(size = 12, weight = FontWeight.SemiBold),
                                color = colors.warningText,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FamsPrimaryButton(
                            text = stringResource(R.string.notif_action_yes_studying),
                            loading = uiState.isActionInFlight,
                            onClick = viewModel::confirmStillStudying,
                            modifier = Modifier.testTag("focus_checkin_yes_button"),
                        )
                    }
                }
            }

            // Student: Active timer or Start timer card
            if (isStudent) {
                item {
                    if (active != null) {
                        ActiveTimerCard(
                            courseCode = active.courseCode,
                            courseName = active.courseName,
                            status = active.status,
                            pauseReason = active.pauseReason,
                            elapsedSeconds = uiState.displayElapsedSeconds,
                            nextCheckinInSeconds = uiState.nextCheckinInSeconds,
                            capInSeconds = uiState.capInSeconds,
                            isBusy = uiState.isActionInFlight,
                            onPause = viewModel::pauseActiveSession,
                            onResume = viewModel::resumeActiveSession,
                            onStop = viewModel::stopActiveSession,
                        )
                    } else {
                        StartTimerCard(
                            courses = report.courses,
                            selectedCourseCode = uiState.selectedCourseCode,
                            isBusy = uiState.isActionInFlight,
                            onSelectCourse = viewModel::selectCourse,
                            onAddCourse = viewModel::openAddCourseDialog,
                            onStart = viewModel::startSelectedCourse,
                        )
                    }
                }
            }

            // Period totals (Today / Week / Month)
            item {
                FamsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Study totals", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(report.timezone, style = monoTextStyle(size = 10, weight = FontWeight.Normal), color = colors.textMuted)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusStatBox("Today", FormatUtils.formatHours(report.report.todaySeconds / 3600.0) + "h", report.report.dayLabel, Modifier.weight(1f))
                        FocusStatBox("This week", FormatUtils.formatHours(report.report.weekSeconds / 3600.0) + "h", report.report.weekLabel, Modifier.weight(1f))
                        FocusStatBox("This month", FormatUtils.formatHours(report.report.monthSeconds / 3600.0) + "h", report.report.monthLabel, Modifier.weight(1f))
                    }
                }
            }

            // Daily & Weekly Goals
            item {
                val dailyTargetSec = (report.goals.dailyTargetMinutes * 60).coerceAtLeast(1)
                val weeklyTargetSec = (report.goals.weeklyTargetMinutes * 60).coerceAtLeast(1)
                val dailyProgress = (report.report.todaySeconds.toFloat() / dailyTargetSec).coerceIn(0f, 1f)
                val weeklyProgress = (report.report.weekSeconds.toFloat() / weeklyTargetSec).coerceIn(0f, 1f)

                FamsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Goals", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        if (isStudent) {
                            TextButton(
                                onClick = viewModel::openGoalsDialog,
                                modifier = Modifier.testTag("focus_edit_goals_button"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    GoalBarRow(
                        label = "Daily goal",
                        value = "${FormatUtils.formatHours(report.report.todaySeconds / 3600.0)}h / ${FormatUtils.formatHours(report.goals.dailyTargetMinutes / 60.0)}h",
                        progress = dailyProgress,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GoalBarRow(
                        label = "Weekly goal",
                        value = "${FormatUtils.formatHours(report.report.weekSeconds / 3600.0)}h / ${FormatUtils.formatHours(report.goals.weeklyTargetMinutes / 60.0)}h",
                        progress = weeklyProgress,
                    )
                }
            }

            // Per-course breakdown
            if (report.report.courses.isNotEmpty()) {
                item {
                    Text("Hours by course", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                }
                itemsIndexed(report.report.courses, key = { idx, it -> "course_${idx}_${it.courseCode}" }) { _, c ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(c.courseCode, style = monoTextStyle(size = 12, weight = FontWeight.Bold), color = colors.textPrimary)
                                Text(c.courseName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${c.sessionCount} session(s)", style = monoTextStyle(size = 10, weight = FontWeight.Normal), color = colors.textMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Wk ${FormatUtils.formatHours(c.weekSeconds / 3600.0)}h", style = monoTextStyle(size = 13, weight = FontWeight.Bold), color = colors.textPrimary)
                                Text("Day ${FormatUtils.formatHours(c.todaySeconds / 3600.0)}h · Mo ${FormatUtils.formatHours(c.monthSeconds / 3600.0)}h", style = monoTextStyle(size = 10, weight = FontWeight.Normal), color = colors.textMuted)
                            }
                        }
                    }
                }
            }

            // Suggested weekly hours (server-computed)
            if (report.suggestions.isNotEmpty()) {
                val sum = report.suggestionSummary
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Suggested weekly hours", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "Total ${FormatUtils.formatHours(sum.totalSuggestedHours)}h / cap ${FormatUtils.formatHours(sum.maxWeeklyHours)}h" +
                                (if (sum.wasCapped) " (capped from ${FormatUtils.formatHours(sum.rawTotalHours)}h)" else "") +
                                (if (sum.belowTarget) " · Below weekly goal" else ""),
                            style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                            color = colors.textSecondary,
                        )
                    }
                }
                itemsIndexed(report.suggestions, key = { idx, it -> "suggestion_${idx}_${it.courseCode}" }) { _, s ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(s.courseCode, style = monoTextStyle(size = 12, weight = FontWeight.Bold), color = colors.textPrimary)
                                    if (!s.grade.isNullOrBlank()) {
                                        Text(s.grade, style = monoTextStyle(size = 10, weight = FontWeight.SemiBold), color = if (s.isWeak) colors.warningText else colors.textMuted)
                                    }
                                    if (s.excluded) {
                                        Text("Excluded", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                    }
                                }
                                Text(s.courseName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.reason, style = MaterialTheme.typography.bodySmall, color = if (s.excluded) colors.textMuted else colors.textSecondary)
                                Text(
                                    text = "This week: ${FormatUtils.formatHours(s.currentWeekHours)}h / ${FormatUtils.formatHours(s.suggestedHours)}h",
                                    style = monoTextStyle(size = 11, weight = FontWeight.Medium),
                                    color = if (s.isWeak && !s.excluded) colors.warningText else colors.activeNavText,
                                )
                            }
                            if (isStudent) {
                                TextButton(
                                    onClick = { viewModel.toggleCourseExcluded(s.courseCode, !s.excluded) },
                                    enabled = !uiState.isActionInFlight,
                                ) {
                                    Text(if (s.excluded) "Include" else "Exclude")
                                }
                            }
                        }
                    }
                }
            }

            // Recent sessions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent sessions (${report.recentSessions.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    if (report.deletedSessionCount > 0) {
                        Text("${report.deletedSessionCount} deleted", style = monoTextStyle(size = 11, weight = FontWeight.Normal), color = colors.textMuted)
                    }
                }
            }

            if (report.recentSessions.isEmpty()) {
                item {
                    FamsCard {
                        Text("No completed sessions yet.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            } else {
                itemsIndexed(report.recentSessions, key = { idx, it -> "session_${idx}_${it.id}" }) { _, sess ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${sess.courseCode} · ${sess.courseName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = FormatUtils.formatIsoTimestamp(sess.startedAt),
                                    style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                    color = colors.textMuted,
                                )
                                val note = when {
                                    sess.endReason == "auto_3h" -> "Auto-stopped at 3h cap"
                                    sess.pauseReason == "checkin_timeout" -> "Paused (check-in timeout)"
                                    sess.status != "completed" -> sess.status.replaceFirstChar { it.uppercase() }
                                    else -> null
                                }
                                if (note != null) {
                                    Text(note, style = MaterialTheme.typography.labelSmall, color = colors.warningText)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = FormatUtils.formatElapsed(sess.durationSeconds),
                                    style = monoTextStyle(size = 13, weight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                )
                                if (isStudent) {
                                    IconButton(
                                        onClick = { viewModel.requestDeleteSession(sess) },
                                        enabled = !uiState.isActionInFlight,
                                        modifier = Modifier.testTag("focus_delete_${sess.id}"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete session",
                                            tint = colors.errorText,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTimerCard(
    courseCode: String,
    courseName: String,
    status: String,
    pauseReason: String?,
    elapsedSeconds: Int,
    nextCheckinInSeconds: Int?,
    capInSeconds: Int?,
    isBusy: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val colors = FamsTheme.colors
    val isPaused = status == "paused"

    FamsCard(
        containerColor = if (isPaused) colors.warningBg else colors.successBg,
        borderColor = if (isPaused) colors.warningBorder else colors.successBorder,
        modifier = Modifier.testTag("focus_active_timer_card"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(color = if (isPaused) colors.warningDot else colors.successDot, size = 10.dp)
            Text(
                text = when {
                    isPaused && pauseReason == "checkin_timeout" -> "Paused · check-in expired"
                    isPaused -> "Paused"
                    else -> "Studying now"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isPaused) colors.warningText else colors.successText,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "$courseCode · $courseName",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = FormatUtils.formatElapsed(elapsedSeconds),
            style = monoTextStyle(size = 40, weight = FontWeight.Bold),
            color = colors.textPrimary,
            modifier = Modifier.testTag("focus_elapsed_clock"),
        )
        if (!isPaused) {
            Spacer(modifier = Modifier.height(6.dp))
            val meta = buildList {
                nextCheckinInSeconds?.let { add("Check-in in ${FormatUtils.formatElapsed(it)}") }
                capInSeconds?.let { add("3h cap in ${FormatUtils.formatElapsed(it)}") }
            }.joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, style = monoTextStyle(size = 11, weight = FontWeight.Medium), color = colors.textSecondary)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isPaused) {
                FamsPrimaryButton(
                    text = "Resume",
                    loading = isBusy,
                    onClick = onResume,
                    modifier = Modifier.weight(1f).testTag("focus_resume_button"),
                )
            } else {
                OutlinedButton(
                    onClick = onPause,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("focus_pause_button"),
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pause")
                }
            }
            OutlinedButton(
                onClick = onStop,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.errorText),
                border = BorderStroke(1.dp, colors.errorBorder),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("focus_stop_button"),
            ) {
                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Stop")
            }
        }
    }
}

@Composable
private fun StartTimerCard(
    courses: List<com.example.data.network.FocusCourseOption>,
    selectedCourseCode: String?,
    isBusy: Boolean,
    onSelectCourse: (String) -> Unit,
    onAddCourse: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = FamsTheme.colors

    FamsCard(modifier = Modifier.testTag("focus_start_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = colors.activeNavText, modifier = Modifier.size(20.dp))
                Text("Start focus session", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            }
            TextButton(
                onClick = onAddCourse,
                modifier = Modifier.testTag("focus_add_course_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add course")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (courses.isEmpty()) {
            Text(
                text = "No courses available yet. Tap Add course to create one for this semester.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                courses.forEach { course ->
                    val selected = course.courseCode == selectedCourseCode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectCourse(course.courseCode) }
                            .testTag("focus_course_${course.courseCode}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (selected) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
                            }
                            Column {
                                Text(
                                    text = course.courseCode,
                                    style = monoTextStyle(size = 11, weight = FontWeight.Bold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                )
                                Text(
                                    text = course.courseName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            FamsPrimaryButton(
                text = "Start timer",
                loading = isBusy,
                enabled = !selectedCourseCode.isNullOrBlank(),
                onClick = onStart,
                modifier = Modifier.testTag("focus_start_button"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Server time is authoritative. Prompts every 45 min; auto-stops at 3 hours.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
    }
}

@Composable
private fun LiveStatusesCard(statuses: List<StudentLiveStatus>) {
    val colors = FamsTheme.colors
    FamsCard(modifier = Modifier.testTag("focus_live_statuses_card")) {
        Text("Who's studying now", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            statuses.forEach { st ->
                val studying = st.status == "studying"
                val paused = st.status == "paused"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        studying -> colors.successBg
                        paused -> colors.warningBg
                        else -> colors.subSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            studying -> colors.successBorder
                            paused -> colors.warningBorder
                            else -> colors.border
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            StatusDot(
                                color = when {
                                    studying -> colors.successDot
                                    paused -> colors.warningDot
                                    else -> colors.textMuted.copy(alpha = 0.5f)
                                },
                                size = 9.dp,
                            )
                            Column {
                                Text(st.displayName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                                val sub = when {
                                    studying || paused -> listOfNotNull(st.courseCode, st.courseName).joinToString(" · ") +
                                        (if (st.checkinPending) " · Check-in waiting" else "")
                                    else -> "Idle"
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (studying || paused) {
                            Text(
                                text = FormatUtils.formatElapsed(st.elapsedSeconds),
                                style = monoTextStyle(size = 12, weight = FontWeight.Bold),
                                color = if (studying) colors.successText else colors.warningText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStatBox(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    val colors = FamsTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = colors.subSurface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 1)
            Text(value, style = monoTextStyle(size = 16, weight = FontWeight.Bold), color = colors.textPrimary)
            Text(sub, style = monoTextStyle(size = 9, weight = FontWeight.Normal), color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GoalBarRow(label: String, value: String, progress: Float) {
    val colors = FamsTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text(value, style = monoTextStyle(size = 12, weight = FontWeight.SemiBold), color = colors.textPrimary)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
            color = if (progress >= 1f) colors.successDot else MaterialTheme.colorScheme.primary,
            trackColor = colors.subSurface,
            strokeCap = StrokeCap.Round,
        )
    }
}
