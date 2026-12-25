package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.native.BugReport
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

/** Writes the report here, sends it from GitHub's own page. Says beforehand what goes along. */
@Composable
fun BugReportSheet(device: BugReport.Device, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    val colors = AppTheme.colors
    var text by rememberSaveable { mutableStateOf("") }
    SheetScaffold(t("Laporkan masalah"), onDismiss = onDismiss) {
        FieldLabel(t("Apa yang terjadi?"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(
            text,
            { text = it },
            modifier = Modifier.heightIn(min = 120.dp),
            placeholder = t("Contoh: saldo tidak berubah setelah aku mengubah pengeluaran di Laporan."),
            singleLine = false,
            maxLength = BugReport.MAX_LENGTH,
            label = t("Apa yang terjadi?"),
        )
        Spacer(Modifier.height(Spacing.s3))
        Text(
            t("GitHub terbuka dengan laporan yang sudah terisi, lalu kamu kirim dari sana. Perlu akun GitHub."),
            style = AppTheme.typography.sub,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s2))
        SheetNote(
            t("Laporan bisa dibaca siapa saja, jadi jangan tulis data pribadi. Yang ikut terkirim: versi aplikasi ") +
                t("{0}, Android {1}, dan {2}. Dompet dan transaksimu tidak ikut.", device.appVersion, device.android, device.phone),
        )
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(t("Kembali"), onDismiss, Modifier.weight(1f))
            PrimaryButton(t("Buka GitHub"), { onSend(text) }, Modifier.weight(1f), enabled = text.isNotBlank())
        }
    }
}
