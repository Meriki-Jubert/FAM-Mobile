package com.example.ui.util

import com.example.data.network.ApiFailure

object ApiErrorFormatter {
    fun format(failure: ApiFailure): String = when (failure) {
        is ApiFailure.Unauthorized -> failure.message ?: "Your session has expired. Please sign in again."
        is ApiFailure.PasswordChangeRequired -> failure.message ?: "Please change your temporary password to continue."
        is ApiFailure.RateLimited -> failure.message ?: "Too many requests. Please wait ${failure.retryAfterSeconds}s and try again."
        is ApiFailure.HttpError -> when {
            !failure.message.isNullOrBlank() -> failure.message
            failure.statusCode == 403 -> "You do not have permission to perform this action."
            failure.statusCode == 404 -> "The requested item was not found."
            failure.statusCode == 409 -> "This change conflicts with existing data."
            failure.statusCode == 413 -> "The file is too large (maximum 10 MB)."
            failure.statusCode == 502 -> "The AI service could not complete this request. Please try again."
            failure.statusCode == 503 -> "This service is currently unavailable on your server."
            else -> "Server returned an unexpected error (HTTP ${failure.statusCode})."
        }
        is ApiFailure.TlsFailure -> "Secure connection failed (TLS certificate not trusted)." +
            (failure.message?.let { "\n$it" } ?: "")
        is ApiFailure.NetworkUnreachable -> "You appear to be offline or the home server is unreachable." +
            (failure.message?.let { "\n$it" } ?: "")
        is ApiFailure.InvalidServerUrl -> "Server URL is invalid. Check your Account settings."
        is ApiFailure.ParseError -> "Could not read the server's response." +
            (failure.message?.let { " ($it)" } ?: "")
    }
}
