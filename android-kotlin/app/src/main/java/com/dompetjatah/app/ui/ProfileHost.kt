package com.dompetjatah.app.ui

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.dompetjatah.app.DailyAlarmReceiver
import com.dompetjatah.app.Language
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.native.BillReminder
import com.dompetjatah.app.native.RecordReminder
import com.dompetjatah.app.t

/**
 * Holds the view model of the open profile. Switching throws it away and starts a
 * new one, so nothing of one profile stays on screen in the next, and its PIN is asked.
 */
class ProfileHost(application: Application) : AndroidViewModel(application) {
    private val models = ViewModelStore()

    var model by mutableStateOf(start())
        private set

    private var opened = false

    /** True only the first time, so Beranda comes in once each time the app is opened. */
    fun takeIntro(): Boolean = !opened.also { opened = true }

    private fun start(): AppViewModel {
        val own = Profiles.activeContext(getApplication())
        Language.english = AppearancePrefs(own).language == "en"
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(own, this@ProfileHost) as T
        }
        return ViewModelProvider(models, factory)[AppViewModel::class.java]
    }

    /** Does nothing for the open profile or one that no longer exists. */
    fun open(id: Int) {
        val profile = Profiles.list(getApplication()).firstOrNull { it.id == id } ?: return
        if (id == model.profileId) return
        restart(id)
        model.toast(t("Profil {0} dibuka.", profile.name))
    }

    /** Deletes the open profile and goes back to the first one. False when nothing could be written. */
    fun deleteOpen(): Boolean {
        val id = model.profileId
        val own = Profiles.context(getApplication(), id)
        if (!Profiles.delete(getApplication(), id)) return false
        DailyAlarmReceiver.cancel(own)
        BillReminder.sync(own, emptyList())
        RecordReminder.sync(own, AppState())
        own.getSystemService(NotificationManager::class.java)?.let { manager ->
            for (index in 0 until 24) manager.cancel(Profiles.slot(own, 10 + index))
        }
        restart(Profiles.FIRST)
        model.toast(t("Profil dihapus."))
        return true
    }

    private fun restart(id: Int) {
        Profiles.setActive(getApplication<Application>() as Context, id)
        models.clear()
        model = start()
    }

    override fun onCleared() = models.clear()
}
