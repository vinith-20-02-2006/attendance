package com.attendtrack.app

import android.app.Application
import com.attendtrack.app.data.local.PlatformContext

class AttendTrackApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(PlatformContext(this))
    }
}
