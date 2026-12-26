package com.dompetjatah.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.key
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.ui.AppViewModel
import com.dompetjatah.app.ui.DompetJatahApp
import com.dompetjatah.app.ui.ProfileHost
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.widget.WalletWidget

/**
 * The single activity, same class name as the Capacitor build.
 *
 * Nothing else lives here: the document, the migration and every screen are in
 * Compose. Keeping the class name keeps the launcher shortcut, the notification
 * deep link and the notification-listener's content intent working after the
 * update.
 */
class MainActivity : ComponentActivity() {

    private val host: ProfileHost by viewModels()
    private val viewModel: AppViewModel get() = host.model

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme)
        super.onCreate(savedInstanceState)
        // Default edge-to-edge: system bars stay transparent, scrims follow the theme.
        enableEdgeToEdge()
        // A reminder opens its own profile, but only when it was just tapped.
        if (savedInstanceState == null) openProfile(intent)
        setContent {
            val model = host.model
            key(model.profileId) { DompetJatahApp(model) }
        }
        holdSplash()
        handleIntent(intent)
    }

    /**
     * Keeps the splash until the saved data is read, so no "Memuat" flashes in
     * between, but never longer than [SPLASH_LIMIT]: a slow read shows its own screen.
     */
    private fun holdSplash() {
        val content = findViewById<android.view.View>(android.R.id.content)
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = viewModel.ui.value.ready || SystemClock.uptimeMillis() - started > SPLASH_LIMIT
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { splash ->
                // The system runs this at zero length when animations are turned off.
                splash.animate().alpha(0f).setDuration(SPLASH_FADE).withEndAction(splash::remove).start()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openProfile(intent)
        handleIntent(intent)
    }

    private fun openProfile(intent: Intent) {
        // Reopening from the recent apps repeats an old intent.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 || !intent.hasExtra(Profiles.EXTRA)) return
        host.open(intent.getIntExtra(Profiles.EXTRA, Profiles.FIRST))
    }

    /** `dompetjatah://inbox` opens the Konfirmasi page, exactly like the web build. */
    private fun handleIntent(intent: Intent?) {
        // The widget's + button opens "Catat transaksi" straight away.
        if (intent?.action == WalletWidget.ACTION_ADD) {
            viewModel.openExpense()
            return
        }
        val data = intent?.data ?: return
        if (data.scheme != "dompetjatah" || data.host != "inbox") return
        viewModel.setView(View.Inbox)
    }

    private companion object {
        const val SPLASH_LIMIT = 2500L
        const val SPLASH_FADE = 220L
    }
}
