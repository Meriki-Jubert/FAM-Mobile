package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.AiMessageDTO
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.viewmodel.ParentAiUiState
import com.example.ui.viewmodel.ParentAiViewModel

/**
 * Parent-only floating AI Helper bubble (52dp circle, bottom-right above 64dp bottom nav)
 * and overlay chat panel preserving history across tab switches.
 */
@Composable
fun ParentAiBubbleAndOverlay(
    uiState: ParentAiUiState,
    viewModel: ParentAiViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors

    Box(modifier = modifier.fillMaxSize()) {
        // Dim scrim when chat panel is open
        AnimatedVisibility(
            visible = uiState.isOpen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.appBackground.copy(alpha = 0.55f))
                    .clickable(onClick = viewModel::close),
            )
        }

        // Overlay chat panel: top=64dp, bottom=76dp, horizontal=8dp (does NOT cover bottom nav!)
        AnimatedVisibility(
            visible = uiState.isOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut() + scaleOut(targetScale = 0.95f),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 64.dp, bottom = 76.dp, start = 8.dp, end = 8.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().testTag("parent_ai_panel"),
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 8.dp,
            ) {
                ParentAiPanelContent(uiState = uiState, viewModel = viewModel)
            }
        }

        // Floating circular FAB: 52dp diameter, end=16dp, bottom=84dp above bottom nav!
        if (!uiState.isOpen) {
            FloatingActionButton(
                onClick = viewModel::toggleOpen,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 84.dp)
                    .size(52.dp)
                    .testTag("parent_ai_fab"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open Parent AI Helper",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun ParentAiPanelContent(
    uiState: ParentAiUiState,
    viewModel: ParentAiViewModel,
) {
    val colors = FamsTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = colors.activeNavText, modifier = Modifier.size(18.dp))
                    Text("Parent AI Helper", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                }
                uiState.status?.usage?.let { usage ->
                    Text(
                        text = "${usage.usedMessages} / ${usage.dailyLimit} today",
                        style = monoTextStyle(size = 11, weight = FontWeight.Medium),
                        color = colors.textMuted,
                    )
                }
            }
            Row {
                IconButton(onClick = viewModel::toggleHistoryList) {
                    Icon(Icons.Outlined.History, contentDescription = "Chat history", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = viewModel::startNewChat) {
                    Icon(Icons.Outlined.AddComment, contentDescription = "New chat", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = viewModel::close, modifier = Modifier.testTag("parent_ai_close")) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close AI Helper", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
        HorizontalDivider(color = colors.border)

        if (!uiState.error.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.error)
            }
        }

        if (uiState.isLoadingStatus && uiState.status == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            return
        }

        // First-use privacy notice gate
        if (uiState.status != null && !uiState.status.noticeAcknowledged) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = colors.activeNavText, modifier = Modifier.size(36.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("Privacy notice", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your server replaces your children's real names with \"Child 1\", \"Child 2\", etc. before sending questions to an external AI provider, then restores names locally in the reply. If a name is ambiguous, FAMS asks locally without calling AI or using daily quota.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(18.dp))
                FamsPrimaryButton(
                    text = if (uiState.isAcknowledgingNotice) "Saving…" else "I understand & continue",
                    onClick = viewModel::acknowledgeNotice,
                    loading = uiState.isAcknowledgingNotice,
                    modifier = Modifier.testTag("ai_acknowledge_notice_button"),
                )
            }
            return
        }

        // Conversation history drawer
        if (uiState.showHistoryList) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.conversations.isEmpty()) {
                    item {
                        Text("No saved conversations yet.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                } else {
                    items(uiState.conversations, key = { it.id }) { conv ->
                        val active = conv.id == uiState.activeConversationId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) colors.unreadHighlight else colors.subSurface,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openConversation(conv.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${conv.messageCount} messages", style = monoTextStyle(size = 10, weight = FontWeight.Normal), color = colors.textMuted)
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chat", tint = colors.errorText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        // Messages list
        if (uiState.isLoadingMessages) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.messages.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Ask about your linked children's progress, weak courses, or study streaks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                            )
                        }
                    }
                } else {
                    items(uiState.messages, key = { it.id }) { msg ->
                        AiMessageBubble(msg)
                    }
                }
                if (uiState.isSending) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(4.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Thinking… (AI replies can take up to 90s)", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.border)

        val aiAvailable = uiState.status?.availability?.available != false
        val limitReached = uiState.status?.usage?.let { it.remainingMessages <= 0 } == true
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.draft,
                onValueChange = viewModel::onDraftChanged,
                enabled = !uiState.isSending && aiAvailable && !limitReached,
                placeholder = {
                    Text(
                        when {
                            !aiAvailable -> "No AI providers enabled"
                            limitReached -> "Daily AI limit reached"
                            else -> "Ask a question…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.inputBackground,
                    unfocusedContainerColor = colors.inputBackground,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = colors.inputBorder,
                ),
                modifier = Modifier.weight(1f).testTag("parent_ai_input"),
            )
            IconButton(
                onClick = viewModel::sendMessage,
                enabled = !uiState.isSending && uiState.draft.isNotBlank() && aiAvailable && !limitReached,
                modifier = Modifier.size(48.dp).testTag("parent_ai_send"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Send message",
                    tint = if (!uiState.isSending && uiState.draft.isNotBlank() && aiAvailable && !limitReached) {
                        colors.activeNavText
                    } else colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun AiMessageBubble(message: AiMessageDTO) {
    val colors = FamsTheme.colors
    val isUser = message.sender == "user"

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isUser) MaterialTheme.colorScheme.primary else colors.subSurface,
            border = if (isUser) null else BorderStroke(1.dp, colors.border),
            modifier = Modifier.padding(
                start = if (isUser) 40.dp else 0.dp,
                end = if (isUser) 0.dp else 32.dp,
            ),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                )
                if (!isUser) {
                    val badge = if (!message.isAiGenerated) {
                        "Local clarification"
                    } else {
                        message.providerName ?: "AI"
                    }
                    Text(
                        text = badge,
                        style = monoTextStyle(size = 9, weight = FontWeight.Medium),
                        color = colors.textMuted,
                    )
                }
            }
        }
    }
}
