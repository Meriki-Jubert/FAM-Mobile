package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.ThemeMode
import com.example.ui.screens.FamsShell
import com.example.ui.screens.ForcedPasswordChangeScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.FamsTheme
import com.example.ui.viewmodel.SessionState
import com.example.ui.viewmodel.SessionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
                        onSignOut = sessionViewModel::signOut,
                    )

                    is SessionState.Authenticated -> FamsShell(
                        user = state.user,
                        repository = repository,
                        themeMode = themeMode,
                        onCycleTheme = sessionViewModel::cycleTheme,
                        onSelectTheme = sessionViewModel::setThemeMode,
                        onUserUpdated = sessionViewModel::onUserUpdated,
                        onSessionExpired = sessionViewModel::onSessionExpired,
                        onPasswordChangeRequired = sessionViewModel::onPasswordChangeRequired,
                        onSignOut = sessionViewModel::signOut,
                    )
                }
            }
        }
    }
}
