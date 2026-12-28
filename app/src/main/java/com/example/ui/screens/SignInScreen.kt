package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.ThemeMode
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPasswordField
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.FamsTextField
import com.example.ui.components.ThemeCycleButton
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.viewmodel.ServerNotice
import com.example.ui.viewmodel.SignInUiState

@Composable
fun SignInScreen(
    uiState: SignInUiState,
    themeMode: ThemeMode,
    onCycleTheme: () -> Unit,
    onUsernameChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onServerUrlChanged: (String) -> Unit,
    onToggleServerEditor: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    val inlineErrorText = when (uiState.errorMessage) {
        null -> null
        "VALIDATION_EMPTY" -> stringResource(R.string.error_username_password_required)
        "INVALID_CREDENTIALS" -> stringResource(R.string.error_invalid_credentials)
        "ACCOUNT_DISABLED" -> stringResource(R.string.error_account_disabled)
        "RATE_LIMITED" -> if (uiState.retryAfterSeconds > 0) {
            stringResource(R.string.error_rate_limited_countdown, uiState.retryAfterSeconds)
        } else {
            stringResource(R.string.error_rate_limited_generic)
        }
        "NETWORK_GENERIC" -> stringResource(R.string.error_generic_network)
        else -> {
            val code = uiState.errorMessage.removePrefix("HTTP_").toIntOrNull()
            if (code != null) stringResource(R.string.error_unexpected_response, code)
            else uiState.errorMessage
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .safeDrawingPadding()
            .imePadding()
            .testTag("sign_in_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.brandWordmark,
                )
                ThemeCycleButton(themeMode = themeMode, onCycle = onCycleTheme)
            }

            Spacer(modifier = Modifier.height(20.dp))

            FamsCard(
                modifier = Modifier.widthIn(max = 460.dp),
                contentPadding = PaddingValues(24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.sign_in_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.brand_full_name),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.sign_in_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                if (uiState.serverNotice != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    when (uiState.serverNotice) {
                        ServerNotice.UNREACHABLE -> FamsAlertBanner(
                            tone = AlertTone.WARNING,
                            title = stringResource(R.string.error_server_unreachable_title),
                            message = stringResource(R.string.error_server_unreachable_body),
                            detail = uiState.serverNoticeDetail,
                            modifier = Modifier.testTag("server_unreachable_banner"),
                        )
                        ServerNotice.TLS_FAILED -> FamsAlertBanner(
                            tone = AlertTone.ERROR,
                            title = stringResource(R.string.error_server_unreachable_title),
                            message = stringResource(R.string.error_tls_failed),
                            detail = uiState.serverNoticeDetail,
                            modifier = Modifier.testTag("tls_error_banner"),
                        )
                    }
                }

                if (inlineErrorText != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    FamsAlertBanner(
                        tone = if (uiState.errorMessage == "RATE_LIMITED") AlertTone.WARNING else AlertTone.ERROR,
                        message = inlineErrorText,
                        modifier = Modifier.testTag("sign_in_error_banner"),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                FamsTextField(
                    value = uiState.username,
                    onValueChange = onUsernameChanged,
                    label = stringResource(R.string.label_username),
                    placeholder = stringResource(R.string.hint_username),
                    leadingIcon = Icons.Outlined.Person,
                    enabled = !uiState.isSubmitting,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    modifier = Modifier.testTag("username_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                FamsPasswordField(
                    value = uiState.password,
                    onValueChange = onPasswordChanged,
                    label = stringResource(R.string.label_password),
                    placeholder = stringResource(R.string.hint_password),
                    enabled = !uiState.isSubmitting,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                    ),
                    modifier = Modifier.testTag("password_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Compact server URL row with expand toggle
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.subSurface,
                    border = BorderStroke(1.dp, colors.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Dns,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = uiState.serverUrl,
                                style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(
                            onClick = onToggleServerEditor,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_server_url_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    if (uiState.showServerUrlEditor) R.string.server_url_hide
                                    else R.string.server_url_edit,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.activeNavText,
                            )
                            Icon(
                                imageVector = if (uiState.showServerUrlEditor) {
                                    Icons.Outlined.ExpandLess
                                } else {
                                    Icons.Outlined.ExpandMore
                                },
                                contentDescription = null,
                                tint = colors.activeNavText,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.showServerUrlEditor) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        FamsTextField(
                            value = uiState.serverUrl,
                            onValueChange = onServerUrlChanged,
                            label = stringResource(R.string.label_server_url),
                            placeholder = stringResource(R.string.hint_server_url),
                            supportingText = stringResource(
                                if (uiState.showInvalidUrlError) R.string.error_invalid_server_url
                                else R.string.server_url_helper,
                            ),
                            isError = uiState.showInvalidUrlError,
                            enabled = !uiState.isSubmitting,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() },
                            ),
                            modifier = Modifier.testTag("server_url_input"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val rateLimited = uiState.retryAfterSeconds > 0
                val buttonText = when {
                    uiState.isSubmitting -> stringResource(R.string.action_signing_in)
                    rateLimited -> stringResource(R.string.error_rate_limited_countdown, uiState.retryAfterSeconds)
                    else -> stringResource(R.string.action_sign_in)
                }

                FamsPrimaryButton(
                    text = buttonText,
                    onClick = {
                        focusManager.clearFocus()
                        onSubmit()
                    },
                    enabled = !rateLimited,
                    loading = uiState.isSubmitting,
                    modifier = Modifier.testTag("sign_in_button"),
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = colors.borderSubtle)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.forgot_password_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
