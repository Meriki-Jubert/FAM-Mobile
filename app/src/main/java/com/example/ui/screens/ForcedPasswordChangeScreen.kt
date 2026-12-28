package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.User
import com.example.data.preferences.ThemeMode
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPasswordField
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.ThemeCycleButton
import com.example.ui.components.passwordErrorText
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.viewmodel.ForcedPasswordUiState

@Composable
fun ForcedPasswordChangeScreen(
    user: User,
    uiState: ForcedPasswordUiState,
    themeMode: ThemeMode,
    onCycleTheme: () -> Unit,
    onCurrentPasswordChanged: (String) -> Unit,
    onNewPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val focusManager = LocalFocusManager.current
    val errorText = passwordErrorText(uiState.errorCode, uiState.errorMessage)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .safeDrawingPadding()
            .imePadding()
            .testTag("forced_password_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.warningBg,
                    border = BorderStroke(1.dp, colors.warningBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LockReset,
                            contentDescription = null,
                            tint = colors.warningText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.forced_pw_badge),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.warningText,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.forced_pw_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.forced_pw_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${user.displayName} (@${user.username})",
                    style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                    color = colors.textMuted,
                )

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    FamsAlertBanner(
                        tone = AlertTone.ERROR,
                        message = errorText,
                        modifier = Modifier.testTag("forced_password_error"),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                FamsPasswordField(
                    value = uiState.currentPassword,
                    onValueChange = onCurrentPasswordChanged,
                    label = stringResource(R.string.label_current_password),
                    placeholder = stringResource(R.string.hint_password),
                    enabled = !uiState.isSubmitting && !uiState.isSigningOut,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    toggleTestTag = "forced_toggle_current_pw",
                    modifier = Modifier.testTag("forced_current_password_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                FamsPasswordField(
                    value = uiState.newPassword,
                    onValueChange = onNewPasswordChanged,
                    label = stringResource(R.string.label_new_password),
                    placeholder = stringResource(R.string.hint_new_password),
                    enabled = !uiState.isSubmitting && !uiState.isSigningOut,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    toggleTestTag = "forced_toggle_new_pw",
                    modifier = Modifier.testTag("forced_new_password_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                FamsPasswordField(
                    value = uiState.confirmPassword,
                    onValueChange = onConfirmPasswordChanged,
                    label = stringResource(R.string.label_confirm_password),
                    placeholder = stringResource(R.string.hint_new_password),
                    enabled = !uiState.isSubmitting && !uiState.isSigningOut,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                    ),
                    toggleTestTag = "forced_toggle_confirm_pw",
                    modifier = Modifier.testTag("forced_confirm_password_input"),
                )

                Spacer(modifier = Modifier.height(20.dp))

                FamsPrimaryButton(
                    text = stringResource(
                        if (uiState.isSubmitting) R.string.action_updating_password
                        else R.string.action_update_password,
                    ),
                    onClick = {
                        focusManager.clearFocus()
                        onSubmit()
                    },
                    loading = uiState.isSubmitting,
                    enabled = !uiState.isSigningOut,
                    modifier = Modifier.testTag("forced_update_password_button"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    enabled = !uiState.isSubmitting && !uiState.isSigningOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("forced_sign_out_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (uiState.isSigningOut) R.string.action_signing_out
                            else R.string.action_sign_out,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
