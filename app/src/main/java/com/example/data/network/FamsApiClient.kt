package com.example.data.network

import com.example.data.preferences.ServerUrlNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Thin OkHttp client implementing strictly the FAMS A1 API contract.
 * - Never attaches an Origin header (same-origin CSRF policy).
 * - Never logs request/response bodies, passwords, or cookies.
 * - Ignores unknown JSON keys for forward compatibility.
 */
class FamsApiClient(
    private val cookieJar: EncryptedCookieJar,
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    },
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val okHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun checkHealth(baseUrl: String): ApiResult<HealthResponse> =
        executeJsonRequest(
            baseUrl = baseUrl,
            path = "/health",
            method = "GET",
            bodyJson = null,
            treat401AsSessionExpired = false,
        ) { rawBody, statusCode ->
            val parsed = json.decodeFromString<HealthResponse>(rawBody)
            if (statusCode == 200 || statusCode == 503) {
                ApiResult.Success(parsed)
            } else {
                ApiResult.Error(ApiFailure.HttpError(statusCode, parsed.status, null))
            }
        }

    suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): ApiResult<AuthSessionResponse> {
        val body = json.encodeToString(LoginRequest(username = username, password = password))
        return executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/auth/login",
            method = "POST",
            bodyJson = body,
            treat401AsSessionExpired = false,
        ) { rawBody, _ ->
            ApiResult.Success(json.decodeFromString<AuthSessionResponse>(rawBody))
        }
    }

    suspend fun me(baseUrl: String): ApiResult<AuthSessionResponse> =
        executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/auth/me",
            method = "GET",
            bodyJson = null,
            treat401AsSessionExpired = true,
        ) { rawBody, _ ->
            ApiResult.Success(json.decodeFromString<AuthSessionResponse>(rawBody))
        }

    suspend fun logout(baseUrl: String): ApiResult<LogoutResponse> {
        val result = executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/auth/logout",
            method = "POST",
            bodyJson = null,
            treat401AsSessionExpired = true,
        ) { rawBody, _ ->
            val parsed = if (rawBody.isBlank()) LogoutResponse(true)
            else json.decodeFromString<LogoutResponse>(rawBody)
            ApiResult.Success(parsed)
        }
        // Always drop local session cookie for this host on logout.
        clearCookiesForUrl(baseUrl)
        return result
    }

    suspend fun changePassword(
        baseUrl: String,
        currentPassword: String,
        newPassword: String,
    ): ApiResult<ChangePasswordResponse> {
        val body = json.encodeToString(
            ChangePasswordRequest(
                currentPassword = currentPassword,
                newPassword = newPassword,
            ),
        )
        return executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/auth/change-password",
            method = "POST",
            bodyJson = body,
            treat401AsSessionExpired = true,
            nonSessionExpiry401Codes = setOf("INVALID_CURRENT_PASSWORD"),
        ) { rawBody, _ ->
            ApiResult.Success(json.decodeFromString<ChangePasswordResponse>(rawBody))
        }
    }

    suspend fun dashboard(baseUrl: String): ApiResult<DashboardPayload> =
        executeJsonRequest(
            baseUrl = baseUrl,
            path = "/api/dashboard",
            method = "GET",
            bodyJson = null,
            treat401AsSessionExpired = true,
        ) { rawBody, _ ->
            val obj = json.decodeFromString<JsonObject>(rawBody)
            val role = obj["role"]?.jsonPrimitive?.contentOrNull?.lowercase()
            val payload: DashboardPayload = when (role) {
                "admin" -> json.decodeFromString<DashboardPayload.Admin>(rawBody)
                "parent" -> json.decodeFromString<DashboardPayload.Parent>(rawBody)
                "student" -> json.decodeFromString<DashboardPayload.Student>(rawBody)
                else -> return@executeJsonRequest ApiResult.Error(
                    ApiFailure.ParseError("Unsupported dashboard role."),
                )
            }
            ApiResult.Success(payload)
        }

    fun clearCookiesForUrl(baseUrl: String) {
        val normalized = ServerUrlNormalizer.normalizeAndValidate(baseUrl) ?: return
        val host = ServerUrlNormalizer.hostOf(normalized) ?: return
        cookieJar.clearForHost(host)
    }

    private suspend fun <T> executeJsonRequest(
        baseUrl: String,
        path: String,
        method: String,
        bodyJson: String?,
        treat401AsSessionExpired: Boolean,
        nonSessionExpiry401Codes: Set<String> = emptySet(),
        onSuccess: (rawBody: String, statusCode: Int) -> ApiResult<T>,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val normalizedBase = ServerUrlNormalizer.normalizeAndValidate(baseUrl)
            ?: return@withContext ApiResult.Error(ApiFailure.InvalidServerUrl)

        val requestBuilder = Request.Builder()
            .url("$normalizedBase$path")
            .header("Accept", "application/json")

        val requestBody = bodyJson?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> requestBuilder.get()
            "POST" -> requestBuilder.post(requestBody ?: "".toRequestBody(null))
            else -> requestBuilder.method(method, requestBody)
        }

        val response = try {
            okHttpClient.newCall(requestBuilder.build()).execute()
        } catch (e: SSLException) {
            return@withContext ApiResult.Error(ApiFailure.TlsFailure(e.message))
        } catch (e: IOException) {
            return@withContext ApiResult.Error(ApiFailure.NetworkUnreachable(e.message))
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            val code = res.code

            // Special handling for /health returning 503 JSON payload.
            if (path == "/health" && code == 503 && rawBody.isNotBlank()) {
                return@withContext try {
                    onSuccess(rawBody, code)
                } catch (e: Exception) {
                    ApiResult.Error(ApiFailure.ParseError(e.message))
                }
            }

            if (res.isSuccessful) {
                return@withContext try {
                    onSuccess(rawBody, code)
                } catch (e: Exception) {
                    ApiResult.Error(ApiFailure.ParseError(e.message))
                }
            }

            val parsedError = try {
                if (rawBody.isNotBlank()) json.decodeFromString<ApiErrorResponse>(rawBody) else null
            } catch (_: Exception) {
                null
            }
            val errCode = parsedError?.code
            val errMsg = parsedError?.error

            if (code == 429) {
                val retryHeader = res.header("Retry-After")?.trim()?.toIntOrNull()
                val retrySeconds = (retryHeader ?: parsedError?.retryAfterSeconds ?: 60).coerceAtLeast(1)
                return@withContext ApiResult.Error(
                    ApiFailure.RateLimited(
                        retryAfterSeconds = retrySeconds,
                        message = errMsg,
                    ),
                )
            }

            if (code == 403 && errCode == "PASSWORD_CHANGE_REQUIRED") {
                return@withContext ApiResult.Error(ApiFailure.PasswordChangeRequired(errMsg))
            }

            if (code == 401 && treat401AsSessionExpired && errCode !in nonSessionExpiry401Codes) {
                clearCookiesForUrl(normalizedBase)
                return@withContext ApiResult.Error(ApiFailure.Unauthorized(errCode, errMsg))
            }

            ApiResult.Error(ApiFailure.HttpError(statusCode = code, code = errCode, message = errMsg))
        }
    }
}
