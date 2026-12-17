package com.rel.languager

import android.app.Application

class LanguagerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PreferencesRepository.init()
    }
}
