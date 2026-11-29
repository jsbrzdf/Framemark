package com.example.framemark

import android.app.Application
import com.example.framemark.di.AppContainer

class FrameMarkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
