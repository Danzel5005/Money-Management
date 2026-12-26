package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.searchEntries
import com.dompetjatah.app.domain.EntryFilter
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.dompetjatah.app.categoryLabel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.ChoiceChip
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

private const val PAGE = 30

/**
 * The one search page, from "Lihat semua" on Beranda and the list in Laporan:
 * newest first, grouped by day. Tapping a row opens the edit card on top.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllEntriesSheet(
    ui: UiState,
    sheet: Sheet.AllEntries,
    onDismiss: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val colors = AppTheme.colors
    var query by rememberSaveable(sheet) { mutableStateOf("") }
    var type by rememberSaveable(sheet) { mutableStateOf(sheet.type) }
    var walletId by rememberSaveable(sheet) { mutableStateOf(sheet.walletId) }
    var from by rememberSaveable(sheet) { mutableStateOf("") }
    var to by rememberSaveable(sheet) { mutableStateOf("") }
    var chosen by rememberSaveable(sheet) { mutableStateOf(emptyList<String>()) }
    var filtersOpen by rememberSaveable(sheet) { mutableStateOf(false) }
    var limit by rememberSaveable(sheet) { mutableIntStateOf(PAGE) }
    // A wallet or category that went away while this was open stops narrowing.
    val activeWallet = walletId.takeIf { id -> ui.wallets.any { it.id == id } } ?: "all"
    val options = remember(ui.expenses, type) {
        ui.expenses.filter { (type == "all" || it.type == type) && it.isReported }.mapNotNull { it.category }.distinct().sortedBy { categoryLabel(it) }
    }
    val categories = chosen.filter { it in options }.toSet()
    val filter = EntryFilter(query, type, activeWallet, from, to, categories)
    val all = remember(ui.expenses, ui.wallets, filter) { searchEntries(ui.expenses, ui.wallets, filter) }
    val shown = all.take(limit)
    val active = listOf(type != sheet.type, from.isNotEmpty() || to.isNotEmpty(), categories.isNotEmpty()).count { it }
    val signed = type == TYPE_INCOME || type == TYPE_EXPENSE

    SheetScaffold(
        title = when (type) {
            TYPE_INCOME -> t("Semua pemasukan")
            TYPE_EXPENSE -> t("Semua pengeluaran")
            else -> t("Semua transaksi")
        },
        onDismiss = onDismiss,
    ) {
        AppTextField(
            query,
            { query = it; limit = PAGE },
            placeholder = t("Cari catatan, kategori, dompet, nominal"),
            maxLength = 80,
            label = t("Cari transaksi"),
        )
        Spacer(Modifier.height(Spacing.s2))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            val wallets = listOf("all" to t("Semua")) + ui.wallets.map { it.id to it.name }
            for ((value, label) in wallets) {
                ChoiceChip(label, activeWallet == value) {
                    walletId = value
                    limit = PAGE
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            SettingsActionButton(
                when {
                    filtersOpen -> t("Tutup saringan")
                    active > 0 -> t("Saringan ({0})", active)
                    else -> t("Saringan")
                },
                { filtersOpen = !filtersOpen },
                Modifier.weight(1f),
            )
            if (active > 0) {
                SettingsActionButton(
                    t("Hapus saringan"),
                    { type = sheet.type; from = ""; to = ""; chosen = emptyList(); limit = PAGE },
                    Modifier.weight(1f),
                )
            }
        }
        if (filtersOpen) {
            Spacer(Modifier.height(Spacing.s3))
            FieldLabel(t("Jenis"))
            Spacer(Modifier.height(Spacing.s1))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s2), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                for ((value, label) in listOf(
                    "all" to t("Semua"),
                    TYPE_EXPENSE to t("Pengeluaran"),
                    TYPE_INCOME to t("Pemasukan"),
                    TYPE_TRANSFER to "Transfer",
                )) {
                    ChoiceChip(label, type == value) { type = value; limit = PAGE }
                }
            }
            Spacer(Modifier.height(Spacing.s3))
            // Each end limits the other, so the range can never be inverted.
            FieldLabel(t("Dari"))
            Spacer(Modifier.height(Spacing.s1))
            DateField(from, { from = it; limit = PAGE }, label = t("{0} tanggal", t("Dari")), max = to.ifEmpty { null })
            Spacer(Modifier.height(Spacing.s2))
            FieldLabel(t("Sampai"))
            Spacer(Modifier.height(Spacing.s1))
            DateField(to, { to = it; limit = PAGE }, label = t("{0} tanggal", t("Sampai")), min = from.ifEmpty { null })
            if (options.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.s3))
                FieldLabel(t("Kategori, boleh beberapa"))
                Spacer(Modifier.height(Spacing.s1))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s2), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                    for (name in options) {
                        ChoiceChip(categoryLabel(name), name in categories, multi = true) {
                            chosen = if (name in categories) chosen - name else chosen + name
                            limit = PAGE
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        if (shown.isEmpty()) {
            if (query.isNotBlank() || active > 0) {
                EmptyInline(AppIcon.Wallet, t("Tidak ada yang cocok"), t("Coba kata lain atau hapus saringan."))
            } else {
                EmptyInline(
                    AppIcon.Wallet,
                    when (type) {
                        TYPE_INCOME -> t("Belum ada pemasukan")
                        TYPE_EXPENSE -> t("Belum ada pengeluaran")
                        else -> t("Belum ada transaksi")
                    },
                    if (activeWallet == "all") t("Catatan yang kamu tambah akan tampil di sini.") else t("Catatan di dompet ini akan tampil di sini."),
                )
            }
            return@SheetScaffold
        }
        SheetNote(
            if (type != "all") {
                t("{0} catatan, total {1}", all.size, Money.rupiah(all.sumOf { it.amount }))
            } else {
                fun total(of: String) = Money.rupiah(all.filter { it.type == of && it.isReported }.sumOf { it.amount })
                t("{0} catatan. Keluar {1}, masuk {2}.", all.size, total(TYPE_EXPENSE), total(TYPE_INCOME))
            },
        )
        Spacer(Modifier.height(Spacing.s2))
        // Totals of whole days, not only of the rows loaded so far.
        val dayTotals = all.groupBy { it.date }.mapValues { (_, entries) -> entries.sumOf { it.amount } }
        shown.groupBy { it.date }.entries.forEachIndexed { index, (date, entries) ->
            if (index > 0) Spacer(Modifier.height(Spacing.s3))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.s1)
                    .semantics { heading() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Dates.parseKey(date)?.let { Dates.full(it) } ?: date,
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (signed) {
                    Text(
                        (if (type == TYPE_INCOME) "+" else "-") + Money.rupiah(dayTotals[date] ?: 0L),
                        style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (type == TYPE_INCOME) colors.green else colors.text2,
                    )
                }
            }
            ExpenseList(entries, ui.wallets, onEdit)
        }
        if (all.size > shown.size) {
            Spacer(Modifier.height(Spacing.s3))
            OutlineButton(t("Tampilkan {0} lagi", minOf(PAGE, all.size - shown.size)), { limit += PAGE })
        }
    }
}
