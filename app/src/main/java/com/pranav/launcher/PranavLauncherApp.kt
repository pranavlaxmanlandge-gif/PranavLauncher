package com.pranav.launcher

import android.app.Application
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.PreferencesRepository

class PranavLauncherApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var appRepository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        appRepository = AppRepository(this)
    }
}
