package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.screens.dueText
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp

/** Tambah / ubah tagihan. */
@Composable
fun BillFormSheet(
    ui: UiState,
    sheet: Sheet.BillForm,
    onDismiss: () -> Unit,
    onRequestNotifications: () -> Unit,
    onSave: (Bill) -> String?,
    onDelete: (Bill) -> Unit,
) {
    val editing = sheet.editingId?.let { id -> ui.state.bills.firstOrNull { it.id == id } }
    var name by rememberSaveable(sheet) { mutableStateOf(editing?.name ?: "") }
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: 0L)) }
    var dueDate by rememberSaveable(sheet) { mutableStateOf(editing?.dueDate ?: sheet.date) }
    var monthly by rememberSaveable(sheet) { mutableStateOf(editing?.monthly ?: true) }
    var times by rememberSaveable(sheet) { mutableStateOf(editing?.times?.takeIf { it > 0 }?.toString() ?: "") }
    var walletId by rememberSaveable(sheet) { mutableStateOf(editing?.walletId ?: "") }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    SheetScaffold(title = if (editing != null) t("Ubah tagihan") else t("Tambah tagihan"), onDismiss = onDismiss) {
        FieldLabel(t("Nama tagihan"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it; error = "" }, placeholder = t("Contoh: cicilan motor"), maxLength = 40, label = t("Nama tagihan"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Nominal sekali bayar"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "350.000", label = t("Nominal sekali bayar"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Dibayar dari"), optional = t("(opsional)"))
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = walletId,
            options = listOf(SelectOption("", t("Belum ditentukan"))) + ui.wallets.map { SelectOption(it.id, it.name) },
            onSelect = { walletId = it },
            ariaLabel = t("Dibayar dari"),
        )
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(t("Kalau dompetnya diisi, tagihan bulan ini yang belum lunas ikut dihitung di perkiraan sisa hari."))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Berulang"))
        Spacer(Modifier.height(Spacing.s1))
        SegmentedChoice(
            options = listOf(SelectOption("monthly", t("Tiap bulan")), SelectOption("once", t("Sekali saja"))),
            selected = if (monthly) "monthly" else "once",
            onSelect = { monthly = it == "monthly" },
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(if (monthly) t("Jatuh tempo pertama") else t("Jatuh tempo"))
        Spacer(Modifier.height(Spacing.s1))
        DateField(dueDate, { dueDate = it }, label = t("Jatuh tempo"))
        if (monthly) {
            Spacer(Modifier.height(Spacing.s3))
            FieldLabel(t("Berapa kali bayar"), optional = t("(kosongkan jika terus berjalan)"))
            Spacer(Modifier.height(Spacing.s1))
            AppTextField(
                times,
                { times = it.filter(Char::isDigit); error = "" },
                placeholder = "12",
                keyboardType = KeyboardType.Number,
                maxLength = 3,
                label = t("Berapa kali bayar, kosongkan jika terus berjalan"),
            )
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Cicilan sudah berjalan? Isi tanggal bayar berikutnya dan sisa kalinya."))
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetNote(t("Pengingat datang sehari sebelum, pada harinya, dan sehari sesudah jatuh tempo, sekitar jam 09.00."))
        if (!ui.notificationPermission) {
            Spacer(Modifier.height(Spacing.s2))
            OutlineButton(t("Izinkan notifikasi"), onRequestNotifications)
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))

        SheetActions {
            if (editing != null) {
                DangerButton(
                    t("Hapus"),
                    onClick = { onDelete(editing) },
                    modifier = Modifier.weight(1f),
                    leading = { Icon(AppIcon.Trash, size = 17.dp, color = AppTheme.colors.red) },
                )
            }
            PrimaryButton(t("Simpan"), modifier = Modifier.weight(1f), onClick = {
                val bill = (editing ?: Bill(newId(), "", 0L, dueDate, monthly)).copy(
                    name = name.trim(),
                    amount = Money.parseInput(amount),
                    dueDate = dueDate,
                    monthly = monthly,
                    times = if (monthly) times.toIntOrNull() ?: 0 else 0,
                    walletId = walletId.ifEmpty { null },
                )
                error = onSave(bill) ?: ""
            })
        }
    }
}

/** One due date of one bill: pay it, take the mark back, or change the bill. */
@Composable
fun BillDetailSheet(
    ui: UiState,
    sheet: Sheet.BillDetail,
    onDismiss: () -> Unit,
    onPay: (Bill) -> Unit,
    onMark: (paid: Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val colors = AppTheme.colors
    val bill = ui.state.bills.firstOrNull { it.id == sheet.id } ?: return
    val paid = bill.isPaid(sheet.due)
    SheetScaffold(title = bill.name, onDismiss = onDismiss, centered = true) {
        Text(
            Money.rupiah(bill.amount),
            style = AppTheme.typography.body.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(listOfNotNull(dueText(bill, sheet.due, ui.todayKey), bill.progress(sheet.due)).joinToString(" \u00B7 "))
        Spacer(Modifier.height(Spacing.s4))
        if (paid) {
            OutlineButton(t("Batalkan tanda lunas"), { onMark(false) })
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Pengeluaran yang sudah tercatat tidak ikut terhapus."))
        } else {
            PrimaryButton(t("Bayar dan catat pengeluaran"), { onPay(bill) })
            Spacer(Modifier.height(Spacing.s2))
            OutlineButton(t("Tandai lunas saja"), { onMark(true) })
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Pilih tandai saja kalau pembayarannya sudah tercatat, misalnya lewat Konfirmasi."))
        }
        Spacer(Modifier.height(Spacing.s3))
        OutlineButton(t("Ubah tagihan"), onEdit)
    }
}
