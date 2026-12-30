package com.example

import android.app.Application
import com.example.core.di.AppContainer
import com.example.core.notifications.KlawdENotifier
import com.example.core.sync.MeshSyncWorker

class KlawdEApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        KlawdENotifier.ensureChannels(this)
        MeshSyncWorker.schedulePeriodic(this)
        // Do NOT seed fake accounts automatically; user must sign in or explicitly opt into Demo mode.
    }
}
