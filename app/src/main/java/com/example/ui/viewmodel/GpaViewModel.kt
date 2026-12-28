package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.LinkedStudent
import com.example.data.network.StudentGpaReport
import com.example.data.network.TargetGpaRequest
import com.example.data.network.TargetGpaResult
import com.example.data.repository.FamsRepository
import com.example.ui.util.ApiErrorFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GpaUiState(
    val isLoading: Boolean = true,
    val students: List<LinkedStudent> = emptyList(),
    val selectedStudentId: String? = null,
    val report: StudentGpaReport? = null,
    val selectedScaleIndex: Int = 0,
    val error: String? = null,

    val targetGpaInput: String = "",
    val nextCreditsInput: String = "",
    val isCalculatingTarget: Boolean = false,
    val targetResult: TargetGpaResult? = null,
    val targetError: String? = null,

    val isSavingResit: Boolean = false,
    val resitMessage: String? = null,
    val resitError: String? = null,
)

class GpaViewModel(
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GpaUiState())
    val uiState: StateFlow<GpaUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load(studentId: String? = _uiState.value.selectedStudentId) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, resitMessage = null, resitError = null) }
            when (val res = repository.getGpaReport(studentId = studentId)) {
                is ApiResult.Success -> {
                    val fetchedReport = res.data.report
                    val reportCount = fetchedReport?.reports?.size ?: 0
                    val safeIndex = if (reportCount > 0) {
                        _uiState.value.selectedScaleIndex.coerceIn(0, reportCount - 1)
                    } else {
                        0
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            students = res.data.students,
                            selectedStudentId = studentId ?: res.data.students.firstOrNull()?.id,
                            report = fetchedReport,
                            selectedScaleIndex = safeIndex,
                            targetResult = null,
                            targetError = null,
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun selectStudent(studentId: String) {
        _uiState.update { it.copy(selectedStudentId = studentId, selectedScaleIndex = 0) }
        load(studentId = studentId)
    }

    fun selectScale(index: Int) {
        _uiState.update { it.copy(selectedScaleIndex = index, targetResult = null, targetError = null) }
    }

    fun onTargetGpaChanged(value: String) {
        _uiState.update { it.copy(targetGpaInput = value, targetError = null) }
    }

    fun onNextCreditsChanged(value: String) {
        _uiState.update { it.copy(nextCreditsInput = value, targetError = null) }
    }

    fun calculateTarget() {
        val state = _uiState.value
        val activeScale = state.report?.reports?.getOrNull(state.selectedScaleIndex) ?: return
        val maxGpa = activeScale.maxGpa ?: 4.0

        val targetGpa = state.targetGpaInput.trim().toDoubleOrNull()
        val nextCredits = state.nextCreditsInput.trim().toDoubleOrNull()
        if (targetGpa == null || targetGpa < 0.0 || nextCredits == null || nextCredits <= 0.0) {
            _uiState.update { it.copy(targetError = "Enter a valid target GPA and positive next-semester credits.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isCalculatingTarget = true, targetError = null, targetResult = null) }
            val request = TargetGpaRequest(
                currentCredits = activeScale.cumulativeCreditsForGpa,
                currentGradePoints = activeScale.totalGradePoints,
                targetGpa = targetGpa,
                nextSemesterCredits = nextCredits,
                maxGpa = maxGpa,
            )
            when (val res = repository.calculateTargetGpa(request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isCalculatingTarget = false, targetResult = res.data.target)
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(
                            isCalculatingTarget = false,
                            targetError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun updateResitStatus(courseCode: String, status: String, note: String?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingResit = true, resitError = null, resitMessage = null) }
            when (val res = repository.updateResitStatus(courseCode, status, note)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingResit = false,
                            resitMessage = "Updated resit status for ${res.data.resit.courseCode}.",
                        )
                    }
                    load()
                    onDone(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onDone(false)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(isSavingResit = false, resitError = ApiErrorFormatter.format(res.failure))
                    }
                    onDone(false)
                }
            }
        }
    }

    fun clearResitMessages() {
        _uiState.update { it.copy(resitMessage = null, resitError = null) }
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
            GpaViewModel(repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
