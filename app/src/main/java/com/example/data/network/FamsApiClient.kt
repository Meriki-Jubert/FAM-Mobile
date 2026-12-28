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
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Shared OkHttp client for FAMS API calls.
 * - Uses standard 15s timeouts for regular requests and 90s read/write timeouts for AI/upload requests.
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
    private val pdfMediaType = "application/pdf".toMediaType()

    private val okHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    // Shares the same connection pool, dispatcher, and EncryptedCookieJar.
    private val longTimeoutClient = okHttpClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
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

    internal suspend fun <T> executeJsonRequest(
        baseUrl: String,
        path: String,
        method: String,
        bodyJson: String?,
        treat401AsSessionExpired: Boolean = true,
        nonSessionExpiry401Codes: Set<String> = emptySet(),
        useLongTimeout: Boolean = false,
        onSuccess: (rawBody: String, statusCode: Int) -> ApiResult<T>,
    ): ApiResult<T> {
        val requestBody: RequestBody? = when {
            bodyJson != null -> bodyJson.toRequestBody(jsonMediaType)
            method == "POST" || method == "PUT" || method == "PATCH" -> "".toRequestBody(null)
            else -> null
        }
        return executeRawJson(
            baseUrl = baseUrl,
            path = path,
            method = method,
            body = requestBody,
            treat401AsSessionExpired = treat401AsSessionExpired,
            nonSessionExpiry401Codes = nonSessionExpiry401Codes,
            useLongTimeout = useLongTimeout,
            onSuccess = onSuccess,
        )
    }

    internal suspend fun <T> executePdfMultipart(
        baseUrl: String,
        path: String,
        filename: String,
        pdfBytes: ByteArray,
        fields: Map<String, String> = emptyMap(),
        useLongTimeout: Boolean = true,
        onSuccess: (rawBody: String, statusCode: Int) -> ApiResult<T>,
    ): ApiResult<T> {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .apply {
                fields.forEach { (k, v) -> addFormDataPart(k, v) }
                addFormDataPart(
                    name = "pdf",
                    filename = filename,
                    body = pdfBytes.toRequestBody(pdfMediaType),
                )
            }
            .build()
        return executeRawJson(
            baseUrl = baseUrl,
            path = path,
            method = "POST",
            body = multipart,
            treat401AsSessionExpired = true,
            useLongTimeout = useLongTimeout,
            onSuccess = onSuccess,
        )
    }

    internal suspend fun executeBytesRequest(
        baseUrl: String,
        path: String,
        useLongTimeout: Boolean = true,
    ): ApiResult<ByteArray> = withContext(Dispatchers.IO) {
        val normalizedBase = ServerUrlNormalizer.normalizeAndValidate(baseUrl)
            ?: return@withContext ApiResult.Error(ApiFailure.InvalidServerUrl)

        val request = Request.Builder()
            .url("$normalizedBase$path")
            .header("Accept", "application/pdf")
            .get()
            .build()

        val client = if (useLongTimeout) longTimeoutClient else okHttpClient
        val response = try {
            client.newCall(request).execute()
        } catch (e: SSLException) {
            return@withContext ApiResult.Error(ApiFailure.TlsFailure(formatException(e)))
        } catch (e: IOException) {
            return@withContext ApiResult.Error(ApiFailure.NetworkUnreachable(formatException(e)))
        }

        response.use { res ->
            if (res.isSuccessful) {
                val bytes = res.body?.bytes()
                    ?: return@withContext ApiResult.Error(ApiFailure.ParseError("Empty PDF response."))
                return@withContext ApiResult.Success(bytes)
            }
            val rawBody = res.body?.string().orEmpty()
            mapHttpFailure(
                normalizedBase = normalizedBase,
                statusCode = res.code,
                rawBody = rawBody,
                retryAfterHeader = res.header("Retry-After"),
                treat401AsSessionExpired = true,
                nonSessionExpiry401Codes = emptySet(),
            )
        }
    }

    private suspend fun <T> executeRawJson(
        baseUrl: String,
        path: String,
        method: String,
        body: RequestBody?,
        treat401AsSessionExpired: Boolean,
        nonSessionExpiry401Codes: Set<String> = emptySet(),
        useLongTimeout: Boolean = false,
        onSuccess: (rawBody: String, statusCode: Int) -> ApiResult<T>,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val normalizedBase = ServerUrlNormalizer.normalizeAndValidate(baseUrl)
            ?: return@withContext ApiResult.Error(ApiFailure.InvalidServerUrl)

        val requestBuilder = Request.Builder()
            .url("$normalizedBase$path")
            .header("Accept", "application/json")

        when (method) {
            "GET" -> requestBuilder.get()
            "DELETE" -> if (body != null) requestBuilder.delete(body) else requestBuilder.delete()
            "POST" -> requestBuilder.post(body ?: "".toRequestBody(null))
            "PUT" -> requestBuilder.put(body ?: "".toRequestBody(null))
            "PATCH" -> requestBuilder.patch(body ?: "".toRequestBody(null))
            else -> requestBuilder.method(method, body)
        }

        val client = if (useLongTimeout) longTimeoutClient else okHttpClient
        val response = try {
            client.newCall(requestBuilder.build()).execute()
        } catch (e: SSLException) {
            return@withContext ApiResult.Error(ApiFailure.TlsFailure(formatException(e)))
        } catch (e: IOException) {
            return@withContext ApiResult.Error(ApiFailure.NetworkUnreachable(formatException(e)))
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            val code = res.code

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

            mapHttpFailure(
                normalizedBase = normalizedBase,
                statusCode = code,
                rawBody = rawBody,
                retryAfterHeader = res.header("Retry-After"),
                treat401AsSessionExpired = treat401AsSessionExpired,
                nonSessionExpiry401Codes = nonSessionExpiry401Codes,
            )
        }
    }

    private fun mapHttpFailure(
        normalizedBase: String,
        statusCode: Int,
        rawBody: String,
        retryAfterHeader: String?,
        treat401AsSessionExpired: Boolean,
        nonSessionExpiry401Codes: Set<String>,
    ): ApiResult.Error {
        val parsedError = try {
            if (rawBody.isNotBlank()) json.decodeFromString<ApiErrorResponse>(rawBody) else null
        } catch (_: Exception) {
            null
        }
        val errCode = parsedError?.code
        val errMsg = parsedError?.error

        if (statusCode == 429) {
            val retryHeader = retryAfterHeader?.trim()?.toIntOrNull()
            val retrySeconds = (retryHeader ?: parsedError?.retryAfterSeconds ?: 60).coerceAtLeast(1)
            return ApiResult.Error(
                ApiFailure.RateLimited(
                    retryAfterSeconds = retrySeconds,
                    message = errMsg,
                ),
            )
        }

        if (statusCode == 403 && errCode == "PASSWORD_CHANGE_REQUIRED") {
            return ApiResult.Error(ApiFailure.PasswordChangeRequired(errMsg))
        }

        if (statusCode == 401 && treat401AsSessionExpired && errCode !in nonSessionExpiry401Codes) {
            clearCookiesForUrl(normalizedBase)
            return ApiResult.Error(ApiFailure.Unauthorized(errCode, errMsg))
        }

        return ApiResult.Error(ApiFailure.HttpError(statusCode = statusCode, code = errCode, message = errMsg))
    }

    private fun formatException(error: Throwable): String {
        val parts = mutableListOf<String>()
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 3) {
            val name = current::class.java.simpleName.ifBlank { current::class.java.name }
            val msg = current.message?.trim()?.takeIf { it.isNotEmpty() }
            val entry = if (msg != null) "$name: $msg" else name
            if (entry !in parts) {
                parts.add(entry)
            }
            current = current.cause
            depth += 1
        }
        return parts.joinToString("\nCaused by: ")
    }
}
