package com.example.data.network

sealed class ApiFailure {
    data class Unauthorized(
        val code: String?,
        val message: String?,
    ) : ApiFailure()

    data class PasswordChangeRequired(
        val message: String?,
    ) : ApiFailure()

    data class RateLimited(
        val retryAfterSeconds: Int,
        val message: String?,
    ) : ApiFailure()

    data class HttpError(
        val statusCode: Int,
        val code: String?,
        val message: String?,
    ) : ApiFailure()

    data class TlsFailure(
        val message: String?,
    ) : ApiFailure()

    data class NetworkUnreachable(
        val message: String?,
    ) : ApiFailure()

    data object InvalidServerUrl : ApiFailure()

    data class ParseError(
        val message: String?,
    ) : ApiFailure()
}

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val failure: ApiFailure) : ApiResult<Nothing>()
}
