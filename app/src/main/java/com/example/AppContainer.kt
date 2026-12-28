package com.example

import android.content.Context
import com.example.data.network.AiApi
import com.example.data.network.EncryptedCookieJar
import com.example.data.network.FamsApiClient
import com.example.data.network.GpaApi
import com.example.data.network.ResultsApi
import com.example.data.preferences.AppPreferences
import com.example.data.repository.FamsRepository
import com.example.data.storage.PdfCacheManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferences(appContext)
    val cookieJar = EncryptedCookieJar(appContext)
    val pdfCacheManager = PdfCacheManager(appContext)
    val apiClient = FamsApiClient(cookieJar = cookieJar)
    val resultsApi = ResultsApi(apiClient)
    val gpaApi = GpaApi(apiClient)
    val aiApi = AiApi(apiClient)
    val repository = FamsRepository(
        preferences = preferences,
        apiClient = apiClient,
        resultsApi = resultsApi,
        gpaApi = gpaApi,
        aiApi = aiApi,
        pdfCacheManager = pdfCacheManager,
    )
}
