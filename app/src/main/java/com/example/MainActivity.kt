package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.ThemeMode
import com.example.focus.FocusTimerService
import com.example.notifications.FamsNotificationHelper
import com.example.notifications.NotificationsSyncWorker
import com.example.ui.screens.FamsShell
import com.example.ui.screens.ForcedPasswordChangeScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.FamsTheme
import com.example.ui.viewmodel.SessionState
import com.example.ui.viewmodel.SessionViewModel

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkTab by mutableStateOf<String?>(null)
    private var pendingOpenNotifications by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLink(intent)

        val repository = (application as FamsApplication).container.repository

        setContent {
            val sessionViewModel: SessionViewModel = viewModel(
                factory = SessionViewModel.Factory(repository),
            )
            val themeMode by sessionViewModel.themeMode.collectAsStateWithLifecycle()
            val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
            val signInState by sessionViewModel.signInState.collectAsStateWithLifecycle()
            val forcedPasswordState by sessionViewModel.forcedPasswordState.collectAsStateWithLifecycle()

            val isDark = when (themeMode) {
                ThemeMode.AUTO -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }

            val cleanSignOut: () -> Unit = {
                FocusTimerService.stop(applicationContext)
                NotificationsSyncWorker.cancel(applicationContext)
                sessionViewModel.signOut()
            }
            val cleanExpired: () -> Unit = {
                FocusTimerService.stop(applicationContext)
                NotificationsSyncWorker.cancel(applicationContext)
                sessionViewModel.onSessionExpired()
            }

            FamsTheme(themeMode = themeMode) {
                when (val state = sessionState) {
                    is SessionState.Checking -> SplashScreen()

                    is SessionState.SignedOut -> SignInScreen(
                        uiState = signInState,
                        themeMode = themeMode,
                        onCycleTheme = sessionViewModel::cycleTheme,
                        onUsernameChanged = sessionViewModel::onUsernameChanged,
                        onPasswordChanged = sessionViewModel::onPasswordChanged,
                        onServerUrlChanged = sessionViewModel::onSignInServerUrlChanged,
                        onToggleServerEditor = sessionViewModel::toggleServerUrlEditor,
                        onSubmit = sessionViewModel::submitSignIn,
                    )

                    is SessionState.MustChangePassword -> ForcedPasswordChangeScreen(
                        user = state.user,
                        uiState = forcedPasswordState,
                        themeMode = themeMode,
                        onCycleTheme = sessionViewModel::cycleTheme,
                        onCurrentPasswordChanged = sessionViewModel::onForcedCurrentPasswordChanged,
                        onNewPasswordChanged = sessionViewModel::onForcedNewPasswordChanged,
                        onConfirmPasswordChanged = sessionViewModel::onForcedConfirmPasswordChanged,
                        onSubmit = sessionViewModel::submitForcedPasswordChange,
                        onSignOut = cleanSignOut,
                    )

                    is SessionState.Authenticated -> FamsShell(
                        user = state.user,
                        repository = repository,
                        themeMode = themeMode,
                        deepLinkTab = pendingDeepLinkTab,
                        openNotificationsRequest = pendingOpenNotifications,
                        onDeepLinkConsumed = {
                            pendingDeepLinkTab = null
                            pendingOpenNotifications = false
                        },
                        onCycleTheme = sessionViewModel::cycleTheme,
                        onSelectTheme = sessionViewModel::setThemeMode,
                        onUserUpdated = sessionViewModel::onUserUpdated,
                        onSessionExpired = cleanExpired,
                        onPasswordChangeRequired = sessionViewModel::onPasswordChangeRequired,
                        onSignOut = cleanSignOut,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        if (intent == null) return
        val tab = intent.getStringExtra(FamsNotificationHelper.EXTRA_OPEN_TAB)
        val openNotifs = intent.getBooleanExtra(FamsNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)
        if (!tab.isNullOrBlank()) {
            pendingDeepLinkTab = tab
        }
        if (openNotifs) {
            pendingOpenNotifications = true
        }
    }
}
