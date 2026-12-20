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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.entriesExcludingTransfer
import com.dompetjatah.app.domain.getTransferBalances
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.transferValidation
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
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

    var fromId by rememberSaveable(sheet) { mutableStateOf(editing?.fromWalletId ?: state.wallets[0].id) }
    var toId by rememberSaveable(sheet) {
        mutableStateOf(editing?.toWalletId ?: state.wallets.firstOrNull { it.id != state.wallets[0].id }?.id ?: "")
    }
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: 0L)) }
    var fee by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.fee ?: 0L)) }
    var date by rememberSaveable(sheet) { mutableStateOf(editing?.date ?: Dates.key(Dates.now())) }
    var note by rememberSaveable(sheet) { mutableStateOf(editing?.note ?: "") }
    var feeOpen by rememberSaveable(sheet) { mutableStateOf((editing?.fee ?: 0L) > 0) }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    val effectEntries = entriesExcludingTransfer(state.expenses, sheet.editingId)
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
        DateField(value = date, onValue = { date = it }, label = "Tanggal transfer")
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
