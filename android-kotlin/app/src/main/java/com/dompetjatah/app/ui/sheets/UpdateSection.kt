package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.update.UpdateState
import com.dompetjatah.app.update.UpdateStatus
import com.dompetjatah.app.update.Updater
import com.dompetjatah.app.update.isBetaVersion
import com.dompetjatah.app.update.versionLabel
import java.util.Date

fun updateStatusText(state: UpdateState, installed: String = BuildConfig.VERSION_NAME): String = when (state.status) {
    UpdateStatus.Idle -> t("Pembaruan diperiksa otomatis saat aplikasi dibuka.")
    UpdateStatus.Disabled -> t("Pembaruan otomatis hanya aktif di APK rilis.")
    UpdateStatus.Checking -> t("Memeriksa pembaruan…")
    UpdateStatus.Downloading -> t("Mengunduh versi {0}: {1}%", versionLabel(state.version), state.percent)
    UpdateStatus.Ready -> t("Versi {0} siap dipasang.", versionLabel(state.version))
    UpdateStatus.Installing -> t("Memasang versi {0}. Aplikasi akan tertutup.", versionLabel(state.version))
    UpdateStatus.UpToDate ->
        if (isBetaVersion(installed) && !state.beta) t("Versi beta tetap terpasang sampai versi stabil yang lebih baru terbit.")
        else t("Aplikasi sudah versi terbaru.")
    UpdateStatus.NotPublished -> t("Belum ada pembaruan otomatis di GitHub.")
    UpdateStatus.Error -> state.error.orEmpty()
}

@Composable
private fun DownloadBar(percent: Int) {
    LinearProgressIndicator(
        progress = { percent / 100f },
        modifier = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = t("Kemajuan unduhan") },
        color = AppTheme.colors.green,
        trackColor = AppTheme.colors.surface3,
    )
}

/** "Pembaruan aplikasi" in Pengaturan: installed version, what the updater is doing, and its one button. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val state by Updater.state.collectAsStateWithLifecycle()
    SheetSection(t("Pembaruan aplikasi")) {
        Row {
            Text(t("Versi saat ini"), Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
            Text(versionLabel(BuildConfig.VERSION_NAME), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.ink)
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
            DownloadBar(state.percent)
        }
        Spacer(Modifier.height(Spacing.s2))
        if (state.status == UpdateStatus.Ready) {
            PrimaryButton(t("Pasang pembaruan"), { Updater.install(context) })
        } else {
            SettingsActionButton(
                t("Cek pembaruan"),
                { Updater.check(context) },
                Modifier.fillMaxWidth(),
                enabled = !state.busy && state.status != UpdateStatus.Disabled,
            )
        }
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            if (state.checkedAt == 0L) t("Diunduh dari GitHub. Catatanmu tidak berubah.")
            else t("Terakhir diperiksa {0}. ", DateFormat.getTimeFormat(context).format(Date(state.checkedAt))) +
                t("Diunduh dari GitHub. Catatanmu tidak berubah."),
        )
    }
}

/** The choice between stable and beta versions, and the way back for someone who left the beta. */
@Composable
fun BetaSection(onBeta: (Boolean) -> Unit, onOpenBackup: () -> Unit, onReleasePage: () -> Unit) {
    val state by Updater.state.collectAsStateWithLifecycle()
    BetaChoice(state, isBetaVersion(BuildConfig.VERSION_NAME), onBeta, onOpenBackup, onReleasePage)
}

@Composable
internal fun BetaChoice(
    state: UpdateState,
    betaInstalled: Boolean,
    onBeta: (Boolean) -> Unit,
    onOpenBackup: () -> Unit,
    onReleasePage: () -> Unit,
) {
    SheetSection(t("Versi beta")) {
        // Android is already replacing the app; the choice waits for the new version.
        SwitchRow(t("Ikut versi beta"), state.beta, { if (state.status != UpdateStatus.Installing) onBeta(!state.beta) })
        SheetNote(t("Fitur baru datang lebih dulu, tetapi bisa bermasalah. Berlaku untuk semua profil."))
        if (state.beta || !betaInstalled) return@SheetSection
        Spacer(Modifier.height(Spacing.s4))
        FieldLabel(t("Mau kembali ke versi stabil sekarang?"))
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(t("Android tidak bisa turun versi, jadi aplikasinya harus dipasang ulang. Menghapus aplikasi juga menghapus catatan di HP ini, jadi ikuti urutannya."))
        val steps = listOf(
            t("Simpan berkas cadangan. Kalau punya beberapa profil, ulangi di tiap profil."),
            t("Pastikan berkasnya ada di folder Download/Dompet DEN."),
            t("Hapus aplikasi ini, lalu pasang versi stabil dari halaman rilis."),
            t("Pulihkan dari berkas cadangan. PIN, ikon buatanmu, dan pilihan notifikasi dipantau diatur ulang sendiri."),
        )
        steps.forEachIndexed { index, step ->
            Row(Modifier.padding(top = Spacing.s2), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                Text("${index + 1}.", style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
                Text(step, Modifier.weight(1f), style = AppTheme.typography.foot, color = AppTheme.colors.text2)
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SettingsActionButton(t("Kelola cadangan"), onOpenBackup, Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.s2))
        SettingsActionButton(t("Buka halaman rilis"), onReleasePage, Modifier.fillMaxWidth())
    }
}

/** On Beranda while an update downloads and once it is ready; "Nanti" hides the ready one for that version. */
@Composable
fun UpdateBanner(onInstall: () -> Unit) {
    val state by Updater.state.collectAsStateWithLifecycle()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    if (state.status == UpdateStatus.Downloading) {
        Card(Modifier.padding(bottom = Spacing.s4)) {
            Text(updateStatusText(state), style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
            Spacer(Modifier.height(Spacing.s3))
            DownloadBar(state.percent)
            Spacer(Modifier.height(Spacing.s2))
            Text(t("Kamu bisa tetap memakai aplikasi."), style = AppTheme.typography.foot, color = AppTheme.colors.text2)
        }
        return
    }
    if (state.status != UpdateStatus.Ready || dismissed == state.version) return
    Card(Modifier.padding(bottom = Spacing.s4)) {
        Text(
            t("Versi {0} siap dipasang", versionLabel(state.version)),
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            t("Aplikasi tertutup sebentar saat dipasang. Catatanmu tidak berubah."),
            style = AppTheme.typography.foot,
            color = AppTheme.colors.text2,
        )
        Spacer(Modifier.height(Spacing.s3))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            OutlineButton(t("Nanti"), { dismissed = state.version }, Modifier.weight(1f))
            PrimaryButton(t("Pasang"), onInstall, Modifier.weight(1f))
        }
    }
}
