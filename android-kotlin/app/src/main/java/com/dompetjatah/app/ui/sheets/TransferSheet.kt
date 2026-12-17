package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.getTransferBalances
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.transferValidation
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import java.util.Calendar
import com.dompetjatah.app.ui.components.pressClickable

/**
 * Transfer antar dompet, ported from `renderTransferModal`.
 *
 * Two wallet cards with live balances, quick amounts, a collapsible admin fee,
 * the themed date picker, and a preview of "sebelum → sesudah". The submit
 * button is disabled exactly when the balances would go negative.
 */
@Composable
fun TransferSheet(
    ui: UiState,
    sheet: Sheet.Transfer,
    onDismiss: () -> Unit,
    onSubmit: (from: String, to: String, amount: Long, fee: Long, date: String, note: String) -> String?,
    onDelete: (String) -> Unit,
    onAddWallet: () -> Unit,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val editing = sheet.editingId?.let { id -> state.expenses.firstOrNull { it.id == id && it.type == "transfer" } }

    if (state.wallets.size < 2) {
        SheetScaffold("Tambah dompet kedua", "TRANSFER", onDismiss = onDismiss) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(colors.greenPale),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcon.Wallet, size = 24.dp, color = colors.green)
                }
                Spacer(Modifier.height(Spacing.s2))
                Text("Butuh dua dompet", style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold, color = colors.ink)
                Spacer(Modifier.height(Spacing.s1))
                Text(
                    "Tambah dompet kedua untuk mulai melakukan transfer.",
                    style = AppTheme.typography.foot,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(Spacing.s3))
                PrimaryButton("Tambah dompet kedua", onAddWallet)
            }
        }
        return
    }

    var fromId by remember(sheet) { mutableStateOf(editing?.fromWalletId ?: state.wallets[0].id) }
    var toId by remember(sheet) {
        mutableStateOf(editing?.toWalletId ?: state.wallets.firstOrNull { it.id != state.wallets[0].id }?.id ?: "")
    }
    var amount by remember(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: 0L)) }
    var fee by remember(sheet) { mutableStateOf(Money.formatInput(editing?.fee ?: 0L)) }
    var date by remember(sheet) { mutableStateOf(editing?.date ?: Dates.key(Dates.now())) }
    var note by remember(sheet) { mutableStateOf(editing?.note ?: "") }
    var feeOpen by remember(sheet) { mutableStateOf((editing?.fee ?: 0L) > 0) }
    var dateOpen by remember(sheet) { mutableStateOf(false) }
    var error by remember(sheet) { mutableStateOf("") }

    val effectEntries = state.expenses.filter { it.id != sheet.editingId && it.linkedTransferId != sheet.editingId }
    val parsedAmount = Money.parseInput(amount)
    val parsedFee = Money.parseInput(fee)
    val balances = getTransferBalances(state.wallets, effectEntries, fromId, toId, parsedAmount, parsedFee)
    val validation = transferValidation(fromId, toId, parsedAmount, parsedFee)
    val from = state.wallets.firstOrNull { it.id == fromId }
    val to = state.wallets.firstOrNull { it.id == toId }
    val balanceError = if (parsedAmount > 0 && !balances.sufficient) {
        "Saldo ${from?.name ?: "dompet asal"} tidak cukup untuk nominal dan biaya admin."
    } else {
        ""
    }

    SheetScaffold(
        title = if (editing != null) "Edit transfer" else "Transfer antar dompet",
        eyebrow = "TRANSFER",
        onDismiss = onDismiss,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WalletCard("DARI", fromId, state.wallets.filter { it.id != toId }, balances.fromBalance, Modifier.weight(1f)) {
                fromId = it
                if (it == toId) toId = state.wallets.first { wallet -> wallet.id != it }.id
            }
            Spacer(Modifier.size(Spacing.s2))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.field)
                    .border(1.dp, colors.line, CircleShape)
                    .clickable {
                        val swap = fromId
                        fromId = toId
                        toId = swap
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Swap, size = 19.dp, color = colors.blue)
            }
            Spacer(Modifier.size(Spacing.s2))
            WalletCard("KE", toId, state.wallets.filter { it.id != fromId }, balances.toBalance, Modifier.weight(1f)) {
                toId = it
                if (it == fromId) fromId = state.wallets.first { wallet -> wallet.id != it }.id
            }
        }
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel("Nominal")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(
            value = amount,
            onValueChange = { amount = Money.formatInput(it) },
            placeholder = "1.500.000",
            large = true,
        )
        Spacer(Modifier.height(Spacing.s2))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
            QuickButton("+10rb", Modifier.weight(1f)) {
                amount = Money.formatInput(parsedAmount + 10_000)
            }
            QuickButton("+50rb", Modifier.weight(1f)) {
                amount = Money.formatInput(parsedAmount + 50_000)
            }
            QuickButton("+100rb", Modifier.weight(1f)) {
                amount = Money.formatInput(parsedAmount + 100_000)
            }
            QuickButton("Semua saldo", Modifier.weight(1f)) {
                val wallet = state.wallets.firstOrNull { it.id == fromId }
                if (wallet != null) amount = Money.formatInput(getWalletBalance(wallet, effectEntries))
            }
        }
        Spacer(Modifier.height(Spacing.s3))

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { feeOpen = !feeOpen },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Biaya admin", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.text2)
            Text(
                Money.rupiah(parsedFee),
                style = AppTheme.typography.sub.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
        }
        if (feeOpen) {
            MoneyField(value = fee, onValueChange = { fee = Money.formatInput(it) }, placeholder = "0")
            Spacer(Modifier.height(Spacing.s1))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
                for (preset in listOf(0L, 1_000L, 2_500L)) {
                    QuickButton("Rp${Money.group(preset)}", Modifier.weight(1f)) {
                        fee = Money.formatInput(preset)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.s2))
        }

        FieldLabel("Tanggal")
        Spacer(Modifier.height(Spacing.s1))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(Radius.small))
                .background(colors.field)
                .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.small))
                .clickable { dateOpen = !dateOpen }
                .padding(horizontal = Spacing.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcon.Calendar, size = 17.dp, color = colors.text3)
            Spacer(Modifier.size(Spacing.s2))
            Text(
                Dates.parseKey(date)?.let { Dates.long(it) } ?: date,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.body,
                color = colors.ink,
            )
            Icon(AppIcon.Chevron, size = 16.dp, color = colors.text3)
        }
        if (dateOpen) {
            Spacer(Modifier.height(Spacing.s2))
            TransferDatePicker(date) {
                date = it
                dateOpen = false
            }
        }
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel("Catatan", optional = "(opsional)")
        Spacer(Modifier.height(Spacing.s1))
        com.dompetjatah.app.ui.components.AppTextField(note, { note = it }, placeholder = "Contoh: isi e-wallet", maxLength = 80)
        Spacer(Modifier.height(Spacing.s3))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.tintBlue)
                .padding(Spacing.s3),
        ) {
            Column {
                Text(
                    "Saldo sebelum \u2192 sesudah transfer",
                    style = AppTheme.typography.foot,
                    color = colors.muted,
                )
                Spacer(Modifier.height(Spacing.s1))
                Text(
                    "${from?.name ?: "Dompet asal"}: ${Money.rupiah(balances.fromBalance)} \u2192 ${Money.rupiah(balances.fromAfter)}",
                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Text(
                    "${to?.name ?: "Dompet tujuan"}: ${Money.rupiah(balances.toBalance)} \u2192 ${Money.rupiah(balances.toAfter)}",
                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error.ifEmpty { if (validation.isNotEmpty() && parsedAmount > 0) validation else balanceError })
        Spacer(Modifier.height(Spacing.s3))

        SheetActions {
            if (editing != null) {
                DangerButton(
                    "Hapus",
                    onClick = { onDelete(editing.id) },
                    modifier = Modifier.weight(1f),
                    leading = { Icon(AppIcon.Trash, size = 17.dp, color = colors.red) },
                )
                Spacer(Modifier.size(Spacing.s2))
            }
            PrimaryButton(
                if (editing != null) "Simpan perubahan" else "Simpan transfer",
                modifier = Modifier.weight(1f),
                enabled = parsedAmount > 0 && validation.isEmpty() && balances.sufficient,
                onClick = {
                    val message = onSubmit(fromId, toId, parsedAmount, parsedFee, date, note)
                    if (message != null) error = message
                },
            )
        }
    }
}

@Composable
private fun WalletCard(
    label: String,
    walletId: String,
    options: List<com.dompetjatah.app.domain.Wallet>,
    balanceLabel: Long,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.group))
            .background(colors.tintSoft)
            .border(1.dp, colors.line, RoundedCornerShape(Radius.group))
            .padding(Spacing.s2),
    ) {
        Text(
            label,
            style = AppTheme.typography.foot,
            fontWeight = FontWeight.ExtraBold,
            color = colors.muted,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = walletId,
            options = options.map { SelectOption(it.id, it.name) },
            onSelect = onSelect,
            ariaLabel = if (label == "DARI") "Dompet asal" else "Dompet tujuan",
        )
        Spacer(Modifier.height(Spacing.s1))
        Text("Saldo saat ini", style = AppTheme.typography.foot, color = colors.text3)
        Text(
            Money.rupiah(balanceLabel),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            color = colors.ink,
        )
    }
}

@Composable
private fun QuickButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.small))
            .background(colors.field)
            .border(1.dp, colors.line, RoundedCornerShape(Radius.small))
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.typography.foot, color = colors.text2, maxLines = 1)
    }
}

/** The themed date picker: a month grid, no native `<input type="date">`. */
@Composable
private fun TransferDatePicker(selected: String, onChoose: (String) -> Unit) {
    val colors = AppTheme.colors
    val selectedCalendar = Dates.parseKey(selected) ?: Dates.now()
    var year by remember(selected) { mutableStateOf(selectedCalendar.get(Calendar.YEAR)) }
    var month by remember(selected) { mutableStateOf(selectedCalendar.get(Calendar.MONTH)) }
    val firstWeekday = Dates.weekdayIndex(Calendar.getInstance().apply { clear(); set(year, month, 1) })
    val days = Dates.daysInMonth(year, month)
    val prefix = String.format(java.util.Locale.US, "%04d-%02d", year, month + 1)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(Radius.control))
            .padding(Spacing.s2),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(Radius.control))
                    .clickable { if (month == 0) { month = 11; year -= 1 } else month -= 1 },
                contentAlignment = Alignment.Center,
            ) { Icon(AppIcon.Left, size = 17.dp, color = colors.text2) }
            Text(
                Dates.monthLabel(Calendar.getInstance().apply { clear(); set(year, month, 1) }),
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(Radius.control))
                    .clickable { if (month == 11) { month = 0; year += 1 } else month += 1 },
                contentAlignment = Alignment.Center,
            ) { Icon(AppIcon.Right, size = 17.dp, color = colors.text2) }
        }
        Row(Modifier.fillMaxWidth()) {
            for (day in Dates.DAYS_SHORT) {
                Text(
                    day,
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.Bold,
                    color = colors.text4,
                    textAlign = TextAlign.Center,
                )
            }
        }
        var cell = 0
        var day = 0
        val total = firstWeekday + days
        while (cell < total) {
            Row(Modifier.fillMaxWidth()) {
                for (column in 0 until 7) {
                    if (cell >= total || cell < firstWeekday) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        day += 1
                        val key = "$prefix-" + String.format(java.util.Locale.US, "%02d", day)
                        val active = key == selected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(Radius.control))
                                .then(if (active) Modifier.background(colors.greenPale) else Modifier)
                                .clickable { onChoose(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                day.toString(),
                                style = AppTheme.typography.body,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) colors.green else colors.text2,
                            )
                        }
                    }
                    cell += 1
                }
            }
        }
    }
}
