package com.example

import android.app.Application
import com.example.notifications.FamsNotificationHelper

class FamsApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        FamsNotificationHelper.ensureChannels(this)
    }
}
