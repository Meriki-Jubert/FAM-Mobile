package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.HealthResponse
import com.example.data.network.User
import com.example.data.preferences.ServerUrlNormalizer
import com.example.data.repository.FamsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class HealthTestState {
    data object Idle : HealthTestState()
    data object Testing : HealthTestState()
    data class Result(val health: HealthResponse) : HealthTestState()
    data class Failed(val failure: ApiFailure) : HealthTestState()
}

data class AccountUiState(
    val serverUrlInput: String = ServerUrlNormalizer.DEFAULT_SERVER_URL,
    val serverUrlError: Boolean = false,
    val serverSavedNotice: Boolean = false,
    val healthTestState: HealthTestState = HealthTestState.Idle,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isChangingPassword: Boolean = false,
    val passwordErrorCode: String? = null,
    val passwordSuccess: Boolean = false,
    val isSigningOut: Boolean = false,
    val showSignOutDialog: Boolean = false,
)

class AccountViewModel(
    private val repository: FamsRepository,
    private val onUserUpdated: (User) -> Unit,
    private val onSessionExpired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.getServerUrl()
            _uiState.update { it.copy(serverUrlInput = saved) }
        }
    }

    fun onServerUrlChanged(value: String) {
        _uiState.update {
            it.copy(
                serverUrlInput = value,
                serverUrlError = false,
                serverSavedNotice = false,
                healthTestState = HealthTestState.Idle,
            )
        }
    }

    fun saveServerUrl() {
        val normalized = ServerUrlNormalizer.normalizeAndValidate(_uiState.value.serverUrlInput)
        if (normalized == null) {
            _uiState.update { it.copy(serverUrlError = true, serverSavedNotice = false) }
            return
        }
        viewModelScope.launch {
            repository.saveServerUrl(normalized)
            _uiState.update {
                it.copy(
                    serverUrlInput = normalized,
                    serverUrlError = false,
                    serverSavedNotice = true,
                )
            }
        }
    }

    fun testConnection() {
        val normalized = ServerUrlNormalizer.normalizeAndValidate(_uiState.value.serverUrlInput)
        if (normalized == null) {
            _uiState.update {
                it.copy(serverUrlError = true, healthTestState = HealthTestState.Idle)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    serverUrlInput = normalized,
                    serverUrlError = false,
                    serverSavedNotice = false,
                    healthTestState = HealthTestState.Testing,
                )
            }
            when (val result = repository.checkHealth(normalized)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(healthTestState = HealthTestState.Result(result.data)) }
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(healthTestState = HealthTestState.Failed(result.failure)) }
                }
            }
        }
    }

    fun onCurrentPasswordChanged(value: String) {
        _uiState.update { it.copy(currentPassword = value, passwordErrorCode = null, passwordSuccess = false) }
    }

    fun onNewPasswordChanged(value: String) {
        _uiState.update { it.copy(newPassword = value, passwordErrorCode = null, passwordSuccess = false) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(confirmPassword = value, passwordErrorCode = null, passwordSuccess = false) }
    }

    fun submitChangePassword() {
        val state = _uiState.value
        if (state.isChangingPassword) return

        val validationError = when {
            state.currentPassword.isEmpty() -> "CURRENT_REQUIRED"
            state.newPassword.length !in 8..200 -> "NEW_LENGTH"
            state.newPassword != state.confirmPassword -> "MISMATCH"
            state.newPassword == state.currentPassword -> "PASSWORD_UNCHANGED"
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(passwordErrorCode = validationError, passwordSuccess = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isChangingPassword = true, passwordErrorCode = null, passwordSuccess = false)
            }
            when (val result = repository.changePassword(state.currentPassword, state.newPassword)) {
                is ApiResult.Success -> {
                    onUserUpdated(result.data.user)
                    _uiState.update {
                        it.copy(
                            isChangingPassword = false,
                            currentPassword = "",
                            newPassword = "",
                            confirmPassword = "",
                            passwordErrorCode = null,
                            passwordSuccess = true,
                        )
                    }
                }

                is ApiResult.Error -> {
                    when (val failure = result.failure) {
                        is ApiFailure.Unauthorized -> onSessionExpired()
                        is ApiFailure.HttpError -> {
                            _uiState.update {
                                it.copy(
                                    isChangingPassword = false,
                                    passwordErrorCode = failure.code ?: "HTTP_${failure.statusCode}",
                                )
                            }
                        }

                        is ApiFailure.TlsFailure -> {
                            _uiState.update {
                                it.copy(isChangingPassword = false, passwordErrorCode = "TLS_FAILED")
                            }
                        }

                        is ApiFailure.NetworkUnreachable -> {
                            _uiState.update {
                                it.copy(isChangingPassword = false, passwordErrorCode = "NETWORK_UNREACHABLE")
                            }
                        }

                        else -> {
                            _uiState.update {
                                it.copy(isChangingPassword = false, passwordErrorCode = "NETWORK_GENERIC")
                            }
                        }
                    }
                }
            }
        }
    }

    fun requestSignOutDialog() {
        _uiState.update { it.copy(showSignOutDialog = true) }
    }

    fun dismissSignOutDialog() {
        _uiState.update { it.copy(showSignOutDialog = false) }
    }

    class Factory(
        private val repository: FamsRepository,
        private val onUserUpdated: (User) -> Unit,
        private val onSessionExpired: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AccountViewModel(repository, onUserUpdated, onSessionExpired) as T
    }
}
