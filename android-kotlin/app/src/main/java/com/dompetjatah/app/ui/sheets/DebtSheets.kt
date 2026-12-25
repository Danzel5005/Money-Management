package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Debt
import com.dompetjatah.app.domain.DebtPayment
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.screens.dueText
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

@Composable
fun DebtsSheet(ui: UiState, onDismiss: () -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val colors = AppTheme.colors
    SheetScaffold(t("Utang-piutang"), onDismiss = onDismiss) {
        val debts = ui.state.debts
        if (debts.isEmpty()) {
            EmptyInline(AppIcon.Swap, t("Belum ada utang-piutang"), t("Catat uang yang kamu pinjam atau pinjamkan supaya sisanya selalu jelas."))
        } else {
            SheetNote(t("Tidak masuk Laporan dan tidak memotong jatah harian."))
            Spacer(Modifier.height(Spacing.s3))
        }
        for ((owed, title) in listOf(true to t("Kamu berutang"), false to t("Dipinjam orang"))) {
            // Settled ones sink to the end.
            val group = debts.filter { it.owed == owed }.sortedBy { it.left <= 0 }
            if (group.isEmpty()) continue
            SheetSection("$title ${Money.rupiah(group.sumOf { it.left })}") {
                group.forEachIndexed { index, debt ->
                    if (index > 0) Hairline()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .pressClickable(onClick = { onOpen(debt.id) })
                            .padding(vertical = Spacing.s2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(debt.name, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = colors.ink)
                            Text(debtStatus(debt, ui.todayKey), style = AppTheme.typography.foot, color = colors.text3)
                        }
                        Text(
                            Money.rupiah(debt.left),
                            style = AppTheme.typography.sub.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton(t("Catat utang-piutang"), onAdd)
    }
}

private fun debtStatus(debt: Debt, today: String): String {
    if (debt.left <= 0) return t("Lunas")
    val bill = debt.asBill() ?: return t("dari {0}", Money.rupiah(debt.amount))
    val due = bill.shownDue()
    return listOfNotNull(dueText(bill, due, today), bill.progress(due)).joinToString(" \u00B7 ")
}

@Composable
fun DebtDetailSheet(
    ui: UiState,
    sheet: Sheet.DebtDetail,
    onDismiss: () -> Unit,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (Debt) -> Unit,
    onRemovePayment: (Debt, DebtPayment) -> Unit,
) {
    val colors = AppTheme.colors
    val debt = ui.state.debts.firstOrNull { it.id == sheet.id } ?: return
    fun walletOf(id: String) = ui.expenses.firstOrNull { it.id == id }?.walletId?.let { wallet -> ui.wallets.firstOrNull { it.id == wallet }?.name }
        ?: t("Tanpa dompet")
    SheetScaffold(if (debt.owed) t("Utang ke {0}", debt.name) else t("Piutang {0}", debt.name), onDismiss = onDismiss) {
        Text(
            if (debt.left > 0) t("Sisa {0}", Money.rupiah(debt.left)) else t("Lunas"),
            style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (debt.left > 0) colors.ink else colors.green,
        )
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            listOf(
                t("Awalnya {0}", Money.rupiah(debt.amount)),
                Dates.parseKey(debt.date)?.let { Dates.short(it) } ?: debt.date,
                walletOf(debt.id),
            ).joinToString(" \u00B7 "),
        )
        if (debt.left > 0 && debt.dueDate != null) SheetNote(debtStatus(debt, ui.todayKey))
        if (debt.left > 0) {
            Spacer(Modifier.height(Spacing.s4))
            PrimaryButton(if (debt.owed) t("Catat pembayaran") else t("Catat pengembalian"), onPay)
        }
        if (debt.payments.isNotEmpty()) {
            SheetSection(if (debt.owed) t("Pembayaran") else t("Pengembalian")) {
                debt.payments.sortedByDescending { it.date }.forEachIndexed { index, payment ->
                    if (index > 0) Hairline()
                    val day = Dates.parseKey(payment.date)?.let { Dates.short(it) } ?: payment.date
                    ManageRow(Money.rupiah(payment.amount), "$day \u00B7 ${walletOf(payment.id)}") {
                        RowIconButton(AppIcon.Trash, t("Hapus pembayaran {0}", Money.rupiah(payment.amount))) { onRemovePayment(debt, payment) }
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            DangerButton(t("Hapus"), { onDelete(debt) }, Modifier.weight(1f))
            OutlineButton(t("Ubah"), onEdit, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WalletChoice(ui: UiState, walletId: String, onSelect: (String) -> Unit) {
    FieldLabel(t("Dompet"), optional = t("(opsional)"))
    Spacer(Modifier.height(Spacing.s1))
    SelectField(
        value = walletId,
        options = listOf(SelectOption("", t("Tanpa dompet"))) + ui.wallets.map { SelectOption(it.id, it.name) },
        onSelect = onSelect,
        ariaLabel = t("Pilih dompet"),
    )
}

@Composable
fun DebtFormSheet(ui: UiState, sheet: Sheet.DebtForm, onDismiss: () -> Unit, onSave: (Debt, walletId: String?) -> String?) {
    val editing = sheet.editingId?.let { id -> ui.state.debts.firstOrNull { it.id == id } }
    var owed by rememberSaveable(sheet) { mutableStateOf(editing?.owed ?: true) }
    var name by rememberSaveable(sheet) { mutableStateOf(editing?.name ?: "") }
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: 0L)) }
    var date by rememberSaveable(sheet) { mutableStateOf(editing?.date ?: ui.todayKey) }
    var walletId by rememberSaveable(sheet) { mutableStateOf(ui.expenses.firstOrNull { it.id == sheet.editingId }?.walletId ?: "") }
    // An existing debt keeps the way it was made with.
    val instalments = if (editing != null) editing.times > 0 else ui.debtInstalments
    var times by rememberSaveable(sheet) { mutableStateOf(editing?.times?.takeIf { it > 0 }?.toString() ?: "") }
    var due by rememberSaveable(sheet) {
        mutableStateOf(editing?.dueDate ?: if (instalments) Dates.key(Dates.addMonthsClamped(Dates.now(), 1)) else "")
    }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    SheetScaffold(if (editing != null) t("Ubah utang-piutang") else t("Catat utang-piutang"), onDismiss = onDismiss) {
        if (editing == null) {
            SegmentedChoice(
                options = listOf(SelectOption("owe", t("Aku berutang")), SelectOption("lend", t("Aku meminjamkan"))),
                selected = if (owed) "owe" else "lend",
                onSelect = { owed = it == "owe"; error = "" },
            )
            Spacer(Modifier.height(Spacing.s3))
        }
        FieldLabel(if (owed) t("Berutang ke siapa") else t("Dipinjam siapa"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it; error = "" }, placeholder = t("Contoh: Budi"), maxLength = 40, label = t("Nama orang"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Nominal"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "500.000", large = true, label = t("Nominal"))
        Spacer(Modifier.height(Spacing.s3))

        WalletChoice(ui, walletId) { walletId = it; error = "" }
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            when {
                walletId.isEmpty() -> t("Saldo dompet tidak berubah.")
                owed -> t("Uangnya masuk ke saldo dompet ini.")
                else -> t("Uangnya keluar dari saldo dompet ini.")
            },
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Tanggal"))
        Spacer(Modifier.height(Spacing.s1))
        DateField(date, { date = it; error = "" }, label = t("Tanggal utang"), max = ui.todayKey)
        Spacer(Modifier.height(Spacing.s3))

        if (instalments) {
            FieldLabel(t("Dicicil berapa bulan"))
            Spacer(Modifier.height(Spacing.s1))
            AppTextField(times, { times = it.filter(Char::isDigit); error = "" }, placeholder = "12", keyboardType = KeyboardType.Number, maxLength = 3, label = t("Dicicil berapa bulan"))
            val count = times.toIntOrNull() ?: 0
            val total = Money.parseInput(amount)
            if (count > 0 && total >= count) {
                Spacer(Modifier.height(Spacing.s1))
                SheetNote(t("Sekitar {0} per bulan.", Money.rupiah(total / count)))
            }
            Spacer(Modifier.height(Spacing.s3))
            FieldLabel(t("Cicilan pertama"))
            Spacer(Modifier.height(Spacing.s1))
            DateField(due, { due = it; error = "" }, label = t("Cicilan pertama"), min = date)
        } else {
            SwitchRow(t("Pakai jatuh tempo"), due.isNotEmpty(), {
                due = if (due.isEmpty()) Dates.key(Dates.addMonthsClamped(Dates.now(), 1)) else ""
            })
            if (due.isNotEmpty()) DateField(due, { due = it; error = "" }, label = t("Jatuh tempo"), min = date)
        }
        if (due.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Pengingat datang sehari sebelum, pada harinya, dan sehari sesudah jatuh tempo, sekitar jam 09.00."))
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton(t("Simpan"), {
            val count = times.toIntOrNull() ?: 0
            error = if (instalments && count == 0) {
                t("Jumlah cicilan tidak valid.")
            } else {
                val debt = (editing ?: Debt(newId(), "", owed, 0L, date)).copy(
                    name = name.trim(),
                    owed = owed,
                    amount = Money.parseInput(amount),
                    date = date,
                    dueDate = due.ifEmpty { null },
                    times = if (instalments) count else 0,
                )
                onSave(debt, walletId.ifEmpty { null }).orEmpty()
            }
        })
    }
}

@Composable
fun DebtPaymentSheet(ui: UiState, sheet: Sheet.DebtPay, onDismiss: () -> Unit, onSave: (Debt, DebtPayment, walletId: String?) -> String?) {
    val debt = ui.state.debts.firstOrNull { it.id == sheet.id } ?: return
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(debt.nextAmount)) }
    var walletId by rememberSaveable(sheet) { mutableStateOf(ui.expenses.firstOrNull { it.id == debt.id }?.walletId ?: "") }
    var date by rememberSaveable(sheet) { mutableStateOf(ui.todayKey) }
    var error by rememberSaveable(sheet) { mutableStateOf("") }
    SheetScaffold(if (debt.owed) t("Catat pembayaran") else t("Catat pengembalian"), onDismiss = onDismiss) {
        SheetNote(t("Sisa {0}", Money.rupiah(debt.left)))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Nominal"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "200.000", large = true, label = t("Nominal"))
        Spacer(Modifier.height(Spacing.s3))
        WalletChoice(ui, walletId) { walletId = it; error = "" }
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            when {
                walletId.isEmpty() -> t("Saldo dompet tidak berubah.")
                debt.owed -> t("Uangnya keluar dari saldo dompet ini.")
                else -> t("Uangnya masuk ke saldo dompet ini.")
            },
        )
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Tanggal"))
        Spacer(Modifier.height(Spacing.s1))
        DateField(date, { date = it }, label = t("Tanggal pembayaran"), min = debt.date, max = ui.todayKey)
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton(t("Simpan"), {
            error = onSave(debt, DebtPayment(newId(), Money.parseInput(amount), date), walletId.ifEmpty { null }).orEmpty()
        })
    }
}
