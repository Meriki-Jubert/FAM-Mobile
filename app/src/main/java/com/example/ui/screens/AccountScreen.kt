package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.ApiFailure
import com.example.data.network.User
import com.example.data.network.UserRole
import com.example.data.preferences.ThemeMode
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPasswordField
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.FamsTextField
import com.example.ui.components.ThemeSegmentedSelector
import com.example.ui.components.passwordErrorText
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.AccountUiState
import com.example.ui.viewmodel.HealthTestState

@Composable
fun AccountScreen(
    user: User,
    themeMode: ThemeMode,
    uiState: AccountUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onServerUrlChanged: (String) -> Unit,
    onSaveServerUrl: () -> Unit,
    onTestConnection: () -> Unit,
    onCurrentPasswordChanged: (String) -> Unit,
    onNewPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmitChangePassword: () -> Unit,
    onRequestSignOut: () -> Unit,
    onDismissSignOut: () -> Unit,
    onConfirmSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val focusManager = LocalFocusManager.current

    val roleLabel = when (user.userRole) {
        UserRole.ADMIN -> stringResource(R.string.role_admin)
        UserRole.PARENT -> stringResource(R.string.role_parent)
        UserRole.STUDENT -> stringResource(R.string.role_student)
        null -> user.role
    }

    val passwordError = passwordErrorText(uiState.passwordErrorCode)

    if (uiState.showSignOutDialog) {
        AlertDialog(
            onDismissRequest = onDismissSignOut,
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.sign_out_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissSignOut()
                        onConfirmSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        color = colors.errorText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSignOut) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.textSecondary,
                    )
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("account_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.account_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
            )

            // Profile card
            FamsCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "@${user.username}",
                            style = monoTextStyle(size = 13, weight = FontWeight.Medium),
                            color = colors.textMuted,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.subSurface,
                        border = BorderStroke(1.dp, colors.border),
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.activeNavText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        R.string.last_sign_in_label,
                        if (user.lastLoginAt.isNullOrBlank()) stringResource(R.string.last_sign_in_never)
                        else FormatUtils.formatIsoTimestamp(user.lastLoginAt),
                    ),
                    style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                    color = colors.textSecondary,
                )
            }

            // Appearance card
            FamsCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = stringResource(R.string.appearance_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.appearance_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                ThemeSegmentedSelector(
                    selectedMode = themeMode,
                    onSelect = onSelectTheme,
                )
            }

            // Server URL + Health test card
            FamsCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = stringResource(R.string.account_server_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FamsTextField(
                    value = uiState.serverUrlInput,
                    onValueChange = onServerUrlChanged,
                    label = stringResource(R.string.label_server_url),
                    placeholder = stringResource(R.string.hint_server_url),
                    supportingText = stringResource(
                        if (uiState.serverUrlError) R.string.error_invalid_server_url
                        else R.string.server_url_helper,
                    ),
                    isError = uiState.serverUrlError,
                    leadingIcon = Icons.Outlined.Dns,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.testTag("account_server_url_input"),
                )

                if (uiState.serverSavedNotice) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FamsAlertBanner(
                        tone = AlertTone.SUCCESS,
                        message = stringResource(R.string.server_saved_success),
                        modifier = Modifier.testTag("account_server_saved_banner"),
                    )
                }

                when (val test = uiState.healthTestState) {
                    is HealthTestState.Result -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        val dbLabel = test.health.database ?: "unknown"
                        FamsAlertBanner(
                            tone = if (test.health.isHealthy) AlertTone.SUCCESS else AlertTone.WARNING,
                            message = stringResource(
                                if (test.health.isHealthy) R.string.server_health_ok
                                else R.string.server_health_degraded,
                                dbLabel,
                            ),
                            modifier = Modifier.testTag("account_health_result_banner"),
                        )
                    }

                    is HealthTestState.Failed -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        val msg = when (test.failure) {
                            is ApiFailure.TlsFailure -> stringResource(R.string.error_tls_failed)
                            is ApiFailure.InvalidServerUrl -> stringResource(R.string.error_invalid_server_url)
                            is ApiFailure.HttpError -> stringResource(R.string.error_unexpected_response, test.failure.statusCode)
                            else -> stringResource(R.string.error_server_unreachable_body)
                        }
                        val detail = when (val f = test.failure) {
                            is ApiFailure.TlsFailure -> f.message
                            is ApiFailure.NetworkUnreachable -> f.message
                            else -> null
                        }
                        FamsAlertBanner(
                            tone = AlertTone.ERROR,
                            message = msg,
                            detail = detail,
                            modifier = Modifier.testTag("account_health_error_banner"),
                        )
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isTesting = uiState.healthTestState is HealthTestState.Testing
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            onTestConnection()
                        },
                        enabled = !isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_connection_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.activeNavText,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.NetworkCheck,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isTesting) R.string.action_testing_connection
                                else R.string.action_test_connection,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }

                    FamsPrimaryButton(
                        text = stringResource(R.string.action_save_server),
                        onClick = {
                            focusManager.clearFocus()
                            onSaveServerUrl()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_server_url_button"),
                    )
                }
            }

            // Change password card
            FamsCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = stringResource(R.string.account_change_password_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )

                if (uiState.passwordSuccess) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FamsAlertBanner(
                        tone = AlertTone.SUCCESS,
                        message = stringResource(R.string.success_password_changed),
                        modifier = Modifier.testTag("account_password_success_banner"),
                    )
                }

                if (passwordError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FamsAlertBanner(
                        tone = AlertTone.ERROR,
                        message = passwordError,
                        modifier = Modifier.testTag("account_password_error_banner"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                FamsPasswordField(
                    value = uiState.currentPassword,
                    onValueChange = onCurrentPasswordChanged,
                    label = stringResource(R.string.label_current_password),
                    placeholder = stringResource(R.string.hint_password),
                    enabled = !uiState.isChangingPassword,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    toggleTestTag = "account_toggle_current_pw",
                    modifier = Modifier.testTag("account_current_password_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                FamsPasswordField(
                    value = uiState.newPassword,
                    onValueChange = onNewPasswordChanged,
                    label = stringResource(R.string.label_new_password),
                    placeholder = stringResource(R.string.hint_new_password),
                    enabled = !uiState.isChangingPassword,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    toggleTestTag = "account_toggle_new_pw",
                    modifier = Modifier.testTag("account_new_password_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                FamsPasswordField(
                    value = uiState.confirmPassword,
                    onValueChange = onConfirmPasswordChanged,
                    label = stringResource(R.string.label_confirm_password),
                    placeholder = stringResource(R.string.hint_new_password),
                    enabled = !uiState.isChangingPassword,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onSubmitChangePassword()
                        },
                    ),
                    toggleTestTag = "account_toggle_confirm_pw",
                    modifier = Modifier.testTag("account_confirm_password_input"),
                )
                Spacer(modifier = Modifier.height(16.dp))
                FamsPrimaryButton(
                    text = stringResource(
                        if (uiState.isChangingPassword) R.string.action_updating_password
                        else R.string.action_update_password,
                    ),
                    onClick = {
                        focusManager.clearFocus()
                        onSubmitChangePassword()
                    },
                    loading = uiState.isChangingPassword,
                    modifier = Modifier.testTag("account_update_password_button"),
                )
            }

            // Sign Out button
            OutlinedButton(
                onClick = onRequestSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("account_sign_out_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.errorBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.errorBg,
                    contentColor = colors.errorText,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_sign_out),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Text(
                text = stringResource(R.string.version_footer),
                style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                color = colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
        }
    }
}
