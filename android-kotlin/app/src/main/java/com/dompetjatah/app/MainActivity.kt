package com.dompetjatah.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import com.dompetjatah.app.ui.AppViewModel
import com.dompetjatah.app.ui.DompetJatahApp
import com.dompetjatah.app.ui.View

/**
 * The single activity, same class name as the Capacitor build.
 *
 * Nothing else lives here: the document, the migration and every screen are in
 * Compose. Keeping the class name keeps the launcher shortcut, the notification
 * deep link and the notification-listener's content intent working after the
 * update.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent { DompetJatahApp(viewModel) }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** `dompetjatah://inbox` opens the Konfirmasi page, exactly like the web build. */
    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "dompetjatah" || data.host != "inbox") return
        viewModel.setView(View.Inbox)
    }
}
