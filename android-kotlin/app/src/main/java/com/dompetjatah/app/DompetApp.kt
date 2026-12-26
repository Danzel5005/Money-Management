package com.dompetjatah.app

import android.app.Application
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.data.Profiles

/** Runs before any screen, widget, alarm or listener, so all of them speak the chosen language. */
class DompetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Language.english = AppearancePrefs(Profiles.activeContext(this)).language == "en"
    }
}
