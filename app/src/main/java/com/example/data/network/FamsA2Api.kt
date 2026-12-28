package com.example.data.network

import kotlinx.serialization.encodeToString
import java.net.URLEncoder

/**
 * Modular API helpers for Phase A2 endpoints (/api/results, /api/gpa, /api/ai).
 * Strictly matches the server route files with zero invented endpoints or fields.
 */
class ResultsApi(private val client: FamsApiClient) {

    suspend fun listResults(
        baseUrl: String,
        studentId: String? = null,
        academicYear: String? = null,
        semester: String? = null,
        status: String? = null,
    ): ApiResult<ResultsListResponse> {
        val params = buildList {
            if (!studentId.isNullOrBlank()) add("studentId=${enc(studentId)}")
            if (!academicYear.isNullOrBlank()) add("academicYear=${enc(academicYear)}")
            if (!semester.isNullOrBlank()) add("semester=${enc(semester)}")
            if (!status.isNullOrBlank()) add("status=${enc(status)}")
        }
        val query = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return client.executeJsonRequest(baseUrl, "/api/results$query", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultsListResponse>(body))
        }
    }

    suspend fun getMyScale(baseUrl: String): ApiResult<MyScaleResponse> =
        client.executeJsonRequest(baseUrl, "/api/results/my-scale", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<MyScaleResponse>(body))
        }

    suspend fun getResultDetail(baseUrl: String, resultId: String): ApiResult<ResultDetailResponse> =
        client.executeJsonRequest(baseUrl, "/api/results/${enc(resultId)}", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun uploadResult(
        baseUrl: String,
        institution: String,
        academicYear: String,
        semester: String,
        filename: String,
        pdfBytes: ByteArray,
    ): ApiResult<ResultDetailResponse> =
        client.executePdfMultipart(
            baseUrl = baseUrl,
            path = "/api/results",
            filename = filename,
            pdfBytes = pdfBytes,
            fields = mapOf(
                "institution" to institution.trim(),
                "academicYear" to academicYear.trim(),
                "semester" to semester.trim(),
            ),
            useLongTimeout = true,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun replacePdf(
        baseUrl: String,
        resultId: String,
        filename: String,
        pdfBytes: ByteArray,
    ): ApiResult<ResultDetailResponse> =
        client.executePdfMultipart(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/replace-pdf",
            filename = filename,
            pdfBytes = pdfBytes,
            useLongTimeout = true,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun downloadPdfBytes(
        baseUrl: String,
        resultId: String,
        documentId: String? = null,
        download: Boolean = false,
    ): ApiResult<ByteArray> {
        val basePath = if (!documentId.isNullOrBlank()) {
            "/api/results/${enc(resultId)}/documents/${enc(documentId)}/pdf"
        } else {
            "/api/results/${enc(resultId)}/pdf"
        }
        val query = if (download) "?download=1" else ""
        return client.executeBytesRequest(baseUrl, "$basePath$query", useLongTimeout = true)
    }

    suspend fun reExtractLocal(baseUrl: String, resultId: String): ApiResult<ResultDetailResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/re-extract",
            method = "POST",
            bodyJson = null,
            useLongTimeout = true,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun aiExtract(baseUrl: String, resultId: String): ApiResult<ResultDetailResponse> {
        val payload = client.json.encodeToString(AiExtractRequest(confirmed = true))
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/ai-extract",
            method = "POST",
            bodyJson = payload,
            useLongTimeout = true,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }
    }

    suspend fun updateSummary(
        baseUrl: String,
        resultId: String,
        request: SummaryUpdateRequest,
    ): ApiResult<ResultDetailResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/summary",
            method = "PATCH",
            bodyJson = payload,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }
    }

    suspend fun deleteResult(baseUrl: String, resultId: String): ApiResult<LogoutResponse> =
        client.executeJsonRequest(baseUrl, "/api/results/${enc(resultId)}", "DELETE", null) { body, _ ->
            val parsed = if (body.isBlank()) LogoutResponse(true)
            else client.json.decodeFromString<LogoutResponse>(body)
            ApiResult.Success(parsed)
        }

    suspend fun addGrade(
        baseUrl: String,
        resultId: String,
        request: GradeInputRequest,
    ): ApiResult<GradeMutationResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/grades",
            method = "POST",
            bodyJson = payload,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<GradeMutationResponse>(body))
        }
    }

    suspend fun updateGrade(
        baseUrl: String,
        resultId: String,
        gradeId: String,
        request: GradeInputRequest,
    ): ApiResult<GradeMutationResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/grades/${enc(gradeId)}",
            method = "PUT",
            bodyJson = payload,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<GradeMutationResponse>(body))
        }
    }

    suspend fun deleteGrade(
        baseUrl: String,
        resultId: String,
        gradeId: String,
    ): ApiResult<ResultDetailResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/grades/${enc(gradeId)}",
            method = "DELETE",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun verifyResult(baseUrl: String, resultId: String): ApiResult<ResultDetailResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/verify",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResultDetailResponse>(body))
        }

    suspend fun listComments(baseUrl: String, resultId: String): ApiResult<CommentsListResponse> =
        client.executeJsonRequest(baseUrl, "/api/results/${enc(resultId)}/comments", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<CommentsListResponse>(body))
        }

    suspend fun postComment(
        baseUrl: String,
        resultId: String,
        body: String,
        parentCommentId: String? = null,
    ): ApiResult<CommentMutationResponse> {
        val payload = client.json.encodeToString(
            CommentInputRequest(body = body.trim(), parentCommentId = parentCommentId),
        )
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/results/${enc(resultId)}/comments",
            method = "POST",
            bodyJson = payload,
        ) { raw, _ ->
            ApiResult.Success(client.json.decodeFromString<CommentMutationResponse>(raw))
        }
    }
}

class GpaApi(private val client: FamsApiClient) {

    suspend fun getGpaReport(
        baseUrl: String,
        studentId: String? = null,
        weakThreshold: Double? = null,
    ): ApiResult<GpaEndpointResponse> {
        val params = buildList {
            if (!studentId.isNullOrBlank()) add("studentId=${enc(studentId)}")
            if (weakThreshold != null) add("weakThreshold=${enc(weakThreshold.toString())}")
        }
        val query = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return client.executeJsonRequest(baseUrl, "/api/gpa$query", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<GpaEndpointResponse>(body))
        }
    }

    suspend fun calculateTargetGpa(
        baseUrl: String,
        request: TargetGpaRequest,
    ): ApiResult<TargetGpaResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(baseUrl, "/api/gpa/target", "POST", payload) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<TargetGpaResponse>(body))
        }
    }

    suspend fun updateResitStatus(
        baseUrl: String,
        courseCode: String,
        status: String,
        note: String? = null,
    ): ApiResult<ResitUpdateResponse> {
        val payload = client.json.encodeToString(ResitUpdateRequest(status = status, note = note?.trim()?.ifEmpty { null }))
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/gpa/resits/${enc(courseCode.trim().uppercase())}",
            method = "PUT",
            bodyJson = payload,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ResitUpdateResponse>(body))
        }
    }
}

class AiApi(private val client: FamsApiClient) {

    suspend fun getStatus(baseUrl: String): ApiResult<AiStatusResponse> =
        client.executeJsonRequest(baseUrl, "/api/ai/status", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiStatusResponse>(body))
        }

    suspend fun acknowledgeNotice(baseUrl: String): ApiResult<AiAcknowledgeNoticeResponse> =
        client.executeJsonRequest(baseUrl, "/api/ai/acknowledge-notice", "POST", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiAcknowledgeNoticeResponse>(body))
        }

    suspend fun listConversations(baseUrl: String): ApiResult<AiConversationsListResponse> =
        client.executeJsonRequest(baseUrl, "/api/ai/conversations", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiConversationsListResponse>(body))
        }

    suspend fun createConversation(
        baseUrl: String,
        title: String? = null,
    ): ApiResult<AiConversationResponse> {
        val payload = client.json.encodeToString(AiCreateConversationRequest(title = title))
        return client.executeJsonRequest(baseUrl, "/api/ai/conversations", "POST", payload) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiConversationResponse>(body))
        }
    }

    suspend fun getConversation(
        baseUrl: String,
        conversationId: String,
    ): ApiResult<AiConversationDetailResponse> =
        client.executeJsonRequest(baseUrl, "/api/ai/conversations/${enc(conversationId)}", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiConversationDetailResponse>(body))
        }

    suspend fun deleteConversation(
        baseUrl: String,
        conversationId: String,
    ): ApiResult<LogoutResponse> =
        client.executeJsonRequest(baseUrl, "/api/ai/conversations/${enc(conversationId)}", "DELETE", null) { body, _ ->
            val parsed = if (body.isBlank()) LogoutResponse(true)
            else client.json.decodeFromString<LogoutResponse>(body)
            ApiResult.Success(parsed)
        }

    suspend fun sendMessage(
        baseUrl: String,
        conversationId: String,
        message: String,
        studentId: String? = null,
    ): ApiResult<AiSendMessageResponse> {
        val payload = client.json.encodeToString(AiSendMessageRequest(message = message.trim(), studentId = studentId))
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/ai/conversations/${enc(conversationId)}/messages",
            method = "POST",
            bodyJson = payload,
            useLongTimeout = true,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AiSendMessageResponse>(body))
        }
    }
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
