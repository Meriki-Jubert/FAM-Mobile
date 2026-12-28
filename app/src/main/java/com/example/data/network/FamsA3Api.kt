package com.example.data.network

import kotlinx.serialization.encodeToString
import java.net.URLEncoder

/**
 * Modular API helpers for Phase A3 endpoints (/api/focus, /api/notifications).
 * Strictly matches server route files with zero invented endpoints or fields.
 */
class FocusApi(private val client: FamsApiClient) {

    suspend fun getFocusReport(
        baseUrl: String,
        studentId: String? = null,
    ): ApiResult<FocusEndpointResponse> {
        val query = if (!studentId.isNullOrBlank()) "?studentId=${enc(studentId)}" else ""
        return client.executeJsonRequest(baseUrl, "/api/focus$query", "GET", null) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusEndpointResponse>(body))
        }
    }

    suspend fun addCourse(
        baseUrl: String,
        request: AddFocusCourseRequest,
    ): ApiResult<AddFocusCourseResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(baseUrl, "/api/focus/courses", "POST", payload) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<AddFocusCourseResponse>(body))
        }
    }

    suspend fun setCourseExcluded(
        baseUrl: String,
        courseCode: String,
        excluded: Boolean,
    ): ApiResult<ExcludeFocusCourseResponse> {
        val payload = client.json.encodeToString(ExcludeFocusCourseRequest(excluded = excluded))
        val encodedCode = enc(courseCode.trim().uppercase())
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/courses/$encodedCode/exclude",
            method = "PUT",
            bodyJson = payload,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<ExcludeFocusCourseResponse>(body))
        }
    }

    suspend fun updateGoals(
        baseUrl: String,
        dailyTargetMinutes: Int,
        weeklyTargetMinutes: Int,
    ): ApiResult<UpdateFocusGoalsResponse> {
        val payload = client.json.encodeToString(
            UpdateFocusGoalsRequest(
                dailyTargetMinutes = dailyTargetMinutes,
                weeklyTargetMinutes = weeklyTargetMinutes,
            ),
        )
        return client.executeJsonRequest(baseUrl, "/api/focus/goals", "PUT", payload) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<UpdateFocusGoalsResponse>(body))
        }
    }

    suspend fun startSession(
        baseUrl: String,
        request: StartFocusSessionRequest,
    ): ApiResult<FocusSessionResponse> {
        val payload = client.json.encodeToString(request)
        return client.executeJsonRequest(baseUrl, "/api/focus/sessions/start", "POST", payload) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusSessionResponse>(body))
        }
    }

    suspend fun pauseSession(
        baseUrl: String,
        sessionId: String,
    ): ApiResult<FocusSessionResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/sessions/${enc(sessionId)}/pause",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusSessionResponse>(body))
        }

    suspend fun resumeSession(
        baseUrl: String,
        sessionId: String,
    ): ApiResult<FocusSessionResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/sessions/${enc(sessionId)}/resume",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusSessionResponse>(body))
        }

    suspend fun confirmCheckin(
        baseUrl: String,
        sessionId: String,
    ): ApiResult<FocusSessionResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/sessions/${enc(sessionId)}/checkin",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusSessionResponse>(body))
        }

    suspend fun stopSession(
        baseUrl: String,
        sessionId: String,
    ): ApiResult<FocusSessionResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/sessions/${enc(sessionId)}/stop",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<FocusSessionResponse>(body))
        }

    suspend fun deleteSession(
        baseUrl: String,
        sessionId: String,
    ): ApiResult<DeleteFocusSessionResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/focus/sessions/${enc(sessionId)}",
            method = "DELETE",
            bodyJson = null,
        ) { body, _ ->
            val parsed = if (body.isBlank()) DeleteFocusSessionResponse(true)
            else client.json.decodeFromString<DeleteFocusSessionResponse>(body)
            ApiResult.Success(parsed)
        }
}

class NotificationsApi(private val client: FamsApiClient) {

    suspend fun listNotifications(
        baseUrl: String,
        limit: Int = 30,
        unreadOnly: Boolean = false,
    ): ApiResult<NotificationsListResponse> {
        val safeLimit = limit.coerceIn(1, 100)
        val unreadParam = if (unreadOnly) "&unreadOnly=1" else ""
        return client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/notifications?limit=$safeLimit$unreadParam",
            method = "GET",
            bodyJson = null,
        ) { body, _ ->
            ApiResult.Success(client.json.decodeFromString<NotificationsListResponse>(body))
        }
    }

    suspend fun markAllRead(baseUrl: String): ApiResult<MarkAllReadResponse> =
        client.executeJsonRequest(baseUrl, "/api/notifications/read-all", "POST", null) { body, _ ->
            val parsed = if (body.isBlank()) MarkAllReadResponse(true)
            else client.json.decodeFromString<MarkAllReadResponse>(body)
            ApiResult.Success(parsed)
        }

    suspend fun markRead(
        baseUrl: String,
        notificationId: String,
    ): ApiResult<SimpleOkResponse> =
        client.executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/notifications/${enc(notificationId)}/read",
            method = "POST",
            bodyJson = null,
        ) { body, _ ->
            val parsed = if (body.isBlank()) SimpleOkResponse(true)
            else client.json.decodeFromString<SimpleOkResponse>(body)
            ApiResult.Success(parsed)
        }
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
