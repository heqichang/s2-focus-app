package io.github.heqichang.focus

import android.app.Application
import android.content.Context

class FocusApp : Application() {

    companion object {
        lateinit var appContext: Context
            private set
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
    }
}
