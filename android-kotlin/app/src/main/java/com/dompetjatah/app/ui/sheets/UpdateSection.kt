package com.dompetjatah.app.ui.sheets

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.update.UpdateState
import com.dompetjatah.app.update.UpdateStatus
import com.dompetjatah.app.update.Updater
import java.util.Date

fun updateStatusText(state: UpdateState): String = when (state.status) {
    UpdateStatus.Idle -> "Pembaruan diperiksa otomatis saat aplikasi dibuka."
    UpdateStatus.Disabled -> "Pembaruan otomatis hanya aktif di APK rilis."
    UpdateStatus.Checking -> "Memeriksa pembaruan..."
    UpdateStatus.Downloading -> "Mengunduh versi ${state.version}: ${state.percent}%"
    UpdateStatus.Ready -> "Versi ${state.version} siap dipasang."
    UpdateStatus.Installing -> "Memasang versi ${state.version}. Aplikasi akan tertutup."
    UpdateStatus.UpToDate -> "Aplikasi sudah versi terbaru."
    UpdateStatus.NotPublished -> "Belum ada pembaruan otomatis di GitHub."
    UpdateStatus.Error -> state.error.orEmpty()
}

/** "Pembaruan aplikasi" in Atur: installed version, what the updater is doing, and its one button. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val state by Updater.state.collectAsStateWithLifecycle()
    SheetSection("Pembaruan aplikasi") {
        Row {
            Text("Versi saat ini", Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
            Text(BuildConfig.VERSION_NAME, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.ink)
        }
        Spacer(Modifier.height(Spacing.s2))
        Text(
            updateStatusText(state),
            // Not while downloading: a screen reader would read out every percent.
            modifier = if (state.status == UpdateStatus.Downloading) Modifier
            else Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = AppTheme.typography.foot,
            color = if (state.status == UpdateStatus.Error) colors.red else colors.text2,
        )
        if (state.status == UpdateStatus.Downloading) {
            Spacer(Modifier.height(Spacing.s2))
            LinearProgressIndicator(
                progress = { state.percent / 100f },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Progres unduhan" },
                color = colors.green,
                trackColor = colors.surface3,
            )
        }
        Spacer(Modifier.height(Spacing.s2))
        if (state.status == UpdateStatus.Ready) {
            PrimaryButton("Pasang pembaruan", { Updater.install(context) })
        } else {
            SettingsActionButton(
                "Cek pembaruan",
                { Updater.check(context) },
                Modifier.fillMaxWidth(),
                enabled = !state.busy && state.status != UpdateStatus.Disabled,
            )
        }
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            if (state.checkedAt == 0L) "Diunduh dari GitHub. Catatanmu tidak berubah."
            else "Terakhir diperiksa ${DateFormat.getTimeFormat(context).format(Date(state.checkedAt))}. " +
                "Diunduh dari GitHub. Catatanmu tidak berubah.",
        )
    }
}

/** On Beranda once an update is downloaded; "Nanti" hides it for that version. */
@Composable
fun UpdateBanner(onInstall: () -> Unit) {
    val state by Updater.state.collectAsStateWithLifecycle()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    if (state.status != UpdateStatus.Ready || dismissed == state.version) return
    Card(Modifier.padding(bottom = Spacing.s4)) {
        Text(
            "Versi ${state.version} siap dipasang",
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            "Aplikasi tertutup sebentar saat dipasang. Catatanmu tidak berubah.",
            style = AppTheme.typography.foot,
            color = AppTheme.colors.text2,
        )
        Spacer(Modifier.height(Spacing.s3))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            OutlineButton("Nanti", { dismissed = state.version }, Modifier.weight(1f))
            PrimaryButton("Pasang", onInstall, Modifier.weight(1f))
        }
    }
}
