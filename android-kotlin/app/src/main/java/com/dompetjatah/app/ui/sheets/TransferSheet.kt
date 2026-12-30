package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.ui.components.DELETED_WALLET
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.entriesExcludingTransfer
import com.dompetjatah.app.domain.getTransferBalances
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.savingsUsed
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
import com.dompetjatah.app.ui.components.SaveButton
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
    saved: Boolean,
    sheet: Sheet.Transfer,
    onDismiss: () -> Unit,
    onSubmit: (from: String, to: String, amount: Long, fee: Long, date: String, note: String) -> String?,
    onDelete: (String) -> Unit,
    onAddWallet: () -> Unit,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val editing = sheet.editingId?.let { id -> state.expenses.firstOrNull { it.id == id && it.type == "transfer" } }

    if (editing != null) {
        val ids = state.wallets.map { it.id }
        if (editing.fromWalletId !in ids || editing.toWalletId !in ids) {
            OrphanTransferSheet(ui, editing, onDismiss, onDelete)
            return
        }
    }

    if (state.wallets.size < 2) {
        SheetScaffold(t("Butuh dua dompet"), onDismiss = onDismiss, centered = true) {
            Text(
                t("Transfer memindahkan saldo dari satu dompetmu ke dompet lain. Tambah satu dompet lagi untuk memulai."),
                style = AppTheme.typography.sub,
                color = colors.text2,
            )
            Spacer(Modifier.height(Spacing.s5))
            PrimaryButton(t("Tambah dompet"), onAddWallet)
        }
        return
    }

    var fromId by rememberSaveable(sheet) { mutableStateOf(editing?.fromWalletId ?: state.wallets.first { it.id != sheet.toWalletId }.id) }
    var toId by rememberSaveable(sheet) {
        mutableStateOf(editing?.toWalletId ?: sheet.toWalletId ?: state.wallets.firstOrNull { it.id != state.wallets[0].id }?.id ?: "")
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
        t("Saldo {0} tidak cukup untuk nominal dan biaya admin.", from?.name ?: t("dompet asal"))
    } else {
        ""
    }

    SheetScaffold(
        title = if (editing != null) t("Ubah transfer") else t("Transfer antar dompet"),
        onDismiss = onDismiss,
        centered = editing != null,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WalletCard(t("Dari"), t("Dompet asal"), fromId, state.wallets.filter { it.id != toId }, balances.fromBalance, Modifier.weight(1f)) {
                fromId = it
                if (it == toId) toId = state.wallets.first { wallet -> wallet.id != it }.id
            }
            Spacer(Modifier.size(Spacing.s2))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.field)
                    .border(1.dp, colors.fieldLine, CircleShape)
                    .clickable(role = Role.Button) {
                        val swap = fromId
                        fromId = toId
                        toId = swap
                    }
                    .semantics { contentDescription = t("Tukar dompet asal dan tujuan") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Swap, size = 19.dp, color = colors.blue)
            }
            Spacer(Modifier.size(Spacing.s2))
            WalletCard(t("Ke"), t("Dompet tujuan"), toId, state.wallets.filter { it.id != fromId }, balances.toBalance, Modifier.weight(1f)) {
                toId = it
                if (it == fromId) fromId = state.wallets.first { wallet -> wallet.id != it }.id
            }
        }
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Nominal"))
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
            QuickButton(t("Semua"), Modifier.weight(1f)) {
                val wallet = state.wallets.firstOrNull { it.id == fromId }
                if (wallet != null) amount = Money.formatInput(getWalletBalance(wallet, effectEntries))
            }
        }
        Spacer(Modifier.height(Spacing.s3))

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { feeOpen = !feeOpen }
                .semantics { stateDescription = if (feeOpen) t("Terbuka") else t("Tertutup") },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            Text(t("Biaya admin"), modifier = Modifier.weight(1f), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.text2)
            Text(
                Money.rupiah(parsedFee),
                style = AppTheme.typography.sub.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Icon(
                AppIcon.Chevron,
                size = 16.dp,
                color = colors.text3,
                modifier = Modifier.graphicsLayer { rotationZ = if (feeOpen) 180f else 0f },
            )
        }
        if (feeOpen) {
            MoneyField(value = fee, onValueChange = { fee = Money.formatInput(it) }, placeholder = "0", label = t("Biaya admin"))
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

        FieldLabel(t("Tanggal"))
        Spacer(Modifier.height(Spacing.s1))
        DateField(value = date, onValue = { date = it }, label = t("Tanggal transfer"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Catatan"), optional = t("(opsional)"))
        Spacer(Modifier.height(Spacing.s1))
        com.dompetjatah.app.ui.components.AppTextField(
            note,
            { note = it },
            placeholder = t("Contoh: isi dompet digital"),
            maxLength = 80,
            label = t("Catatan, opsional"),
        )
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
                    t("Saldo sebelum \u2192 sesudah transfer"),
                    style = AppTheme.typography.foot,
                    color = colors.muted,
                )
                Spacer(Modifier.height(Spacing.s1))
                Text(
                    "${from?.name ?: t("Dompet asal")}: ${Money.rupiah(balances.fromBalance)} \u2192 ${Money.rupiah(balances.fromAfter)}",
                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                val used = savingsUsed(state, fromId, balances.fromBalance, parsedAmount + parsedFee)
                if (used > 0) Text(t("Ini memakai {0} dari tabunganmu.", Money.rupiah(used)), style = AppTheme.typography.foot, color = colors.warnInk)
                Text(
                    "${to?.name ?: t("Dompet tujuan")}: ${Money.rupiah(balances.toBalance)} \u2192 ${Money.rupiah(balances.toAfter)}",
                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(if (saved) "" else error.ifEmpty { if (validation.isNotEmpty() && parsedAmount > 0) validation else balanceError })
        Spacer(Modifier.height(Spacing.s3))

        SheetActions {
            if (editing != null) {
                DangerButton(
                    t("Hapus"),
                    onClick = { if (!saved) onDelete(editing.id) },
                    modifier = Modifier.weight(1f),
                    leading = { Icon(AppIcon.Trash, size = 17.dp, color = colors.red) },
                )
            }
            SaveButton(
                saved = saved,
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

/**
 * A transfer whose other wallet was deleted. It only keeps the balance of the
 * wallet that is left, so there is nothing to edit; it can still be removed.
 */
@Composable
private fun OrphanTransferSheet(ui: UiState, transfer: Entry, onDismiss: () -> Unit, onDelete: (String) -> Unit) {
    val colors = AppTheme.colors
    val from = ui.wallets.firstOrNull { it.id == transfer.fromWalletId }
    val to = ui.wallets.firstOrNull { it.id == transfer.toWalletId }
    val rest = from ?: to
    SheetScaffold("Transfer ${Money.rupiah(transfer.amount)}", onDismiss = onDismiss, centered = true) {
        Text(
            "${from?.name ?: DELETED_WALLET} \u2192 ${to?.name ?: DELETED_WALLET}",
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            Dates.parseKey(transfer.date)?.let { Dates.full(it) } ?: transfer.date,
            style = AppTheme.typography.foot,
            color = colors.text3,
        )
        Spacer(Modifier.height(Spacing.s4))
        Text(
            t("Transfer ini tidak bisa diubah karena salah satu dompetnya sudah dihapus.") +
                if (rest != null) t(" Jika transfer ini dihapus, saldo {0} ikut berubah.", rest.name) else "",
            style = AppTheme.typography.sub,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s4))
        SheetActions {
            DangerButton(
                t("Hapus"),
                onClick = { onDelete(transfer.id) },
                modifier = Modifier.weight(1f),
                leading = { Icon(AppIcon.Trash, size = 17.dp, color = colors.red) },
            )
            OutlineButton(t("Tutup"), onDismiss, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WalletCard(
    label: String,
    description: String,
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
            fontWeight = FontWeight.SemiBold,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = walletId,
            options = options.map { SelectOption(it.id, it.name) },
            onSelect = onSelect,
            ariaLabel = description,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(t("Saldo saat ini"), style = AppTheme.typography.foot, color = colors.text3)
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
            .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.small))
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.typography.foot, color = colors.text2, maxLines = 1)
    }
}
