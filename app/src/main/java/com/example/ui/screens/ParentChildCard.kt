package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.ChildCard
import com.example.ui.components.FamsCard
import com.example.ui.components.StatusDot
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentChildCard(
    card: ChildCard,
    onOpenResults: () -> Unit,
    onOpenGpa: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val live = card.liveStatus
    val statusTone = live.status.lowercase()

    val (dotColor, statusBg, statusBorder, statusText, statusLabel) = when (statusTone) {
        "studying" -> StatusStyle(
            colors.successDot,
            colors.successBg,
            colors.successBorder,
            colors.successText,
            stringResource(R.string.status_studying),
        )
        "paused" -> StatusStyle(
            colors.warningDot,
            colors.warningBg,
            colors.warningBorder,
            colors.warningText,
            stringResource(R.string.status_paused),
        )
        else -> StatusStyle(
            colors.textMuted.copy(alpha = 0.6f),
            colors.subSurface,
            colors.border,
            colors.textMuted,
            stringResource(R.string.status_idle),
        )
    }

    FamsCard(
        modifier = modifier.testTag("child_card_${card.studentId}"),
        contentPadding = PaddingValues(18.dp),
    ) {
        // Header: Name + username + live badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = card.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "@${card.username}",
                        style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                        color = colors.textMuted,
                    )
                    if (!card.relationship.isNullOrBlank()) {
                        Text(
                            text = "· ${card.relationship}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    if (!card.isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.errorBg,
                            border = BorderStroke(1.dp, colors.errorBorder),
                        ) {
                            Text(
                                text = stringResource(R.string.child_inactive_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.errorText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = statusBg,
                border = BorderStroke(1.dp, statusBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusDot(color = dotColor, size = 7.dp)
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusText,
                    )
                }
            }
        }

        if (statusTone == "studying" || statusTone == "paused") {
            val detailParts = buildList {
                live.courseCode?.takeIf { it.isNotBlank() }?.let { add(it) }
                live.courseName?.takeIf { it.isNotBlank() }?.let { add(it) }
            }.joinToString(" · ")
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = statusBg,
                border = BorderStroke(1.dp, statusBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = detailParts.ifEmpty { statusLabel },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = statusText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = FormatUtils.formatElapsed(live.elapsedSeconds),
                        style = monoTextStyle(size = 12, weight = FontWeight.SemiBold),
                        color = statusText,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // GPA + Streak stat tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Verified GPA Tile
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = colors.subSurface,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.child_gpa_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                    if (card.gpa.hasVerifiedGpa && card.gpa.latestGpa != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = FormatUtils.formatGpa(card.gpa.latestGpa),
                                style = monoTextStyle(size = 20, weight = FontWeight.Bold),
                                color = colors.textPrimary,
                            )
                            if (card.gpa.maxGpa != null) {
                                Text(
                                    text = "/ ${FormatUtils.formatGpa(card.gpa.maxGpa)}",
                                    style = monoTextStyle(size = 11, weight = FontWeight.Medium),
                                    color = colors.textMuted,
                                )
                            }
                            TrendIndicator(trend = card.gpa.trend)
                        }
                        if (!card.gpa.latestSemesterLabel.isNullOrBlank()) {
                            Text(
                                text = card.gpa.latestSemesterLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.child_gpa_none),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary,
                        )
                    }
                    if (card.gpa.unverifiedResultCount > 0) {
                        Text(
                            text = stringResource(R.string.child_gpa_unverified_count, card.gpa.unverifiedResultCount),
                            style = monoTextStyle(size = 11, weight = FontWeight.Medium),
                            color = colors.warningText,
                        )
                    }
                }
            }

            // Streak Tile
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = colors.subSurface,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.child_streak_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (card.streak.currentStreak > 0) colors.warningDot else colors.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.child_streak_days, card.streak.currentStreak),
                            style = monoTextStyle(size = 20, weight = FontWeight.Bold),
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.child_streak_longest, card.streak.longestStreak),
                        style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                        color = colors.textSecondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AcUnit,
                            contentDescription = null,
                            tint = if (card.streak.freezeAvailableThisWeek) colors.activeNavText else colors.textMuted,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                if (card.streak.freezeAvailableThisWeek) R.string.child_freeze_available
                                else R.string.child_freeze_used,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (card.streak.freezeAvailableThisWeek) colors.activeNavText else colors.textMuted,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Weekly study hours progress bar
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.child_weekly_hours_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Text(
                    text = stringResource(
                        R.string.child_weekly_hours_value,
                        FormatUtils.formatHours(card.study.weekHours),
                        FormatUtils.formatHours(card.study.weeklyTargetHours),
                    ),
                    style = monoTextStyle(size = 12, weight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                )
            }
            val progress = (card.study.goalPercent / 100.0).toFloat().coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (card.study.goalPercent >= 100.0) colors.successDot else MaterialTheme.colorScheme.primary,
                trackColor = colors.subSurface,
                strokeCap = StrokeCap.Round,
            )
            Text(
                text = stringResource(R.string.child_goal_pct, card.study.goalPercent.roundToInt()),
                style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                color = colors.textMuted,
            )
        }

        // Weak courses (up to 4)
        val shownWeak = card.weakCourses.take(4)
        if (shownWeak.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.child_weak_courses_label),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shownWeak.forEach { course ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.subSurface,
                        border = BorderStroke(1.dp, colors.border),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = course.courseCode,
                                    style = monoTextStyle(size = 11, weight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = course.courseName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colors.warningBg,
                                border = BorderStroke(1.dp, colors.warningBorder),
                            ) {
                                Text(
                                    text = course.grade,
                                    style = monoTextStyle(size = 11, weight = FontWeight.Bold),
                                    color = colors.warningText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = colors.borderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(
                R.string.last_sign_in_label,
                if (card.lastLoginAt.isNullOrBlank()) stringResource(R.string.last_sign_in_never)
                else FormatUtils.formatIsoTimestamp(card.lastLoginAt),
            ),
            style = monoTextStyle(size = 11, weight = FontWeight.Normal),
            color = colors.textMuted,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenResults)
                    .testTag("child_results_link_${card.studentId}"),
                shape = RoundedCornerShape(10.dp),
                color = colors.subSurface,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.child_open_results),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.activeNavText,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenGpa)
                    .testTag("child_gpa_link_${card.studentId}"),
                shape = RoundedCornerShape(10.dp),
                color = colors.subSurface,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrackChanges,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.child_open_gpa),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.activeNavText,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = colors.activeNavText,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendIndicator(trend: String) {
    val colors = FamsTheme.colors
    val (icon, tint) = when (trend.lowercase()) {
        "up" -> Icons.AutoMirrored.Outlined.TrendingUp to colors.successText
        "down" -> Icons.AutoMirrored.Outlined.TrendingDown to colors.errorText
        "flat" -> Icons.AutoMirrored.Outlined.TrendingFlat to colors.textMuted
        else -> return
    }
    Icon(
        imageVector = icon,
        contentDescription = trend,
        tint = tint,
        modifier = Modifier.size(18.dp),
    )
}

private data class StatusStyle(
    val dot: androidx.compose.ui.graphics.Color,
    val bg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
    val text: androidx.compose.ui.graphics.Color,
    val label: String,
)
