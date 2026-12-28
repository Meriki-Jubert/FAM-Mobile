package com.example.data.repository

import com.example.data.network.ApiResult
import com.example.data.network.AuthSessionResponse
import com.example.data.network.ChangePasswordResponse
import com.example.data.network.DashboardPayload
import com.example.data.network.FamsApiClient
import com.example.data.network.HealthResponse
import com.example.data.network.LogoutResponse
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import kotlinx.coroutines.flow.Flow

class FamsRepository(
    private val preferences: AppPreferences,
    private val apiClient: FamsApiClient,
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

    suspend fun logout(): ApiResult<LogoutResponse> =
        apiClient.logout(preferences.getServerUrl())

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
    }
}
