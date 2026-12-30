package com.dompetjatah.app.ui.screens

import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.ItemStats
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.comparisonRange
import com.dompetjatah.app.domain.comparisonText
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.ChoiceChip
import com.dompetjatah.app.ui.components.PageHeading
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.sheets.ItemRow
import com.dompetjatah.app.ui.sheets.rememberItems
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing
import java.util.Calendar

/**
 * Laporan, ported from `renderReports`.
 *
 * The wallet filter is the one place a single wallet narrows the whole page;
 * Beranda and Kalender always summarise every wallet.
 */
@Composable
fun ReportsScreen(
    ui: UiState,
    onSelectWallet: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSelectType: (String) -> Unit,
    onSearch: () -> Unit,
    onLoadMore: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
    onItems: () -> Unit,
    onItem: (String) -> Unit,
    onSetRange: (String) -> Unit,
    onFrom: (String) -> Unit,
    onTo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val budgetAll = ui.budget ?: return
    val today = Dates.now()
    val todayKey = ui.todayKey
    val monthKey = todayKey.take(7)
    val walletId = state.reportWalletId
    val scopedWallets = if (walletId == "all") budgetAll.wallets else budgetAll.wallets.filter { it.id == walletId }
    val ids = scopedWallets.map { it.id }.toSet()

    val allEntries = state.expenses.filter { entry ->
        if (entry.type == TYPE_TRANSFER) {
            ids.contains(entry.fromWalletId) || ids.contains(entry.toWalletId)
        } else {
            ids.contains(entry.walletId)
        }
    }
    val expenseEntries = allEntries.filter { it.type == TYPE_EXPENSE && it.isReported }
    val incomeEntries = allEntries.filter { it.type == TYPE_INCOME && it.isReported }

    val periodStart = Calendar.getInstance().apply {
        clear()
        set(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH))
        when (ui.reportPeriod) {
            "week" -> add(Calendar.DAY_OF_MONTH, -6)
            "month" -> set(Calendar.DAY_OF_MONTH, 1)
            else -> set(Calendar.DAY_OF_MONTH, 1)
        }
        if (ui.reportPeriod == "year") set(Calendar.MONTH, Calendar.JANUARY)
    }
    val periodStartKey = Dates.key(periodStart)
    val inPeriod = { entry: Entry -> entry.date >= periodStartKey && entry.date <= todayKey }
    val periodExpenses = expenseEntries.filter(inPeriod)
    val periodIncome = incomeEntries.filter(inPeriod)

    val (beforeFrom, beforeTo) = comparisonRange(ui.reportPeriod, today)
    fun before(entries: List<Entry>) = entries.filter { it.date in beforeFrom..beforeTo }.sumOf { it.amount }

    val categories = state.categories.expense.map { category ->
        category to periodExpenses.filter { it.category == category }.sumOf { it.amount }
    }.filter { it.second > 0 }.sortedByDescending { it.second }

    val index = rememberItems(ui)
    val periodItems = remember(index, ids, periodStartKey, todayKey) { index.within { it.walletId in ids && inPeriod(it) } }

    val chartItems: List<Pair<String, Long>> = when (ui.reportPeriod) {
        "year" -> (0..today.get(Calendar.MONTH)).map { index ->
            val calendar = Calendar.getInstance().apply {
                clear()
                set(today.get(Calendar.YEAR), index, 1)
            }
            val key = Dates.key(calendar).take(7)
            Dates.monthShort(calendar) to periodExpenses.filter { it.date.startsWith(key) }.sumOf { it.amount }
        }
        "month" -> {
            val dayOfMonth = today.get(Calendar.DAY_OF_MONTH)
            val weeks = (dayOfMonth + 6) / 7
            (0 until weeks).map { index ->
                val from = index * 7 + 1
                val to = minOf(from + 6, dayOfMonth)
                "$from\u2013$to" to periodExpenses.filter {
                    val day = it.date.takeLast(2).toIntOrNull() ?: 0
                    day in from..to
                }.sumOf { it.amount }
            }
        }
        else -> (0 until 7).map { index ->
            val calendar = (today.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, -6 + index)
            }
            Dates.weekdayShort(calendar) to periodExpenses
                .filter { it.date == Dates.key(calendar) }
                .sumOf { it.amount }
        }
    }
    val maxChartValue = maxOf(1L, chartItems.maxOfOrNull { it.second } ?: 1L)
    val periodLabel = when (ui.reportPeriod) {
        "month" -> Dates.monthLabel(today)
        "year" -> today.get(Calendar.YEAR).toString()
        else -> t("7 hari terakhir")
    }

    val visible = allEntries.filter { entry ->
        ui.reportType == "all" ||
            (ui.reportType == "income" && entry.type == TYPE_INCOME && entry.isReported) ||
            (ui.reportType == "expense" && entry.type == TYPE_EXPENSE && entry.isReported) ||
            (ui.reportType == "transfer" && entry.type == TYPE_TRANSFER)
    }.sortedByDescending { it.timestamp ?: it.date }
    val shown = visible.take(ui.listLimit)

    Column(modifier.fillMaxWidth()) {
        PageHeading(t("Laporan"), t("Pengeluaran, pemasukan, dan sisa tiap dompet."))
        Column(Modifier.padding(bottom = Spacing.s3)) {
            SelectField(
                value = walletId,
                options = listOf(SelectOption("all", t("Semua dompet"))) +
                    budgetAll.wallets.map { SelectOption(it.id, it.name) },
                onSelect = onSelectWallet,
                ariaLabel = t("Pilih dompet untuk laporan"),
            )
        }

        SegmentedChoice(
            options = listOf(
                SelectOption("week", t("7 hari")),
                SelectOption("month", t("Bulan ini")),
                SelectOption("year", t("Tahun ini")),
            ),
            selected = ui.reportPeriod,
            onSelect = onSelectPeriod,
        )
        Spacer(Modifier.height(Spacing.s3))

        TwoPane(
            gap = Spacing.s3,
            first = {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                    StatCard(t("Pengeluaran \u00B7 {0}", periodLabel), periodExpenses.sumOf { it.amount }, before(expenseEntries), Modifier.weight(1f).fillMaxHeight())
                    StatCard(t("Pemasukan \u00B7 {0}", periodLabel), periodIncome.sumOf { it.amount }, before(incomeEntries), Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(Modifier.height(Spacing.s2))
                Text(
                    t(
                        "Dibandingkan dengan {0} \u2013 {1}",
                        Dates.parseKey(beforeFrom)?.let { Dates.short(it) } ?: beforeFrom,
                        Dates.parseKey(beforeTo)?.let { Dates.short(it) } ?: beforeTo,
                    ),
                    style = AppTheme.typography.foot,
                    color = colors.text3,
                )
                Spacer(Modifier.height(Spacing.s3))

                ChartCard(
                    title = when (ui.reportPeriod) {
                        "month" -> t("Pengeluaran per minggu")
                        "year" -> t("Pengeluaran per bulan")
                        else -> t("Pengeluaran per hari")
                    },
                    period = periodLabel,
                    items = chartItems,
                    maxValue = maxChartValue,
                )
                Spacer(Modifier.height(Spacing.s3))

                CategoryCard(categories)
                Spacer(Modifier.height(Spacing.s3))

                ItemsCard(
                    items = periodItems,
                    onItem = onItem,
                    onAll = onItems.takeIf { index.items.isNotEmpty() || state.items.ignored.isNotEmpty() },
                )
                Spacer(Modifier.height(Spacing.s3))

                PerWalletCard(scopedWallets)
            },
            second = {
                ExportCard(
                    range = ui.reportRange,
                    from = ui.reportFrom,
                    to = ui.reportTo,
                    onSetRange = onSetRange,
                    onExport = onExportPdf,
                    onExportCsv = onExportCsv,
                    onFrom = onFrom,
                    onTo = onTo,
                )
                Spacer(Modifier.height(Spacing.s3))

                AllTransactionsCard(
                    visible = visible,
                    shown = shown,
                    type = ui.reportType,
                    onSelectType = onSelectType,
                    onSearch = onSearch,
                    onLoadMore = onLoadMore,
                    ui = ui,
                    onAddTransaction = onAddTransaction,
                    onEditExpense = onEditExpense,
                )
            },
        )
    }
}

@Composable
private fun StatCard(label: String, amount: Long, before: Long, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Card(modifier = modifier, contentPadding = Spacing.s3) {
        Text(label, style = AppTheme.typography.foot, color = colors.text3, maxLines = 2)
        Spacer(Modifier.height(Spacing.s1))
        Text(
            Money.rupiah(amount),
            style = AppTheme.typography.title.copy(
                fontFeatureSettings = "tnum",
                fontSize = AppTheme.typography.sub.fontSize,
            ),
            fontWeight = FontWeight.Bold,
            color = colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            comparisonText(amount, before),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            color = colors.text2,
        )
    }
}

/** Bar chart: one bar per day/week/month of the selected period. The totals are in the cards above it. */
@Composable
private fun ChartCard(title: String, period: String, items: List<Pair<String, Long>>, maxValue: Long) {
    val colors = AppTheme.colors
    val empty = items.all { it.second == 0L }
    Card(contentPadding = Spacing.s4) {
        CardTitle(title)
        Spacer(Modifier.height(Spacing.s1))
        Text(
            // The bars have no axis, so the tallest one is given in words.
            if (empty) period else t("{0}, tertinggi {1}", period, Money.rupiah(maxValue)),
            style = AppTheme.typography.foot,
            color = colors.text3,
        )
        if (empty) {
            EmptyInline(AppIcon.Chart, t("Belum ada pengeluaran"), t("Grafik muncul setelah ada pengeluaran di periode ini."))
            return@Card
        }
        Spacer(Modifier.height(Spacing.s3))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(127.dp)
                .clearAndSetSemantics {
                    contentDescription = title + ": " + items.joinToString { (label, value) -> "$label ${Money.rupiah(value)}" }
                }
                .scrollsWhenNeeded(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
            verticalAlignment = Alignment.Bottom,
        ) {
            for ((itemLabel, value) in items) {
                val fraction = if (value == 0L) 0f else maxOf(0.06f, value.toFloat() / maxValue)
                Column(
                    modifier = Modifier.width(42.dp).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    // The bar grows in the space above the label, so the label always stays.
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .width(22.dp)
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.height(Spacing.s1))
                    Text(
                        itemLabel,
                        style = AppTheme.typography.foot,
                        color = colors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.semantics { heading() },
        style = AppTheme.typography.body,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.ink,
    )
}

@Composable
private fun CategoryCard(categories: List<Pair<String, Long>>) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        CardTitle(t("Kategori terbanyak"))
        Spacer(Modifier.height(Spacing.s2))
        if (categories.isEmpty()) {
            EmptyInline(AppIcon.Chart, t("Belum ada pengeluaran"), t("Catat transaksi untuk mulai melihat pola."))
        } else {
            categories.forEachIndexed { index, (category, total) ->
                if (index > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                ) {
                    Text(
                        (index + 1).toString(),
                        modifier = Modifier.width(28.dp),
                        style = AppTheme.typography.foot,
                        color = colors.text3,
                    )
                    Text(
                        categoryLabel(category),
                        modifier = Modifier.weight(1f),
                        style = AppTheme.typography.sub,
                        color = colors.ink,
                    )
                    Text(
                        Money.rupiah(total),
                        style = AppTheme.typography.sub.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

/** The items the notes of this period name; the full list has every period. */
@Composable
private fun ItemsCard(items: List<ItemStats>, onItem: (String) -> Unit, onAll: (() -> Unit)?) {
    Card(contentPadding = Spacing.s4) {
        CardTitle(t("Barang terbanyak"))
        Spacer(Modifier.height(Spacing.s2))
        if (items.isEmpty()) {
            EmptyInline(AppIcon.Cart, t("Belum ada barang"), t("Tulis barangnya di catatan pengeluaran, misalnya \"kopi 18rb, roti 12rb\"."))
        }
        items.take(5).forEachIndexed { position, item ->
            if (position > 0) Hairline()
            ItemRow(item, t("{0} kali", item.count), { onItem(item.key) }, rank = position + 1)
        }
        if (onAll != null) {
            Spacer(Modifier.height(Spacing.s2))
            SettingsActionButton(t("Lihat semua barang"), onAll, Modifier.fillMaxWidth())
        }
    }
}

/** Today's allowance per wallet, as label and amount so the figures line up. */
@Composable
private fun PerWalletCard(wallets: List<com.dompetjatah.app.domain.WalletBudget>) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        CardTitle(t("Jatah hari ini"))
        Spacer(Modifier.height(Spacing.s1))
        Text(
            if (wallets.size == 1) t("Terpakai dan sisa di dompet ini.") else t("Terpakai dan sisa di {0} dompet.", wallets.size),
            style = AppTheme.typography.foot,
            color = colors.text3,
        )
        for (wallet in wallets) {
            val display = getWalletDisplay(wallet)
            Hairline(Modifier.padding(vertical = Spacing.s2))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    wallet.name,
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusBadge(display.status)
            }
            Spacer(Modifier.height(Spacing.s1))
            FigureRow(t("Jatah"), wallet.dailyAllowance)
            FigureRow(t("Terpakai"), wallet.spentToday)
            FigureRow(display.label, kotlin.math.abs(display.amount))
        }
    }
}

@Composable
private fun FigureRow(label: String, amount: Long) {
    val colors = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = Spacing.s1), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        Text(label, modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text3)
        Text(
            Money.rupiah(amount),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
    }
}

@Composable
private fun ExportCard(
    range: String,
    from: String,
    to: String,
    onSetRange: (String) -> Unit,
    onExport: () -> Unit,
    onExportCsv: () -> Unit,
    onFrom: (String) -> Unit,
    onTo: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        CardTitle(t("Ekspor laporan"))
        Spacer(Modifier.height(Spacing.s1))
        Text(t("Berkas tersimpan di folder Download/{0}.", com.dompetjatah.app.native.Downloads.FOLDER), style = AppTheme.typography.foot, color = colors.text3)
        Spacer(Modifier.height(Spacing.s3))
        SelectField(
            value = range,
            options = listOf(
                SelectOption("today", t("Hari ini")),
                SelectOption("month", t("Bulan ini")),
                SelectOption("year", t("Tahun ini")),
                SelectOption("custom", t("Tanggal khusus")),
            ),
            onSelect = onSetRange,
            ariaLabel = t("Rentang laporan"),
        )
        if (range == "custom") {
            Spacer(Modifier.height(Spacing.s2))
            // Each end limits the other, so the range can never be inverted.
            DateFieldRow(t("Dari"), from, min = null, max = to, onValue = onFrom)
            Spacer(Modifier.height(Spacing.s2))
            DateFieldRow(t("Sampai"), to, min = from, max = null, onValue = onTo)
            Spacer(Modifier.height(Spacing.s1))
        }
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton(t("Ekspor PDF"), onExport)
        Spacer(Modifier.height(Spacing.s4))
        OutlineButton(t("Ekspor semua transaksi (CSV)"), onExportCsv)
        Spacer(Modifier.height(Spacing.s1))
        Text(t("Untuk Excel atau Google Sheets. Isinya selalu semua transaksi, tidak mengikuti rentang tanggal."), style = AppTheme.typography.foot, color = colors.text3)
    }
}

@Composable
private fun DateFieldRow(label: String, value: String, min: String?, max: String?, onValue: (String) -> Unit) {
    Column {
        Text(
            label,
            style = AppTheme.typography.foot,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.text2,
        )
        Spacer(Modifier.height(Spacing.s1))
        DateField(value = value, onValue = onValue, label = t("{0} tanggal", label), min = min, max = max)
    }
}

@Composable
private fun AllTransactionsCard(
    visible: List<Entry>,
    shown: List<Entry>,
    type: String,
    onSelectType: (String) -> Unit,
    onSearch: () -> Unit,
    onLoadMore: () -> Unit,
    ui: UiState,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CardTitle(t("Semua transaksi"), Modifier.weight(1f))
            Text(t("{0} catatan", visible.size), style = AppTheme.typography.foot, color = colors.text3)
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(
            Modifier
                .fillMaxWidth()
                .scrollsWhenNeeded(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            for ((value, label) in listOf(
                "all" to t("Semua"),
                "expense" to t("Pengeluaran"),
                "income" to t("Pemasukan"),
                "transfer" to "Transfer",
            )) {
                ChoiceChip(label, type == value) { onSelectType(value) }
            }
        }
        if (visible.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s2))
            OutlineButton(t("Cari dan saring"), onSearch)
        }
        Spacer(Modifier.height(Spacing.s2))
        if (shown.isEmpty()) {
            EmptyInline(AppIcon.Wallet, t("Belum ada transaksi"), t("Catatanmu akan tampil di sini."))
            OutlineButton(t("Catat transaksi"), onAddTransaction)
        } else {
            ExpenseList(shown, ui.wallets, onEditExpense)
            if (visible.size > shown.size) {
                Spacer(Modifier.height(Spacing.s3))
                OutlineButton(
                    t("Tampilkan {0} lagi", minOf(30, visible.size - shown.size)),
                    onLoadMore,
                )
            }
        }
    }
}

/** Sideways scroll that leaves the swipe to the pager when everything already fits. */
@Composable
private fun Modifier.scrollsWhenNeeded(): Modifier {
    val state = rememberScrollState()
    return horizontalScroll(state, enabled = state.maxValue > 0)
}
