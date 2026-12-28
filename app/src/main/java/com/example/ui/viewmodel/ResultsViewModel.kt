package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.AcademicResultDetail
import com.example.data.network.AcademicResultSummary
import com.example.data.network.AiFirstExtractionMetadata
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.GradeInputRequest
import com.example.data.network.LinkedStudent
import com.example.data.network.ResultCommentDTO
import com.example.data.network.StudentScaleAssignment
import com.example.data.network.SummaryUpdateRequest
import com.example.data.network.UserRole
import com.example.data.repository.FamsRepository
import com.example.ui.util.ApiErrorFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PdfViewerState(
    val file: File,
    val title: String,
    val resultId: String,
    val documentId: String? = null,
)

data class ResultsUiState(
    val isLoadingList: Boolean = true,
    val results: List<AcademicResultSummary> = emptyList(),
    val students: List<LinkedStudent> = emptyList(),
    val selectedStudentId: String? = null,
    val statusFilter: String? = null,
    val listError: String? = null,
    val myScale: StudentScaleAssignment? = null,

    val isLoadingDetail: Boolean = false,
    val selectedResult: AcademicResultDetail? = null,
    val detailError: String? = null,
    val actionSuccess: String? = null,
    val actionError: String? = null,
    val aiFallbackEnabled: Boolean = false,
    val aiHasPdfCapable: Boolean = false,
    val lastAiExtractionMeta: AiFirstExtractionMetadata? = null,

    val comments: List<ResultCommentDTO> = emptyList(),
    val isLoadingComments: Boolean = false,
    val isPostingComment: Boolean = false,
    val commentError: String? = null,

    val isUploading: Boolean = false,
    val isReplacingPdf: Boolean = false,
    val isExtractingLocal: Boolean = false,
    val isExtractingAi: Boolean = false,
    val isSavingSummary: Boolean = false,
    val isSavingGrade: Boolean = false,
    val gradeModalError: String? = null,
    val isVerifying: Boolean = false,
    val isDeleting: Boolean = false,

    val isLoadingPdf: Boolean = false,
    val pdfViewerState: PdfViewerState? = null,
    val pdfError: String? = null,
)

class ResultsViewModel(
    private val role: UserRole?,
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResultsUiState())
    val uiState: StateFlow<ResultsUiState> = _uiState.asStateFlow()

    init {
        loadInitial()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            if (role == UserRole.STUDENT) {
                when (val scaleRes = repository.getMyScale()) {
                    is ApiResult.Success -> _uiState.update { it.copy(myScale = scaleRes.data.scale) }
                    is ApiResult.Error -> checkAuthGate(scaleRes.failure)
                }
            } else {
                when (val gpaRes = repository.getGpaReport()) {
                    is ApiResult.Success -> _uiState.update { it.copy(students = gpaRes.data.students) }
                    is ApiResult.Error -> checkAuthGate(gpaRes.failure)
                }
            }
            refreshList()
        }
    }

    fun refreshList() {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update { it.copy(isLoadingList = true, listError = null) }
            when (
                val res = repository.listResults(
                    studentId = state.selectedStudentId,
                    status = state.statusFilter,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            results = res.data.results,
                            listError = null,
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            listError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun selectStudentFilter(studentId: String?) {
        _uiState.update { it.copy(selectedStudentId = studentId) }
        refreshList()
    }

    fun selectStatusFilter(status: String?) {
        _uiState.update { it.copy(statusFilter = status) }
        refreshList()
    }

    fun openResult(resultId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    detailError = null,
                    actionError = null,
                    actionSuccess = null,
                    commentError = null,
                    lastAiExtractionMeta = null,
                )
            }
            when (val res = repository.getResultDetail(resultId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            selectedResult = res.data.result,
                            aiFallbackEnabled = res.data.aiFallbackEnabled,
                            aiHasPdfCapable = res.data.aiHasPdfCapable,
                        )
                    }
                    loadComments(resultId)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            detailError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun closeDetail() {
        _uiState.update {
            it.copy(
                selectedResult = null,
                detailError = null,
                actionError = null,
                actionSuccess = null,
                commentError = null,
                comments = emptyList(),
                gradeModalError = null,
                lastAiExtractionMeta = null,
            )
        }
    }

    fun clearBanners() {
        _uiState.update { it.copy(actionError = null, actionSuccess = null, commentError = null, pdfError = null) }
    }

    fun clearGradeModalError() {
        _uiState.update { it.copy(gradeModalError = null) }
    }

    fun uploadNewResult(
        institution: String,
        academicYear: String,
        semester: String,
        filename: String,
        pdfBytes: ByteArray,
        onComplete: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, listError = null, actionError = null, actionSuccess = null) }
            when (val res = repository.uploadResult(institution, academicYear, semester, filename, pdfBytes)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            selectedResult = res.data.result,
                            aiFallbackEnabled = res.data.aiFallbackEnabled,
                            lastAiExtractionMeta = res.data.aiExtraction,
                            actionSuccess = "Result uploaded.",
                        )
                    }
                    refreshList()
                    loadComments(res.data.result.id)
                    onComplete(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onComplete(false)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            actionError = ApiErrorFormatter.format(res.failure),
                            listError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                    onComplete(false)
                }
            }
        }
    }

    fun replacePdf(filename: String, pdfBytes: ByteArray) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isReplacingPdf = true, actionError = null, actionSuccess = null) }
            when (val res = repository.replaceResultPdf(current.id, filename, pdfBytes)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isReplacingPdf = false,
                            selectedResult = res.data.result,
                            actionSuccess = "PDF replaced. Review grades and verify again if needed.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isReplacingPdf = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun runLocalExtraction() {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingLocal = true, actionError = null, actionSuccess = null) }
            when (val res = repository.reExtractLocal(current.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isExtractingLocal = false,
                            selectedResult = res.data.result,
                            actionSuccess = "Local PDF extraction finished.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isExtractingLocal = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun runAiExtraction() {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingAi = true, actionError = null, actionSuccess = null) }
            when (val res = repository.aiExtract(current.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isExtractingAi = false,
                            selectedResult = res.data.result,
                            lastAiExtractionMeta = res.data.aiExtraction,
                            actionSuccess = res.data.aiExtraction?.note ?: "AI reading finished.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isExtractingAi = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun updateSummary(request: SummaryUpdateRequest, onDone: (Boolean) -> Unit) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingSummary = true, actionError = null, actionSuccess = null) }
            when (val res = repository.updateResultSummary(current.id, request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingSummary = false,
                            selectedResult = res.data.result,
                            actionSuccess = "Summary updated.",
                        )
                    }
                    refreshList()
                    onDone(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onDone(false)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(isSavingSummary = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                    onDone(false)
                }
            }
        }
    }

    fun addGrade(request: GradeInputRequest, onDone: (Boolean) -> Unit) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingGrade = true, gradeModalError = null, actionError = null, actionSuccess = null) }
            when (val res = repository.addGrade(current.id, request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingGrade = false,
                            selectedResult = res.data.result,
                            gradeModalError = null,
                            actionSuccess = "Course grade added.",
                        )
                    }
                    refreshList()
                    onDone(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onDone(false)
                        return@launch
                    }
                    // Surface the server's exact error (e.g., 409 DUPLICATE_COURSE or scale validation)
                    _uiState.update {
                        it.copy(
                            isSavingGrade = false,
                            gradeModalError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                    onDone(false)
                }
            }
        }
    }

    fun updateGrade(gradeId: String, request: GradeInputRequest, onDone: (Boolean) -> Unit) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingGrade = true, gradeModalError = null, actionError = null, actionSuccess = null) }
            when (val res = repository.updateGrade(current.id, gradeId, request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingGrade = false,
                            selectedResult = res.data.result,
                            gradeModalError = null,
                            actionSuccess = "Course grade updated.",
                        )
                    }
                    refreshList()
                    onDone(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onDone(false)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            isSavingGrade = false,
                            gradeModalError = ApiErrorFormatter.format(res.failure),
                        )
                    }
                    onDone(false)
                }
            }
        }
    }

    fun deleteGrade(gradeId: String) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingGrade = true, actionError = null, actionSuccess = null) }
            when (val res = repository.deleteGrade(current.id, gradeId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingGrade = false,
                            selectedResult = res.data.result,
                            actionSuccess = "Course grade removed.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isSavingGrade = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun verifySelectedResult() {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true, actionError = null, actionSuccess = null) }
            when (val res = repository.verifyResult(current.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            selectedResult = res.data.result,
                            actionSuccess = "Result verified as official.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isVerifying = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun deleteSelectedResult() {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, actionError = null, actionSuccess = null) }
            when (val res = repository.deleteResult(current.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            selectedResult = null,
                            comments = emptyList(),
                            actionSuccess = "Result deleted.",
                        )
                    }
                    refreshList()
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isDeleting = false, actionError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun loadComments(resultId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingComments = true, commentError = null) }
            when (val res = repository.listComments(resultId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isLoadingComments = false, comments = res.data.comments) }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isLoadingComments = false, commentError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun postComment(body: String, parentCommentId: String? = null, onDone: (Boolean) -> Unit) {
        val current = _uiState.value.selectedResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isPostingComment = true, commentError = null) }
            when (val res = repository.postComment(current.id, body, parentCommentId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isPostingComment = false,
                            comments = it.comments + res.data.comment,
                        )
                    }
                    onDone(true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onDone(false)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(isPostingComment = false, commentError = ApiErrorFormatter.format(res.failure))
                    }
                    onDone(false)
                }
            }
        }
    }

    fun openPdfViewer(resultId: String, documentId: String?, sha256: String?, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPdf = true, pdfError = null) }
            when (val res = repository.fetchAndCachePdf(resultId, documentId, sha256)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingPdf = false,
                            pdfViewerState = PdfViewerState(
                                file = res.data,
                                title = title,
                                resultId = resultId,
                                documentId = documentId,
                            ),
                        )
                    }
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update {
                        it.copy(isLoadingPdf = false, pdfError = ApiErrorFormatter.format(res.failure))
                    }
                }
            }
        }
    }

    fun closePdfViewer() {
        _uiState.update { it.copy(pdfViewerState = null) }
    }

    fun fetchPdfForExport(resultId: String, documentId: String?, onBytesReady: (ByteArray?) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPdf = true, pdfError = null) }
            when (val res = repository.downloadPdfBytes(resultId, documentId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isLoadingPdf = false) }
                    onBytesReady(res.data)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) {
                        onBytesReady(null)
                        return@launch
                    }
                    _uiState.update {
                        it.copy(isLoadingPdf = false, pdfError = ApiErrorFormatter.format(res.failure))
                    }
                    onBytesReady(null)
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
        private val role: UserRole?,
        private val repository: FamsRepository,
        private val onSessionExpired: () -> Unit,
        private val onPasswordChangeRequired: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ResultsViewModel(role, repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
