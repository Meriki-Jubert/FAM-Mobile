package com.example.data.repository

import com.example.data.network.AddFocusCourseRequest
import com.example.data.network.AddFocusCourseResponse
import com.example.data.network.AiAcknowledgeNoticeResponse
import com.example.data.network.AiApi
import com.example.data.network.AiConversationDetailResponse
import com.example.data.network.AiConversationResponse
import com.example.data.network.AiConversationsListResponse
import com.example.data.network.AiSendMessageResponse
import com.example.data.network.AiStatusResponse
import com.example.data.network.ApiResult
import com.example.data.network.AuthSessionResponse
import com.example.data.network.ChangePasswordResponse
import com.example.data.network.CommentMutationResponse
import com.example.data.network.CommentsListResponse
import com.example.data.network.DashboardPayload
import com.example.data.network.DeleteFocusSessionResponse
import com.example.data.network.ExcludeFocusCourseResponse
import com.example.data.network.FamsApiClient
import com.example.data.network.FocusApi
import com.example.data.network.FocusEndpointResponse
import com.example.data.network.FocusSessionResponse
import com.example.data.network.GpaApi
import com.example.data.network.GpaEndpointResponse
import com.example.data.network.GradeInputRequest
import com.example.data.network.GradeMutationResponse
import com.example.data.network.HealthResponse
import com.example.data.network.LogoutResponse
import com.example.data.network.MarkAllReadResponse
import com.example.data.network.MyScaleResponse
import com.example.data.network.NotificationsApi
import com.example.data.network.NotificationsListResponse
import com.example.data.network.ResitUpdateResponse
import com.example.data.network.ResultDetailResponse
import com.example.data.network.ResultsApi
import com.example.data.network.ResultsListResponse
import com.example.data.network.SimpleOkResponse
import com.example.data.network.StartFocusSessionRequest
import com.example.data.network.SummaryUpdateRequest
import com.example.data.network.TargetGpaRequest
import com.example.data.network.TargetGpaResponse
import com.example.data.network.UpdateFocusGoalsResponse
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import com.example.data.storage.PdfCacheManager
import kotlinx.coroutines.flow.Flow
import java.io.File

class FamsRepository(
    private val preferences: AppPreferences,
    private val apiClient: FamsApiClient,
    private val resultsApi: ResultsApi,
    private val gpaApi: GpaApi,
    private val aiApi: AiApi,
    private val focusApi: FocusApi,
    private val notificationsApi: NotificationsApi,
    private val pdfCacheManager: PdfCacheManager,
) {
    val serverUrlFlow: Flow<String> = preferences.serverUrlFlow
    val themeModeFlow: Flow<ThemeMode> = preferences.themeModeFlow

    suspend fun getServerUrl(): String = preferences.getServerUrl()

    suspend fun saveServerUrl(rawUrl: String): String? = preferences.setServerUrl(rawUrl)

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    suspend fun checkHealth(serverUrl: String): ApiResult<HealthResponse> =
        apiClient.checkHealth(serverUrl)

    suspend fun checkSession(): ApiResult<AuthSessionResponse> =
        apiClient.me(preferences.getServerUrl())

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
    ): ApiResult<AuthSessionResponse> =
        apiClient.login(baseUrl = serverUrl, username = username, password = password)

    suspend fun logout(): ApiResult<LogoutResponse> {
        val result = apiClient.logout(preferences.getServerUrl())
        // Always wipe cached PDFs and notification dedup state on sign out.
        pdfCacheManager.clearAll()
        preferences.clearNotificationTracking()
        return result
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): ApiResult<ChangePasswordResponse> =
        apiClient.changePassword(
            baseUrl = preferences.getServerUrl(),
            currentPassword = currentPassword,
            newPassword = newPassword,
        )

    suspend fun loadDashboard(): ApiResult<DashboardPayload> =
        apiClient.dashboard(preferences.getServerUrl())

    suspend fun clearSessionCookies() {
        apiClient.clearCookiesForUrl(preferences.getServerUrl())
        pdfCacheManager.clearAll()
        preferences.clearNotificationTracking()
    }

    // ===== Results =====
    suspend fun listResults(
        studentId: String? = null,
        academicYear: String? = null,
        semester: String? = null,
        status: String? = null,
    ): ApiResult<ResultsListResponse> =
        resultsApi.listResults(preferences.getServerUrl(), studentId, academicYear, semester, status)

    suspend fun getMyScale(): ApiResult<MyScaleResponse> =
        resultsApi.getMyScale(preferences.getServerUrl())

    suspend fun getResultDetail(resultId: String): ApiResult<ResultDetailResponse> =
        resultsApi.getResultDetail(preferences.getServerUrl(), resultId)

    suspend fun uploadResult(
        institution: String,
        academicYear: String,
        semester: String,
        filename: String,
        pdfBytes: ByteArray,
    ): ApiResult<ResultDetailResponse> =
        resultsApi.uploadResult(preferences.getServerUrl(), institution, academicYear, semester, filename, pdfBytes)

    suspend fun replaceResultPdf(
        resultId: String,
        filename: String,
        pdfBytes: ByteArray,
    ): ApiResult<ResultDetailResponse> =
        resultsApi.replacePdf(preferences.getServerUrl(), resultId, filename, pdfBytes)

    suspend fun fetchAndCachePdf(
        resultId: String,
        documentId: String? = null,
        sha256: String? = null,
    ): ApiResult<File> {
        val cacheKey = listOfNotNull(resultId, documentId ?: "current", sha256?.take(12)).joinToString("_")
        val cached = pdfCacheManager.getExistingPdf(cacheKey)
        if (cached != null) return ApiResult.Success(cached)

        return when (val bytesResult = resultsApi.downloadPdfBytes(preferences.getServerUrl(), resultId, documentId, download = false)) {
            is ApiResult.Success -> {
                val saved = pdfCacheManager.savePdf(cacheKey, bytesResult.data)
                ApiResult.Success(saved)
            }
            is ApiResult.Error -> bytesResult
        }
    }

    suspend fun downloadPdfBytes(
        resultId: String,
        documentId: String? = null,
    ): ApiResult<ByteArray> =
        resultsApi.downloadPdfBytes(preferences.getServerUrl(), resultId, documentId, download = true)

    suspend fun reExtractLocal(resultId: String): ApiResult<ResultDetailResponse> =
        resultsApi.reExtractLocal(preferences.getServerUrl(), resultId)

    suspend fun aiExtract(resultId: String): ApiResult<ResultDetailResponse> =
        resultsApi.aiExtract(preferences.getServerUrl(), resultId)

    suspend fun updateResultSummary(
        resultId: String,
        request: SummaryUpdateRequest,
    ): ApiResult<ResultDetailResponse> =
        resultsApi.updateSummary(preferences.getServerUrl(), resultId, request)

    suspend fun deleteResult(resultId: String): ApiResult<LogoutResponse> =
        resultsApi.deleteResult(preferences.getServerUrl(), resultId)

    suspend fun addGrade(
        resultId: String,
        request: GradeInputRequest,
    ): ApiResult<GradeMutationResponse> =
        resultsApi.addGrade(preferences.getServerUrl(), resultId, request)

    suspend fun updateGrade(
        resultId: String,
        gradeId: String,
        request: GradeInputRequest,
    ): ApiResult<GradeMutationResponse> =
        resultsApi.updateGrade(preferences.getServerUrl(), resultId, gradeId, request)

    suspend fun deleteGrade(resultId: String, gradeId: String): ApiResult<ResultDetailResponse> =
        resultsApi.deleteGrade(preferences.getServerUrl(), resultId, gradeId)

    suspend fun verifyResult(resultId: String): ApiResult<ResultDetailResponse> =
        resultsApi.verifyResult(preferences.getServerUrl(), resultId)

    suspend fun listComments(resultId: String): ApiResult<CommentsListResponse> =
        resultsApi.listComments(preferences.getServerUrl(), resultId)

    suspend fun postComment(
        resultId: String,
        body: String,
        parentCommentId: String? = null,
    ): ApiResult<CommentMutationResponse> =
        resultsApi.postComment(preferences.getServerUrl(), resultId, body, parentCommentId)

    // ===== GPA =====
    suspend fun getGpaReport(
        studentId: String? = null,
        weakThreshold: Double? = null,
    ): ApiResult<GpaEndpointResponse> =
        gpaApi.getGpaReport(preferences.getServerUrl(), studentId, weakThreshold)

    suspend fun calculateTargetGpa(request: TargetGpaRequest): ApiResult<TargetGpaResponse> =
        gpaApi.calculateTargetGpa(preferences.getServerUrl(), request)

    suspend fun updateResitStatus(
        courseCode: String,
        status: String,
        note: String? = null,
    ): ApiResult<ResitUpdateResponse> =
        gpaApi.updateResitStatus(preferences.getServerUrl(), courseCode, status, note)

    // ===== Parent AI Companion =====
    suspend fun getAiStatus(): ApiResult<AiStatusResponse> =
        aiApi.getStatus(preferences.getServerUrl())

    suspend fun acknowledgeAiNotice(): ApiResult<AiAcknowledgeNoticeResponse> =
        aiApi.acknowledgeNotice(preferences.getServerUrl())

    suspend fun listAiConversations(): ApiResult<AiConversationsListResponse> =
        aiApi.listConversations(preferences.getServerUrl())

    suspend fun createAiConversation(title: String? = null): ApiResult<AiConversationResponse> =
        aiApi.createConversation(preferences.getServerUrl(), title)

    suspend fun getAiConversation(conversationId: String): ApiResult<AiConversationDetailResponse> =
        aiApi.getConversation(preferences.getServerUrl(), conversationId)

    suspend fun deleteAiConversation(conversationId: String): ApiResult<LogoutResponse> =
        aiApi.deleteConversation(preferences.getServerUrl(), conversationId)

    suspend fun sendAiMessage(
        conversationId: String,
        message: String,
        studentId: String? = null,
    ): ApiResult<AiSendMessageResponse> =
        aiApi.sendMessage(preferences.getServerUrl(), conversationId, message, studentId)

    // ===== Focus Timer & Study Hours =====
    suspend fun getFocusReport(studentId: String? = null): ApiResult<FocusEndpointResponse> =
        focusApi.getFocusReport(preferences.getServerUrl(), studentId)

    suspend fun addFocusCourse(request: AddFocusCourseRequest): ApiResult<AddFocusCourseResponse> =
        focusApi.addCourse(preferences.getServerUrl(), request)

    suspend fun setFocusCourseExcluded(courseCode: String, excluded: Boolean): ApiResult<ExcludeFocusCourseResponse> =
        focusApi.setCourseExcluded(preferences.getServerUrl(), courseCode, excluded)

    suspend fun updateFocusGoals(dailyTargetMinutes: Int, weeklyTargetMinutes: Int): ApiResult<UpdateFocusGoalsResponse> =
        focusApi.updateGoals(preferences.getServerUrl(), dailyTargetMinutes, weeklyTargetMinutes)

    suspend fun startFocusSession(request: StartFocusSessionRequest): ApiResult<FocusSessionResponse> =
        focusApi.startSession(preferences.getServerUrl(), request)

    suspend fun pauseFocusSession(sessionId: String): ApiResult<FocusSessionResponse> =
        focusApi.pauseSession(preferences.getServerUrl(), sessionId)

    suspend fun resumeFocusSession(sessionId: String): ApiResult<FocusSessionResponse> =
        focusApi.resumeSession(preferences.getServerUrl(), sessionId)

    suspend fun confirmFocusCheckin(sessionId: String): ApiResult<FocusSessionResponse> =
        focusApi.confirmCheckin(preferences.getServerUrl(), sessionId)

    suspend fun stopFocusSession(sessionId: String): ApiResult<FocusSessionResponse> =
        focusApi.stopSession(preferences.getServerUrl(), sessionId)

    suspend fun deleteFocusSession(sessionId: String): ApiResult<DeleteFocusSessionResponse> =
        focusApi.deleteSession(preferences.getServerUrl(), sessionId)

    // ===== Notifications =====
    suspend fun listNotifications(
        limit: Int = 30,
        unreadOnly: Boolean = false,
    ): ApiResult<NotificationsListResponse> =
        notificationsApi.listNotifications(preferences.getServerUrl(), limit, unreadOnly)

    suspend fun markAllNotificationsRead(): ApiResult<MarkAllReadResponse> =
        notificationsApi.markAllRead(preferences.getServerUrl())

    suspend fun markNotificationRead(notificationId: String): ApiResult<SimpleOkResponse> =
        notificationsApi.markRead(preferences.getServerUrl(), notificationId)

    // ===== Notification & Check-in Tracking =====
    suspend fun getSeenNotificationIds(): Set<String> = preferences.getSeenNotificationIds()

    suspend fun isNotificationsBaselineSeeded(): Boolean = preferences.isNotificationsBaselineSeeded()

    suspend fun markNotificationsSeen(ids: Collection<String>, markBaselineSeeded: Boolean = true) =
        preferences.markNotificationsSeen(ids, markBaselineSeeded)

    suspend fun getLastPromptedCheckinKey(): String? = preferences.getLastPromptedCheckinKey()

    suspend fun setLastPromptedCheckinKey(key: String?) = preferences.setLastPromptedCheckinKey(key)
}
