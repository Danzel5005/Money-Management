package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.background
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
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.CategoryChips
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.PrimaryButton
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
) {
    val colors = AppTheme.colors
    SheetScaffold(
        title = "Tambah transaksi",
        eyebrow = "TRANSAKSI",
        onDismiss = onDismiss,
    ) {
        ChoiceRow(
            icon = AppIcon.Wallet,
            title = "Pengeluaran",
            subtitle = "Kurangi saldo dompet",
            ink = colors.red,
            tint = colors.dangerPale,
            onClick = onExpense,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.Wallet,
            title = "Pemasukan",
            subtitle = "Tambah saldo dompet",
            ink = colors.green,
            tint = colors.greenPale,
            onClick = onIncome,
        )
        Spacer(Modifier.height(Spacing.s2))
        ChoiceRow(
            icon = AppIcon.Swap,
            title = "Transfer",
            subtitle = "Pindah antar dompet",
            ink = colors.blue,
            tint = colors.bluePale,
            onClick = onTransfer,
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
            .heightIn(min = 82.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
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
 * expense over the balance cannot be submitted — the button reflects the same
 * rule the validator enforces.
 */
@Composable
fun TransactionEntrySheet(
    ui: UiState,
    sheet: Sheet.TransactionEntry,
    onDismiss: () -> Unit,
    onSubmit: (amount: Long, walletId: String, category: String, note: String) -> String?,
    onDelete: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val editing: Entry? = sheet.editingId?.let { id -> state.expenses.firstOrNull { it.id == id } }
    val entryType = editing?.type ?: sheet.entryType
    val categories = state.categories.forType(entryType)
    var amount by remember(sheet) { mutableStateOf(Money.formatInput(editing?.amount ?: sheet.prefillAmount ?: 0L)) }
    var walletId by remember(sheet) {
        mutableStateOf(editing?.walletId ?: state.wallets.firstOrNull()?.id ?: "")
    }
    var category by remember(sheet) {
        mutableStateOf(
            editing?.category
                ?: sheet.prefillCategory?.takeIf { categories.contains(it) }
                ?: categories.firstOrNull()
                ?: "",
        )
    }
    var note by remember(sheet) { mutableStateOf(editing?.note ?: sheet.prefillNote ?: "") }
    var error by remember(sheet) { mutableStateOf("") }

    val wallet = state.wallets.firstOrNull { it.id == walletId } ?: state.wallets.firstOrNull()
    val available = wallet?.let {
        getWalletBalance(it, state.expenses.filter { entry -> entry.id != sheet.editingId })
    } ?: 0L
    val parsedAmount = Money.parseInput(amount)
    val exceeds = entryType == TYPE_EXPENSE && parsedAmount > available

    val title = when {
        editing != null -> "Edit transaksi"
        sheet.captureId != null -> "Konfirmasi transaksi"
        else -> "Catat transaksi"
    }

    SheetScaffold(title = title, eyebrow = "TRANSAKSI", onDismiss = onDismiss) {
        FieldLabel("Nominal")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(
            value = amount,
            onValueChange = { amount = Money.formatInput(it); error = "" },
            placeholder = "10.000",
            large = true,
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel("Kategori")
        Spacer(Modifier.height(Spacing.s1))
        CategoryChips(categories, category, { category = it })
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel("Dompet")
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = walletId,
            options = state.wallets.map { SelectOption(it.id, it.name) },
            onSelect = { walletId = it },
            ariaLabel = "Pilih dompet transaksi",
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            text = "Saldo tersedia ${Money.rupiah(available)} di ${wallet?.name ?: "Dompet"}",
            style = AppTheme.typography.foot,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel("Catatan", optional = "(opsional)")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(
            value = note,
            onValueChange = { note = it },
            placeholder = "Contoh: makan siang",
            maxLength = 80,
        )
        Spacer(Modifier.height(Spacing.s2))
        FormError(error.ifEmpty { if (exceeds) exceedsMessage(available, wallet?.name ?: "Dompet") else "" })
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
                if (editing != null) "Simpan perubahan" else "Simpan transaksi",
                modifier = Modifier.weight(1f),
                enabled = !exceeds,
                onClick = {
                    val message = onSubmit(parsedAmount, walletId, category, note)
                    if (message != null) error = message
                },
            )
        }
    }
}

private fun exceedsMessage(available: Long, walletName: String): String =
    "Nominal melebihi saldo tersedia ${Money.rupiah(available)} di $walletName. " +
        "Kurangi nominal atau pilih dompet lain."

/** The input the sheet hands to the view model; kept here so the sheet stays pure. */
data class AppViewModelInput(
    val amount: Long,
    val walletId: String,
    val category: String,
    val note: String,
    val entryType: String,
    val editingId: String?,
    val captureId: String?,
    val time: String?,
)
