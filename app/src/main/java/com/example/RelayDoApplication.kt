package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.imageLoader
import com.example.di.AppContainer
import com.example.notifications.RelayDoNotificationManager
import com.google.firebase.FirebaseApp

/**
 * Application-scoped host configuring eager persistent Firestore disk caching,
 * notification channels, background coroutine scope, memory-trim cleanup,
 * and the singleton [AppContainer].
 */
class RelayDoApplication : Application() {

    val appContainer: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
        // Ensure Firestore settings & notification channels initialize before any Service or Worker starts.
        runCatching { appContainer.firestore }
        RelayDoNotificationManager.ensureChannels(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { imageLoader.memoryCache?.clear() }
        }
    }
}
