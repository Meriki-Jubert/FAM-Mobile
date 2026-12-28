package com.example

import android.content.Context
import com.example.data.network.EncryptedCookieJar
import com.example.data.network.FamsApiClient
import com.example.data.preferences.AppPreferences
import com.example.data.repository.FamsRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferences(appContext)
    val cookieJar = EncryptedCookieJar(appContext)
    val apiClient = FamsApiClient(cookieJar = cookieJar)
    val repository = FamsRepository(
        preferences = preferences,
        apiClient = apiClient,
    )
}
