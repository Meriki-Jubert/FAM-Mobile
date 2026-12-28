package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.AiConversationDTO
import com.example.data.network.AiMessageDTO
import com.example.data.network.AiStatusResponse
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.repository.FamsRepository
import com.example.ui.util.ApiErrorFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ParentAiUiState(
    val isOpen: Boolean = false,
    val isLoadingStatus: Boolean = false,
    val status: AiStatusResponse? = null,
    val isAcknowledgingNotice: Boolean = false,
    val showHistoryList: Boolean = false,
    val conversations: List<AiConversationDTO> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<AiMessageDTO> = emptyList(),
    val isLoadingMessages: Boolean = false,
    val draft: String = "",
    val isSending: Boolean = false,
    val error: String? = null,
)

class ParentAiViewModel(
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ParentAiUiState())
    val uiState: StateFlow<ParentAiUiState> = _uiState.asStateFlow()

    private var loadedOnce = false

    fun toggleOpen() {
        val nextOpen = !_uiState.value.isOpen
        _uiState.update { it.copy(isOpen = nextOpen) }
        if (nextOpen && !loadedOnce) {
            refreshStatusAndConversations()
        } else if (nextOpen) {
            refreshStatusOnly()
        }
    }

    fun close() {
        _uiState.update { it.copy(isOpen = false) }
    }

    fun toggleHistoryList() {
        _uiState.update { it.copy(showHistoryList = !it.showHistoryList) }
    }

    fun onDraftChanged(value: String) {
        _uiState.update { it.copy(draft = value) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun refreshStatusAndConversations() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStatus = true, error = null) }
            when (val statusRes = repository.getAiStatus()) {
                is ApiResult.Success -> {
                    loadedOnce = true
                    _uiState.update { it.copy(isLoadingStatus = false, status = statusRes.data) }
                    loadConversations(autoSelectFirst = _uiState.value.activeConversationId == null)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(statusRes.failure)) return@launch
                    _uiState.update {
                        it.copy(isLoadingStatus = false, error = ApiErrorFormatter.format(statusRes.failure))
                    }
                }
            }
        }
    }

    private fun refreshStatusOnly() {
        viewModelScope.launch {
            when (val statusRes = repository.getAiStatus()) {
                is ApiResult.Success -> _uiState.update { it.copy(status = statusRes.data) }
                is ApiResult.Error -> checkAuthGate(statusRes.failure)
            }
        }
    }

    fun acknowledgeNotice() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAcknowledgingNotice = true, error = null) }
            when (val res = repository.acknowledgeAiNotice()) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isAcknowledgingNotice = false,
                            status = state.status?.copy(noticeAcknowledged = true),
                        )
                    }
                    loadConversations(autoSelectFirst = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isAcknowledgingNotice = false, error = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    private fun loadConversations(autoSelectFirst: Boolean) {
        viewModelScope.launch {
            when (val res = repository.listAiConversations()) {
                is ApiResult.Success -> {
                    val list = res.data.conversations
                    _uiState.update { it.copy(conversations = list) }
                    if (autoSelectFirst && list.isNotEmpty() && _uiState.value.activeConversationId == null) {
                        openConversation(list.first().id)
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun openConversation(conversationId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeConversationId = conversationId,
                    showHistoryList = false,
                    isLoadingMessages = true,
                    error = null,
                )
            }
            when (val res = repository.getAiConversation(conversationId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMessages = false,
                            messages = res.data.messages,
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isLoadingMessages = false, error = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun startNewChat() {
        _uiState.update {
            it.copy(
                activeConversationId = null,
                messages = emptyList(),
                showHistoryList = false,
                error = null,
            )
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            when (val res = repository.deleteAiConversation(conversationId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val remaining = state.conversations.filterNot { it.id == conversationId }
                        val resetActive = state.activeConversationId == conversationId
                        state.copy(
                            conversations = remaining,
                            activeConversationId = if (resetActive) null else state.activeConversationId,
                            messages = if (resetActive) emptyList() else state.messages,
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

    fun sendMessage() {
        val state = _uiState.value
        val text = state.draft.trim()
        if (text.isEmpty() || state.isSending) return
        if (state.status?.noticeAcknowledged != true) {
            _uiState.update { it.copy(error = "Please accept the privacy notice first.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, error = null) }

            val convId = state.activeConversationId ?: run {
                when (val created = repository.createAiConversation()) {
                    is ApiResult.Success -> {
                        val conv = created.data.conversation
                        _uiState.update { s ->
                            s.copy(
                                activeConversationId = conv.id,
                                conversations = listOf(conv) + s.conversations,
                            )
                        }
                        conv.id
                    }
                    is ApiResult.Error -> {
                        if (checkAuthGate(created.failure)) return@launch
                        _uiState.update {
                            it.copy(isSending = false, error = ApiErrorFormatter.format(created.failure))
                        }
                        return@launch
                    }
                }
            }

            when (val res = repository.sendAiMessage(convId, text)) {
                is ApiResult.Success -> {
                    val data = res.data
                    _uiState.update { s ->
                        s.copy(
                            isSending = false,
                            draft = "",
                            messages = s.messages + data.userMessage + data.assistantMessage,
                            status = if (data.usage != null && s.status != null) {
                                s.status.copy(usage = data.usage)
                            } else s.status,
                        )
                    }
                    loadConversations(autoSelectFirst = false)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    val failure = res.failure
                    if (failure is ApiFailure.HttpError && failure.code == "AI_NOTICE_REQUIRED") {
                        _uiState.update { s ->
                            s.copy(
                                isSending = false,
                                status = s.status?.copy(noticeAcknowledged = false),
                                error = ApiErrorFormatter.format(failure),
                            )
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(isSending = false, error = ApiErrorFormatter.format(failure))
                    }
                    refreshStatusOnly()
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
            ParentAiViewModel(repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
