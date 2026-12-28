package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.NotificationDTO
import com.example.data.repository.FamsRepository
import com.example.ui.util.ApiErrorFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val unreadOnly: Boolean = false,
    val notifications: List<NotificationDTO> = emptyList(),
    val unreadCount: Int = 0,
    val error: String? = null,
    val isMarking: Boolean = false,
)

class NotificationsViewModel(
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        refresh(quiet = true)
    }

    fun openInbox() {
        _uiState.update { it.copy(isOpen = true) }
        refresh(quiet = false)
    }

    fun closeInbox() {
        _uiState.update { it.copy(isOpen = false) }
    }

    fun setUnreadOnly(unreadOnly: Boolean) {
        _uiState.update { it.copy(unreadOnly = unreadOnly) }
        refresh(quiet = false)
    }

    fun refresh(quiet: Boolean = false) {
        viewModelScope.launch {
            if (!quiet) {
                _uiState.update { it.copy(isLoading = true, error = null) }
            }
            val unreadOnly = _uiState.value.unreadOnly
            when (val res = repository.listNotifications(limit = 50, unreadOnly = unreadOnly)) {
                is ApiResult.Success -> {
                    val items = res.data.notifications
                    val unread = res.data.unreadCount.coerceAtLeast(items.count { !it.isRead })
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            notifications = items,
                            unreadCount = unread,
                            error = null,
                        )
                    }
                    // Seed/mark fetched notification IDs so WorkManager never double-notifies.
                    repository.markNotificationsSeen(items.map { it.id }, markBaselineSeeded = true)
                }

                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            error = if (quiet) state.error else ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            when (val res = repository.markNotificationRead(notificationId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val updatedList = state.notifications.map { item ->
                            if (item.id == notificationId) item.copy(isRead = true) else item
                        }
                        val nextUnread = (state.unreadCount - if (state.notifications.any { it.id == notificationId && !it.isRead }) 1 else 0)
                            .coerceAtLeast(0)
                        state.copy(
                            notifications = if (state.unreadOnly) updatedList.filterNot { it.isRead } else updatedList,
                            unreadCount = nextUnread,
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun markAllRead() {
        if (_uiState.value.isMarking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMarking = true, error = null) }
            when (val res = repository.markAllNotificationsRead()) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val updatedList = state.notifications.map { it.copy(isRead = true) }
                        state.copy(
                            isMarking = false,
                            notifications = if (state.unreadOnly) emptyList() else updatedList,
                            unreadCount = 0,
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isMarking = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    private fun checkAuthGate(failure: ApiFailure): Boolean = when (failure) {
        is ApiFailure.Unauthorized -> {
            onSessionExpired()
            true
        }
        is ApiFailure.PasswordChangeRequired -> {
            onPasswordChangeRequired()
            true
        }
        else -> false
    }

    class Factory(
        private val repository: FamsRepository,
        private val onSessionExpired: () -> Unit,
        private val onPasswordChangeRequired: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NotificationsViewModel(repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
