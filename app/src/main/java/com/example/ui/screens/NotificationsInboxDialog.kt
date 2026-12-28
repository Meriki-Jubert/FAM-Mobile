package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.NotificationDTO
import com.example.focus.FocusClockUtils
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.NotificationsUiState

@Composable
fun NotificationsBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeText = FocusClockUtils.formatUnreadBadge(unreadCount)
    Box(modifier = modifier) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp).testTag("top_bar_notifications_bell"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = stringResource(R.string.notifications_cd),
                tint = FamsTheme.colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = 7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDC2626))
                    .padding(horizontal = if (badgeText.length > 1) 4.dp else 0.dp)
                    .heightIn(min = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    style = monoTextStyle(size = 9, weight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
            }
        }
    }
}

@Composable
fun NotificationsInboxOverlay(
    uiState: NotificationsUiState,
    onClose: () -> Unit,
    onSetUnreadOnly: (Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onClickNotification: (NotificationDTO) -> Unit,
) {
    val colors = FamsTheme.colors
    BackHandler(onBack = onClose)

    Surface(
        modifier = Modifier.fillMaxSize().testTag("notifications_inbox_overlay"),
        color = colors.appBackground,
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.notifications_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            enabled = !uiState.isMarking,
                            modifier = Modifier.testTag("notifications_mark_all_read"),
                        ) {
                            Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.notifications_mark_all_read))
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("notifications_close_button")) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close notifications", tint = colors.textSecondary)
                    }
                }
            }
            HorizontalDivider(color = colors.border)

            // Filter pills: All / Unread
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(false to "All", true to "Unread (${uiState.unreadCount})").forEach { (isUnread, label) ->
                    val selected = uiState.unreadOnly == isUnread
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSetUnreadOnly(isUnread) },
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            if (!uiState.error.isNullOrBlank()) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.error)
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            } else if (uiState.notifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(
                            if (uiState.unreadOnly) R.string.notifications_empty_unread
                            else R.string.notifications_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(uiState.notifications, key = { idx, it -> "${idx}_${it.id}" }) { _, dto ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onClickNotification(dto) }
                                .testTag("notification_item_${dto.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (!dto.isRead) colors.unreadHighlight else colors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (!dto.isRead) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else colors.border,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dto.title.ifBlank { dto.eventType },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (!dto.isRead) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    if (!dto.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                                Text(
                                    text = dto.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                                Text(
                                    text = FormatUtils.formatIsoTimestamp(dto.createdAt),
                                    style = monoTextStyle(size = 10, weight = FontWeight.Normal),
                                    color = colors.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
