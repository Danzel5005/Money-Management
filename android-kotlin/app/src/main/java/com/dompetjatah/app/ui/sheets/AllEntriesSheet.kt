package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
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
 * "Lihat semua" from Beranda: every expense or every income, newest first,
 * grouped by day, narrowed by wallet. Tapping a row opens the edit card on top.
 */
@Composable
fun AllEntriesSheet(
    ui: UiState,
    type: String,
    onDismiss: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val income = type == TYPE_INCOME
    var walletId by rememberSaveable(type) { mutableStateOf("all") }
    var limit by rememberSaveable(type) { mutableIntStateOf(PAGE) }
    // A wallet deleted while this was open falls back to every wallet.
    val activeWallet = walletId.takeIf { id -> ui.wallets.any { it.id == id } } ?: "all"
    val all = ui.expenses
        .filter { it.type == type && it.isReported && (activeWallet == "all" || it.walletId == activeWallet) }
        .sortedByDescending { it.timestamp ?: it.date }
    val shown = all.take(limit)

    SheetScaffold(
        title = if (income) t("Semua pemasukan") else t("Semua pengeluaran"),
        onDismiss = onDismiss,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            val options = listOf("all" to t("Semua")) + ui.wallets.map { it.id to it.name }
            for ((value, label) in options) {
                ChoiceChip(label, activeWallet == value) {
                    walletId = value
                    limit = PAGE
                }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        if (shown.isEmpty()) {
            EmptyInline(
                AppIcon.Wallet,
                if (income) t("Belum ada pemasukan") else t("Belum ada pengeluaran"),
                if (activeWallet == "all") t("Catatan yang kamu tambah akan tampil di sini.") else t("Catatan di dompet ini akan tampil di sini."),
            )
            return@SheetScaffold
        }
        val byDay = shown.groupBy { it.date }
        byDay.entries.forEachIndexed { index, (date, entries) ->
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
                // Total of the whole day, not only the rows loaded so far.
                val dayTotal = all.filter { it.date == date }.sumOf { it.amount }
                Text(
                    (if (income) "+" else "-") + Money.rupiah(dayTotal),
                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = if (income) colors.green else colors.text2,
                )
            }
            ExpenseList(entries, ui.wallets, onEdit)
        }
        if (all.size > shown.size) {
            Spacer(Modifier.height(Spacing.s3))
            OutlineButton(t("Tampilkan {0} lagi", minOf(PAGE, all.size - shown.size)), { limit += PAGE })
        }
    }
}
