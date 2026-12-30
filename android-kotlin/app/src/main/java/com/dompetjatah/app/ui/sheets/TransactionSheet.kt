package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.itemKey
import com.dompetjatah.app.domain.itemsIn
import com.dompetjatah.app.domain.savingsUsed
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.CategoryChips
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SaveButton
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.components.pressClickable

/**
 * The three ways to add a transaction, ported from `renderTransactionChoiceModal`.
 */
@Composable
fun TransactionChoiceSheet(
    onDismiss: () -> Unit,
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onTransfer: () -> Unit,
    onGoals: () -> Unit,
    onDebts: () -> Unit,
) {
    val colors = AppTheme.colors
    SheetScaffold(
        title = t("Tambah transaksi"),
        onDismiss = onDismiss,
        centered = true,
    ) {
        ChoiceRow(
            icon = AppIcon.Out,
            title = t("Pengeluaran"),
            subtitle = t("Kurangi saldo dompet"),
            ink = colors.red,
            tint = colors.dangerPale,
            onClick = onExpense,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.In,
            title = t("Pemasukan"),
            subtitle = t("Tambah saldo dompet"),
            ink = colors.green,
            tint = colors.greenPale,
            onClick = onIncome,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.Swap,
            title = "Transfer",
            subtitle = t("Pindah antar dompet"),
            ink = colors.blue,
            tint = colors.bluePale,
            onClick = onTransfer,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.Wallet,
            title = t("Target tabungan"),
            subtitle = t("Kumpulkan uang untuk satu tujuan"),
            ink = colors.warnInk,
            tint = colors.warnPale,
            onClick = onGoals,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.Clock,
            title = t("Utang-piutang"),
            subtitle = t("Uang yang dipinjam atau dipinjamkan"),
            ink = colors.text2,
            tint = colors.tintNeutral,
            onClick = onDebts,
        )
    }
}

@Composable
private fun ChoiceRow(
    icon: AppIcon,
    title: String,
    subtitle: String,
    ink: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(1.dp, colors.line, RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
            .padding(Spacing.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(Radius.control)).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, size = 22.dp, color = ink)
        }
        Column {
            Text(title, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Spacer(Modifier.height(Spacing.s1))
            Text(subtitle, style = AppTheme.typography.foot, color = colors.muted)
        }
    }
}

/**
 * Catat / Edit transaksi, ported from `renderTransactionModal`.
 *
 * Amount is the first control and stays focused, the category is a chip row,
 * the wallet is a select with the live available balance underneath, and an
 * expense over the balance cannot be submitted, the button reflects the same
 * rule the validator enforces.
 */
@Composable
fun TransactionEntrySheet(
    ui: UiState,
    saved: Boolean,
    sheet: Sheet.TransactionEntry,
    onDismiss: () -> Unit,
    onIgnoreItem: (key: String, on: Boolean) -> Unit,
    onSubmit: (amount: Long, walletId: String, category: String, note: String, date: String?, profileId: Int) -> String?,
    onDelete: (String) -> Unit,
    /** Another profile's records, or null when they may not be shown. */
    otherState: (Int) -> AppState? = { null },
    /** Hands the capture to another profile as it is. */
    onMove: (Int) -> Unit = {},
) {
    val colors = AppTheme.colors
    var profileId by rememberSaveable(sheet) { mutableStateOf(ui.profileId) }
    val other = remember(profileId) { if (profileId == ui.profileId) null else otherState(profileId) }
    val state = if (profileId == ui.profileId) ui.state else other ?: AppState()
    // Locked by a PIN, or without a wallet yet: its own Konfirmasi has to finish it.
    val moveOnly = profileId != ui.profileId && state.wallets.isEmpty()
    val editing: Entry? = sheet.editingId?.let { id -> state.expenses.firstOrNull { it.id == id } }
    val entryType = editing?.type ?: sheet.entryType
    val categories = state.categories.forType(entryType)
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: sheet.prefillAmount ?: 0L)) }
    var walletId by rememberSaveable(sheet) {
        mutableStateOf(editing?.walletId ?: sheet.prefillWalletId ?: state.wallets.firstOrNull()?.id ?: "")
    }
    var category by rememberSaveable(sheet) {
        mutableStateOf(
            editing?.category
                ?: sheet.prefillCategory?.takeIf { categories.contains(it) }
                ?: categories.firstOrNull()
                ?: "",
        )
    }
    var note by rememberSaveable(sheet) { mutableStateOf(editing?.note ?: sheet.prefillNote ?: "") }
    var date by rememberSaveable(sheet) { mutableStateOf(editing?.date ?: ui.todayKey) }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    val wallet = state.wallets.firstOrNull { it.id == walletId } ?: state.wallets.firstOrNull()
    val available = wallet?.let {
        getWalletBalance(it, state.expenses.filter { entry -> entry.id != sheet.editingId })
    } ?: 0L
    val parsedAmount = Money.parseInput(amount)
    val exceeds = entryType == TYPE_EXPENSE && parsedAmount > available

    val title = when {
        editing != null -> t("Ubah transaksi")
        sheet.captureId != null -> t("Konfirmasi transaksi")
        else -> t("Catat transaksi")
    }

    SheetScaffold(title = title, onDismiss = onDismiss, centered = editing != null) {
        if (sheet.captureId != null && ui.profiles.size > 1) {
            FieldLabel(t("Catat di profil"))
            Spacer(Modifier.height(Spacing.s1))
            SelectField(
                value = profileId.toString(),
                options = ui.profiles.map { SelectOption(it.id.toString(), it.name) },
                onSelect = { chosen ->
                    profileId = chosen.toInt()
                    val next = if (profileId == ui.profileId) ui.state else otherState(profileId) ?: AppState()
                    walletId = next.wallets.firstOrNull()?.id ?: ""
                    val names = next.categories.forType(entryType)
                    if (category !in names) category = names.firstOrNull() ?: ""
                    error = ""
                },
                ariaLabel = t("Catat di profil"),
            )
            Spacer(Modifier.height(Spacing.s3))
        }
        if (moveOnly) {
            val target = ui.profiles.firstOrNull { it.id == profileId }
            Text(
                if (target?.locked == true) t("Profil {0} terkunci PIN, jadi dompetnya tidak ditampilkan. Pindahkan transaksi ini, lalu konfirmasi setelah membuka profil itu.", target.name)
                else t("Profil {0} belum punya dompet. Pindahkan transaksi ini, lalu konfirmasi setelah membuat dompet di sana.", target?.name.orEmpty()),
                style = AppTheme.typography.sub,
                color = colors.text2,
            )
            Spacer(Modifier.height(Spacing.s3))
            PrimaryButton(t("Pindahkan ke profil itu"), { onMove(profileId) })
            return@SheetScaffold
        }
        FieldLabel(t("Nominal"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(
            value = amount,
            onValueChange = { amount = Money.formatInput(it); error = "" },
            placeholder = "10.000",
            large = true,
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Kategori"))
        Spacer(Modifier.height(Spacing.s1))
        CategoryChips(categories, category, { category = it })
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Dompet"))
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = walletId,
            options = state.wallets.map { SelectOption(it.id, it.name) },
            onSelect = { walletId = it },
            ariaLabel = t("Pilih dompet transaksi"),
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            text = t("Saldo tersedia {0} di {1}", Money.rupiah(available), wallet?.name ?: t("Dompet")),
            style = AppTheme.typography.foot,
            color = colors.text2,
        )
        val used = if (entryType == TYPE_EXPENSE) savingsUsed(state, wallet?.id, available, parsedAmount) else 0L
        if (used > 0) Text(t("Ini memakai {0} dari tabunganmu.", Money.rupiah(used)), style = AppTheme.typography.foot, color = colors.warnInk)
        Spacer(Modifier.height(Spacing.s3))

        if (ui.pickDate) {
            FieldLabel(t("Tanggal"))
            Spacer(Modifier.height(Spacing.s1))
            DateField(date, { date = it; error = "" }, label = t("Tanggal transaksi"), max = ui.todayKey)
            Spacer(Modifier.height(Spacing.s3))
        }

        FieldLabel(t("Catatan"), optional = t("(opsional)"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(
            value = note,
            onValueChange = { note = it },
            placeholder = if (entryType == TYPE_EXPENSE) t("Contoh: kopi 18rb, roti 12rb") else t("Contoh: gaji bulan ini"),
            maxLength = NOTE_LENGTH,
            label = t("Catatan, opsional"),
        )
        // Bills and corrections have a name, not a list of items; another profile has its own names.
        if (entryType == TYPE_EXPENSE && sheet.bill == null && editing?.kind == null && editing?.linkedTransferId == null && profileId == ui.profileId) {
            val index = rememberItems(ui)
            // The shop is only remembered once the capture is saved.
            val rules = state.items.let { if (sheet.captureId == null) it else it.copy(stores = it.stores + itemKey(sheet.prefillNote.orEmpty())) }
            ItemSuggestions(note, index, NOTE_LENGTH) { note = it }
            NoteItems(
                remember(note, parsedAmount, rules, index) { itemsIn(note, parsedAmount, rules, index.known) },
                parsedAmount,
                onIgnoreItem,
            )
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(if (saved) "" else error.ifEmpty { if (exceeds) exceedsMessage(available, wallet?.name ?: t("Dompet")) else "" })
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
                enabled = !exceeds,
                onClick = {
                    val message = onSubmit(parsedAmount, walletId, category, note, date.takeIf { ui.pickDate }, profileId)
                    if (message != null) error = message
                },
            )
        }
    }
}

/** Room for a short shopping list. */
private const val NOTE_LENGTH = 160

private fun exceedsMessage(available: Long, walletName: String): String =
    t("Nominal melebihi saldo tersedia {0} di {1}. ", Money.rupiah(available), walletName) +
        t("Kurangi nominal atau pilih dompet lain.")
