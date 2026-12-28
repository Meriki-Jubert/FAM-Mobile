package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.ApiFailure
import com.example.data.network.BackupStatus
import com.example.data.network.DashboardPayload
import com.example.data.network.User
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.StatusDot
import com.example.ui.navigation.FamsRoutes
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.DashboardUiState

@Composable
fun OverviewScreen(
    fallbackUser: User,
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    onOpenChildResults: (String) -> Unit = { onNavigateToTab(FamsRoutes.RESULTS) },
    onOpenChildGpa: (String) -> Unit = { onNavigateToTab(FamsRoutes.RESULTS) },
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (uiState) {
            is DashboardUiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = colors.subSurface,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.overview_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            is DashboardUiState.Error -> {
                val message = when (uiState.failure) {
                    is ApiFailure.TlsFailure -> stringResource(R.string.error_tls_failed)
                    is ApiFailure.NetworkUnreachable -> stringResource(R.string.error_generic_network)
                    is ApiFailure.HttpError -> uiState.failure.message
                        ?: stringResource(R.string.error_unexpected_response, uiState.failure.statusCode)
                    else -> stringResource(R.string.error_generic_network)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    WelcomeCard(
                        displayName = fallbackUser.displayName,
                        subtitle = stringResource(R.string.overview_error_title),
                        isRefreshing = false,
                        onRefresh = onRefresh,
                    )
                    FamsAlertBanner(
                        tone = AlertTone.ERROR,
                        title = stringResource(R.string.overview_error_title),
                        message = message,
                    )
                    FamsPrimaryButton(
                        text = stringResource(R.string.action_retry),
                        onClick = onRefresh,
                        modifier = Modifier.testTag("overview_retry_button"),
                    )
                }
            }

            is DashboardUiState.Success -> {
                when (val payload = uiState.payload) {
                    is DashboardPayload.Admin -> AdminOverviewList(
                        payload = payload,
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        onNavigateToTab = onNavigateToTab,
                    )

                    is DashboardPayload.Parent -> ParentOverviewList(
                        payload = payload,
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        onNavigateToTab = onNavigateToTab,
                        onOpenChildResults = onOpenChildResults,
                        onOpenChildGpa = onOpenChildGpa,
                    )

                    is DashboardPayload.Student -> StudentOverviewList(
                        payload = payload,
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        onNavigateToTab = onNavigateToTab,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewList(
    payload: DashboardPayload.Admin,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onNavigateToTab: (String) -> Unit,
) {
    val stats = payload.stats
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WelcomeCard(
                displayName = payload.user.displayName,
                subtitle = stringResource(R.string.admin_subtitle),
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
            )
        }

        // 2x2 stat grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.stat_active_users),
                        value = stats.activeUsers.toString(),
                        sub = stringResource(R.string.stat_active_users_sub, stats.totalUsers, stats.disabledUsers),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.stat_students),
                        value = stats.students.toString(),
                        sub = stringResource(R.string.stat_students_sub, stats.parents, stats.admins),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.stat_family_links),
                        value = stats.familyLinks.toString(),
                        sub = stringResource(R.string.stat_family_links_sub),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.stat_active_sessions),
                        value = stats.activeSessions.toString(),
                        sub = stringResource(R.string.stat_active_sessions_sub),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Last Successful Backup card
        item {
            BackupStatusCard(backup = payload.backupStatus)
        }

        // Quick links
        item {
            SectionTitle(stringResource(R.string.quick_access_title))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickLinkRow(
                    icon = Icons.Outlined.MenuBook,
                    title = stringResource(R.string.tab_study),
                    description = stringResource(R.string.admin_quick_study_desc),
                    onClick = { onNavigateToTab(FamsRoutes.STUDY) },
                    testTag = "quick_link_study",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.Groups,
                    title = stringResource(R.string.tab_users),
                    description = stringResource(R.string.admin_quick_users_desc),
                    onClick = { onNavigateToTab(FamsRoutes.USERS) },
                    testTag = "quick_link_users",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.Policy,
                    title = stringResource(R.string.tab_audit),
                    description = stringResource(R.string.admin_quick_audit_desc),
                    onClick = { onNavigateToTab(FamsRoutes.AUDIT) },
                    testTag = "quick_link_audit",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.AccountCircle,
                    title = stringResource(R.string.tab_account),
                    description = stringResource(R.string.admin_quick_account_desc),
                    onClick = { onNavigateToTab(FamsRoutes.ACCOUNT) },
                    testTag = "quick_link_account",
                )
            }
        }
    }
}

@Composable
private fun ParentOverviewList(
    payload: DashboardPayload.Parent,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    onOpenChildResults: (String) -> Unit,
    onOpenChildGpa: (String) -> Unit,
) {
    val studyingCards = payload.childCards.filter {
        it.liveStatus.status.equals("studying", ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WelcomeCard(
                displayName = payload.user.displayName,
                subtitle = stringResource(R.string.parent_subtitle),
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
            )
        }

        if (studyingCards.isNotEmpty()) {
            item {
                StudyingNowBanner(studyingCards = studyingCards)
            }
        }

        if (payload.childCards.isEmpty()) {
            item {
                FamsCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FamilyRestroom,
                            contentDescription = null,
                            tint = FamsTheme.colors.textMuted,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = stringResource(R.string.parent_no_children_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = FamsTheme.colors.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.parent_no_children_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = FamsTheme.colors.textSecondary,
                        )
                    }
                }
            }
        } else {
            items(payload.childCards, key = { it.studentId }) { card ->
                ParentChildCard(
                    card = card,
                    onOpenResults = { onOpenChildResults(card.studentId) },
                    onOpenGpa = { onOpenChildGpa(card.studentId) },
                )
            }
        }

        item {
            SectionTitle(stringResource(R.string.quick_access_title))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickLinkRow(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.tab_results),
                    description = stringResource(R.string.parent_quick_results_desc),
                    onClick = { onNavigateToTab(FamsRoutes.RESULTS) },
                    testTag = "quick_link_results",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.MenuBook,
                    title = stringResource(R.string.tab_study),
                    description = stringResource(R.string.parent_quick_study_desc),
                    onClick = { onNavigateToTab(FamsRoutes.STUDY) },
                    testTag = "quick_link_study",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.tab_history),
                    description = stringResource(R.string.parent_quick_history_desc),
                    onClick = { onNavigateToTab(FamsRoutes.HISTORY) },
                    testTag = "quick_link_history",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.AccountCircle,
                    title = stringResource(R.string.tab_account),
                    description = stringResource(R.string.parent_quick_account_desc),
                    onClick = { onNavigateToTab(FamsRoutes.ACCOUNT) },
                    testTag = "quick_link_account",
                )
            }
        }
    }
}

@Composable
private fun StudentOverviewList(
    payload: DashboardPayload.Student,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onNavigateToTab: (String) -> Unit,
) {
    val colors = FamsTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WelcomeCard(
                displayName = payload.user.displayName,
                subtitle = stringResource(R.string.student_subtitle),
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
            )
        }

        item {
            FamsCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FamilyRestroom,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.linked_parents_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (payload.linkedParents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.linked_parents_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        payload.linkedParents.forEach { parent ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = colors.subSurface,
                                border = BorderStroke(1.dp, colors.border),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = parent.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = colors.textPrimary,
                                        )
                                        Text(
                                            text = "@${parent.username}",
                                            style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                            color = colors.textMuted,
                                        )
                                    }
                                    if (!parent.relationship.isNullOrBlank()) {
                                        Text(
                                            text = parent.relationship,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(stringResource(R.string.quick_access_title))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickLinkRow(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.tab_results),
                    description = stringResource(R.string.student_quick_results_desc),
                    onClick = { onNavigateToTab(FamsRoutes.RESULTS) },
                    testTag = "quick_link_results",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.TrackChanges,
                    title = stringResource(R.string.tab_gpa),
                    description = stringResource(R.string.student_quick_gpa_desc),
                    onClick = { onNavigateToTab(FamsRoutes.GPA) },
                    testTag = "quick_link_gpa",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.MenuBook,
                    title = stringResource(R.string.tab_study),
                    description = stringResource(R.string.student_quick_study_desc),
                    onClick = { onNavigateToTab(FamsRoutes.STUDY) },
                    testTag = "quick_link_study",
                )
                QuickLinkRow(
                    icon = Icons.Outlined.AccountCircle,
                    title = stringResource(R.string.tab_account),
                    description = stringResource(R.string.student_quick_account_desc),
                    onClick = { onNavigateToTab(FamsRoutes.ACCOUNT) },
                    testTag = "quick_link_account",
                )
            }
        }
    }
}

@Composable
private fun WelcomeCard(
    displayName: String,
    subtitle: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val colors = FamsTheme.colors
    FamsCard(contentPadding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.welcome_greeting, displayName),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("overview_refresh_button"),
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.activeNavText,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    FamsCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = monoTextStyle(size = 26, weight = FontWeight.Bold),
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = sub,
            style = monoTextStyle(size = 11, weight = FontWeight.Normal),
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BackupStatusCard(backup: BackupStatus) {
    val colors = FamsTheme.colors
    val normalized = backup.status.lowercase()

    val isOk = backup.available && normalized == "ok"
    val isFailed = normalized == "failed"

    val bg = when {
        isOk -> colors.successBg
        isFailed -> colors.errorBg
        else -> colors.surface
    }
    val border = when {
        isOk -> colors.successBorder
        isFailed -> colors.errorBorder
        else -> colors.border
    }
    val accent = when {
        isOk -> colors.successText
        isFailed -> colors.errorText
        else -> colors.textSecondary
    }
    val badgeIcon = when {
        isOk -> Icons.Outlined.CheckCircle
        isFailed -> Icons.Outlined.ErrorOutline
        else -> Icons.Outlined.Schedule
    }
    val badgeLabel = when {
        isOk -> stringResource(R.string.backup_status_ok)
        isFailed -> stringResource(R.string.backup_status_failed)
        !backup.available -> stringResource(R.string.backup_status_unavailable)
        else -> stringResource(R.string.backup_status_none)
    }

    FamsCard(
        containerColor = bg,
        borderColor = border,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("backup_status_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Backup,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.backup_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.backup_archives_format, backup.archiveCount, backup.retentionLimit),
            style = monoTextStyle(size = 14, weight = FontWeight.SemiBold),
            color = accent,
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (!backup.lastSuccessAt.isNullOrBlank()) {
            Text(
                text = stringResource(
                    R.string.backup_last_success_label,
                    FormatUtils.formatIsoTimestamp(backup.lastSuccessAt),
                ),
                style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                color = accent,
            )
        } else if (!isFailed) {
            Text(
                text = stringResource(R.string.backup_no_record),
                style = MaterialTheme.typography.bodySmall,
                color = accent,
            )
        }

        if (isFailed && !backup.lastAttemptAt.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.backup_last_attempt_label,
                    FormatUtils.formatIsoTimestamp(backup.lastAttemptAt),
                ),
                style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                color = accent,
            )
        }

        if (backup.lastArchiveSizeBytes != null && backup.lastArchiveSizeBytes > 0L) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.backup_size_label,
                    FormatUtils.formatBytes(backup.lastArchiveSizeBytes),
                ),
                style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                color = accent,
            )
        }

        if (isFailed && !backup.lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.backup_error_label, backup.lastError),
                style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                color = colors.errorText,
            )
        }
    }
}

@Composable
private fun StudyingNowBanner(studyingCards: List<com.example.data.network.ChildCard>) {
    val colors = FamsTheme.colors
    val title = if (studyingCards.size == 1) {
        stringResource(R.string.studying_now_banner_single, studyingCards.first().displayName)
    } else {
        stringResource(R.string.studying_now_banner_multi, studyingCards.size)
    }

    FamsCard(
        containerColor = colors.successBg,
        borderColor = colors.successBorder,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("studying_now_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatusDot(color = colors.successDot, size = 10.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.successText,
                )
                studyingCards.forEach { card ->
                    val course = listOfNotNull(card.liveStatus.courseCode, card.liveStatus.courseName)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    val line = buildString {
                        if (studyingCards.size > 1) append("${card.displayName}: ")
                        if (course.isNotEmpty()) append(course).append(" · ")
                        append(FormatUtils.formatElapsed(card.liveStatus.elapsedSeconds))
                        if (card.liveStatus.checkinPending) {
                            append(" · ")
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = line,
                            style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                            color = colors.successText,
                        )
                        if (card.liveStatus.checkinPending) {
                            Text(
                                text = stringResource(R.string.studying_now_checkin),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.warningText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = FamsTheme.colors.textSecondary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun QuickLinkRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = FamsTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = colors.subSurface,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
