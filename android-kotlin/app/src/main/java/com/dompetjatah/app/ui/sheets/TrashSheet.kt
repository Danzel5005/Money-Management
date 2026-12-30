package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TRASH_DAYS
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.entryTitle
import com.dompetjatah.app.ui.components.walletLabel
import com.dompetjatah.app.ui.theme.Spacing

/** Tempat sampah: what was deleted in the last 30 days, newest first. */
@Composable
fun TrashSheet(ui: UiState, onDismiss: () -> Unit, onRestore: (String) -> Unit, onDelete: (String?) -> Unit) {
    SheetScaffold(t("Tempat sampah"), onDismiss = onDismiss) {
        SheetNote(t("Transaksi yang dihapus tersimpan {0} hari, lalu hilang permanen.", TRASH_DAYS))
        val items = ui.state.trash.asReversed()
        if (items.isEmpty()) {
            EmptyInline(AppIcon.Trash, t("Tempat sampah kosong"), t("Transaksi yang kamu hapus akan tampil di sini."))
            return@SheetScaffold
        }
        Spacer(Modifier.height(Spacing.s3))
        items.forEachIndexed { index, item ->
            if (index > 0) Hairline()
            val title = "${entryTitle(item.main)} ${Money.rupiah(item.main.amount)}"
            ManageRow(
                title = title,
                detail = listOfNotNull(
                    listOfNotNull(
                        Dates.parseKey(item.main.date)?.let { Dates.short(it) },
                        walletLabel(item.main, ui.wallets),
                        item.main.note?.takeIf { it.isNotBlank() },
                    ).joinToString(" \u00B7 "),
                    t("Hilang permanen dalam {0} hari", item.daysLeft(ui.todayKey)),
                ).joinToString("\n"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                SettingsActionButton(t("Pulihkan"), { onRestore(item.id) }, Modifier.weight(1f).semantics { contentDescription = t("Pulihkan {0}", title) })
                SettingsActionButton(t("Hapus permanen"), { onDelete(item.id) }, Modifier.weight(1f).semantics { contentDescription = t("Hapus permanen {0}", title) })
            }
            Spacer(Modifier.height(Spacing.s3))
        }
        OutlineButton(t("Kosongkan tempat sampah"), { onDelete(null) })
    }
}

/** Cocokkan saldo: the real balance goes in, the difference becomes an adjustment. */
@Composable
fun ReconcileSheet(ui: UiState, sheet: Sheet.Reconcile, onDismiss: () -> Unit, onSubmit: (Long) -> Unit) {
    val wallet = ui.wallets.firstOrNull { it.id == sheet.walletId } ?: return
    val balance = getWalletBalance(wallet, ui.expenses)
    var actual by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(maxOf(balance, 0L))) }
    val difference = Money.parseInput(actual) - balance
    SheetScaffold(t("Cocokkan saldo {0}", wallet.name), onDismiss = onDismiss, centered = true) {
        SheetNote(t("Saldo di aplikasi {0}. Isi saldo yang sebenarnya, misalnya yang tampil di aplikasi bank.", Money.rupiah(balance)))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Saldo sebenarnya"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(actual, { actual = Money.formatInput(it) }, placeholder = "0", large = true, label = t("Saldo sebenarnya"))
        Spacer(Modifier.height(Spacing.s2))
        SheetNote(
            when {
                difference == 0L -> t("Saldonya sudah sama.")
                difference > 0 -> t("Lebih {0} dari catatan.", Money.rupiah(difference))
                else -> t("Kurang {0} dari catatan.", Money.rupiah(-difference))
            },
        )
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(t("Batal"), onDismiss, Modifier.weight(1f))
            PrimaryButton(t("Cocokkan"), { onSubmit(difference) }, Modifier.weight(1f), enabled = difference != 0L)
        }
    }
}
