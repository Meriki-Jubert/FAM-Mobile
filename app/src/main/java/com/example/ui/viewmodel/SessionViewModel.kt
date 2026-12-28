package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.User
import com.example.data.preferences.ServerUrlNormalizer
import com.example.data.preferences.ThemeMode
import com.example.data.repository.FamsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class SessionState {
    data object Checking : SessionState()
    data class SignedOut(val notice: ServerNotice? = null) : SessionState()
    data class MustChangePassword(val user: User) : SessionState()
    data class Authenticated(val user: User) : SessionState()
}

enum class ServerNotice {
    UNREACHABLE,
    TLS_FAILED,
}

data class SignInUiState(
    val username: String = "",
    val password: String = "",
    val serverUrl: String = ServerUrlNormalizer.DEFAULT_SERVER_URL,
    val showServerUrlEditor: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val serverNotice: ServerNotice? = null,
    val serverNoticeDetail: String? = null,
    val retryAfterSeconds: Int = 0,
    val showInvalidUrlError: Boolean = false,
)

data class ForcedPasswordUiState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isSubmitting: Boolean = false,
    val isSigningOut: Boolean = false,
    val errorCode: String? = null,
    val errorMessage: String? = null,
)

class SessionViewModel(
    private val repository: FamsRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeMode.AUTO,
    )

    val serverUrl: StateFlow<String> = repository.serverUrlFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ServerUrlNormalizer.DEFAULT_SERVER_URL,
    )

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Checking)
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val _signInState = MutableStateFlow(SignInUiState())
    val signInState: StateFlow<SignInUiState> = _signInState.asStateFlow()

    private val _forcedPasswordState = MutableStateFlow(ForcedPasswordUiState())
    val forcedPasswordState: StateFlow<ForcedPasswordUiState> = _forcedPasswordState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        checkExistingSession()
    }

    fun checkExistingSession() {
        viewModelScope.launch {
            _sessionState.value = SessionState.Checking
            val savedUrl = repository.getServerUrl()
            _signInState.update { it.copy(serverUrl = savedUrl) }

            when (val result = repository.checkSession()) {
                is ApiResult.Success -> {
                    val user = result.data.user
                    _signInState.update {
                        it.copy(
                            password = "",
                            errorMessage = null,
                            serverNotice = null,
                            serverNoticeDetail = null,
                            retryAfterSeconds = 0,
                        )
                    }
                    _sessionState.value = if (user.mustChangePassword) {
                        _forcedPasswordState.value = ForcedPasswordUiState()
                        SessionState.MustChangePassword(user)
                    } else {
                        SessionState.Authenticated(user)
                    }
                }

                is ApiResult.Error -> {
                    when (val failure = result.failure) {
                        is ApiFailure.TlsFailure -> {
                            _signInState.update {
                                it.copy(
                                    serverNotice = ServerNotice.TLS_FAILED,
                                    serverNoticeDetail = failure.message,
                                    showServerUrlEditor = true,
                                    errorMessage = null,
                                )
                            }
                            _sessionState.value = SessionState.SignedOut(ServerNotice.TLS_FAILED)
                        }

                        is ApiFailure.NetworkUnreachable -> {
                            _signInState.update {
                                it.copy(
                                    serverNotice = ServerNotice.UNREACHABLE,
                                    serverNoticeDetail = failure.message,
                                    showServerUrlEditor = true,
                                    errorMessage = null,
                                )
                            }
                            _sessionState.value = SessionState.SignedOut(ServerNotice.UNREACHABLE)
                        }

                        else -> {
                            _signInState.update {
                                it.copy(
                                    serverNotice = null,
                                    serverNoticeDetail = null,
                                    errorMessage = null,
                                )
                            }
                            _sessionState.value = SessionState.SignedOut(null)
                        }
                    }
                }
            }
        }
    }

    fun cycleTheme() {
        viewModelScope.launch {
            repository.setThemeMode(themeMode.value.next())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun onUsernameChanged(value: String) {
        _signInState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _signInState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onSignInServerUrlChanged(value: String) {
        _signInState.update {
            it.copy(
                serverUrl = value,
                showInvalidUrlError = false,
                errorMessage = null,
            )
        }
    }

    fun toggleServerUrlEditor() {
        _signInState.update { it.copy(showServerUrlEditor = !it.showServerUrlEditor) }
    }

    fun submitSignIn() {
        val current = _signInState.value
        if (current.isSubmitting || current.retryAfterSeconds > 0) return

        val normalizedUrl = ServerUrlNormalizer.normalizeAndValidate(current.serverUrl)
        if (normalizedUrl == null) {
            _signInState.update {
                it.copy(showInvalidUrlError = true, showServerUrlEditor = true)
            }
            return
        }

        val trimmedUser = current.username.trim()
        if (trimmedUser.isEmpty() || current.password.isEmpty()) {
            _signInState.update { it.copy(errorMessage = "VALIDATION_EMPTY") }
            return
        }

        viewModelScope.launch {
            repository.saveServerUrl(normalizedUrl)
            _signInState.update {
                it.copy(
                    serverUrl = normalizedUrl,
                    isSubmitting = true,
                    errorMessage = null,
                    serverNotice = null,
                    serverNoticeDetail = null,
                    showInvalidUrlError = false,
                )
            }

            when (val result = repository.login(normalizedUrl, trimmedUser, current.password)) {
                is ApiResult.Success -> {
                    stopCountdown()
                    val user = result.data.user
                    _signInState.update {
                        it.copy(
                            isSubmitting = false,
                            password = "",
                            errorMessage = null,
                            serverNotice = null,
                            serverNoticeDetail = null,
                            retryAfterSeconds = 0,
                        )
                    }
                    _sessionState.value = if (user.mustChangePassword) {
                        _forcedPasswordState.value = ForcedPasswordUiState()
                        SessionState.MustChangePassword(user)
                    } else {
                        SessionState.Authenticated(user)
                    }
                }

                is ApiResult.Error -> {
                    when (val failure = result.failure) {
                        is ApiFailure.RateLimited -> {
                            _signInState.update {
                                it.copy(
                                    isSubmitting = false,
                                    password = "",
                                    errorMessage = "RATE_LIMITED",
                                )
                            }
                            startCountdown(failure.retryAfterSeconds)
                        }

                        is ApiFailure.TlsFailure -> {
                            _signInState.update {
                                it.copy(
                                    isSubmitting = false,
                                    serverNotice = ServerNotice.TLS_FAILED,
                                    serverNoticeDetail = failure.message,
                                    showServerUrlEditor = true,
                                    errorMessage = null,
                                )
                            }
                        }

                        is ApiFailure.NetworkUnreachable -> {
                            _signInState.update {
                                it.copy(
                                    isSubmitting = false,
                                    serverNotice = ServerNotice.UNREACHABLE,
                                    serverNoticeDetail = failure.message,
                                    showServerUrlEditor = true,
                                    errorMessage = null,
                                )
                            }
                        }

                        is ApiFailure.HttpError -> {
                            val code = when {
                                failure.statusCode == 401 || failure.code == "INVALID_CREDENTIALS" -> "INVALID_CREDENTIALS"
                                failure.code == "ACCOUNT_DISABLED" -> "ACCOUNT_DISABLED"
                                else -> failure.code ?: "HTTP_${failure.statusCode}"
                            }
                            _signInState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorMessage = code,
                                )
                            }
                        }

                        is ApiFailure.InvalidServerUrl -> {
                            _signInState.update {
                                it.copy(
                                    isSubmitting = false,
                                    showInvalidUrlError = true,
                                    showServerUrlEditor = true,
                                )
                            }
                        }

                        else -> {
                            _signInState.update {
                                it.copy(isSubmitting = false, errorMessage = "NETWORK_GENERIC")
                            }
                        }
                    }
                }
            }
        }
    }

    fun onForcedCurrentPasswordChanged(value: String) {
        _forcedPasswordState.update { it.copy(currentPassword = value, errorCode = null, errorMessage = null) }
    }

    fun onForcedNewPasswordChanged(value: String) {
        _forcedPasswordState.update { it.copy(newPassword = value, errorCode = null, errorMessage = null) }
    }

    fun onForcedConfirmPasswordChanged(value: String) {
        _forcedPasswordState.update { it.copy(confirmPassword = value, errorCode = null, errorMessage = null) }
    }

    fun submitForcedPasswordChange() {
        val state = _forcedPasswordState.value
        if (state.isSubmitting || state.isSigningOut) return

        val validationError = when {
            state.currentPassword.isEmpty() -> "CURRENT_REQUIRED"
            state.newPassword.length !in 8..200 -> "NEW_LENGTH"
            state.newPassword != state.confirmPassword -> "MISMATCH"
            state.newPassword == state.currentPassword -> "PASSWORD_UNCHANGED"
            else -> null
        }
        if (validationError != null) {
            _forcedPasswordState.update { it.copy(errorCode = validationError, errorMessage = null) }
            return
        }

        viewModelScope.launch {
            _forcedPasswordState.update { it.copy(isSubmitting = true, errorCode = null, errorMessage = null) }
            when (val result = repository.changePassword(state.currentPassword, state.newPassword)) {
                is ApiResult.Success -> {
                    _forcedPasswordState.value = ForcedPasswordUiState()
                    _sessionState.value = SessionState.Authenticated(result.data.user)
                }

                is ApiResult.Error -> {
                    when (val failure = result.failure) {
                        is ApiFailure.Unauthorized -> {
                            onSessionExpired()
                        }

                        is ApiFailure.HttpError -> {
                            _forcedPasswordState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorCode = failure.code ?: "HTTP_${failure.statusCode}",
                                    errorMessage = failure.message,
                                )
                            }
                        }

                        is ApiFailure.TlsFailure -> {
                            _forcedPasswordState.update {
                                it.copy(isSubmitting = false, errorCode = "TLS_FAILED")
                            }
                        }

                        is ApiFailure.NetworkUnreachable -> {
                            _forcedPasswordState.update {
                                it.copy(isSubmitting = false, errorCode = "NETWORK_UNREACHABLE")
                            }
                        }

                        else -> {
                            _forcedPasswordState.update {
                                it.copy(isSubmitting = false, errorCode = "NETWORK_GENERIC")
                            }
                        }
                    }
                }
            }
        }
    }

    fun onUserUpdated(user: User) {
        _sessionState.value = if (user.mustChangePassword) {
            _forcedPasswordState.value = ForcedPasswordUiState()
            SessionState.MustChangePassword(user)
        } else {
            SessionState.Authenticated(user)
        }
    }

    fun onPasswordChangeRequired() {
        val currentUser = when (val s = _sessionState.value) {
            is SessionState.Authenticated -> s.user
            is SessionState.MustChangePassword -> s.user
            else -> null
        }
        if (currentUser != null) {
            _forcedPasswordState.value = ForcedPasswordUiState()
            _sessionState.value = SessionState.MustChangePassword(
                currentUser.copy(mustChangePassword = true),
            )
        }
    }

    fun onSessionExpired() {
        viewModelScope.launch {
            repository.clearSessionCookies()
            val savedUrl = repository.getServerUrl()
            _forcedPasswordState.value = ForcedPasswordUiState()
            _signInState.update {
                it.copy(
                    password = "",
                    serverUrl = savedUrl,
                    isSubmitting = false,
                    errorMessage = null,
                    serverNotice = null,
                    serverNoticeDetail = null,
                )
            }
            _sessionState.value = SessionState.SignedOut(null)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _forcedPasswordState.update { it.copy(isSigningOut = true) }
            repository.logout()
            val savedUrl = repository.getServerUrl()
            _forcedPasswordState.value = ForcedPasswordUiState()
            _signInState.update {
                it.copy(
                    password = "",
                    serverUrl = savedUrl,
                    isSubmitting = false,
                    errorMessage = null,
                    serverNotice = null,
                    serverNoticeDetail = null,
                )
            }
            _sessionState.value = SessionState.SignedOut(null)
        }
    }

    private fun startCountdown(seconds: Int) {
        stopCountdown()
        _signInState.update { it.copy(retryAfterSeconds = seconds.coerceAtLeast(1)) }
        countdownJob = viewModelScope.launch {
            var remaining = seconds.coerceAtLeast(1)
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _signInState.update { state ->
                    state.copy(
                        retryAfterSeconds = remaining,
                        errorMessage = if (remaining == 0 && state.errorMessage == "RATE_LIMITED") null else state.errorMessage,
                    )
                }
            }
        }
    }

    private fun stopCountdown() {
        countdownJob?.cancel()
        countdownJob = null
    }

    class Factory(private val repository: FamsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SessionViewModel(repository) as T
    }
}
