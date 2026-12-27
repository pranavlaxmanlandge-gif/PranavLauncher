package com.pranav.launcher

import android.app.Application
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.IconPackManager
import com.pranav.launcher.data.PreferencesRepository
import com.pranav.launcher.data.ShortcutRepository
import com.pranav.launcher.data.WidgetRepository

class PranavLauncherApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var iconPackManager: IconPackManager
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var shortcutRepository: ShortcutRepository
        private set

    lateinit var widgetRepository: WidgetRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        iconPackManager = IconPackManager(this)
        appRepository = AppRepository(this, iconPackManager)
        shortcutRepository = ShortcutRepository(this)
        widgetRepository = WidgetRepository(this)
    }
}
