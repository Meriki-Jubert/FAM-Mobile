package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.DashboardPayload
import com.example.data.repository.FamsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class DashboardUiState {
    data object Loading : DashboardUiState()
    data class Success(val payload: DashboardPayload, val isRefreshing: Boolean = false) : DashboardUiState()
    data class Error(val failure: ApiFailure) : DashboardUiState()
}

class DashboardViewModel(
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        load(isRefresh = false)
    }

    fun load(isRefresh: Boolean = true) {
        viewModelScope.launch {
            val current = _uiState.value
            if (isRefresh && current is DashboardUiState.Success) {
                _uiState.value = current.copy(isRefreshing = true)
            } else {
                _uiState.value = DashboardUiState.Loading
            }

            when (val result = repository.loadDashboard()) {
                is ApiResult.Success -> {
                    _uiState.value = DashboardUiState.Success(
                        payload = result.data,
                        isRefreshing = false,
                    )
                }

                is ApiResult.Error -> {
                    when (result.failure) {
                        is ApiFailure.Unauthorized -> onSessionExpired()
                        is ApiFailure.PasswordChangeRequired -> onPasswordChangeRequired()
                        else -> _uiState.value = DashboardUiState.Error(result.failure)
                    }
                }
            }
        }
    }

    class Factory(
        private val repository: FamsRepository,
        private val onSessionExpired: () -> Unit,
        private val onPasswordChangeRequired: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DashboardViewModel(repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
