package com.monofocus

import android.app.Application
import com.monofocus.di.AppContainer

class MonoFocusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}
