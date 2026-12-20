package com.dompetjatah.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.Eyebrow
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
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
    onLoadMore: () -> Unit,
    onExportPdf: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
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
    val expenseEntries = allEntries.filter { it.type == TYPE_EXPENSE }
    val incomeEntries = allEntries.filter { it.type == TYPE_INCOME }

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

    val categories = state.categories.expense.map { category ->
        category to periodExpenses.filter { it.category == category }.sumOf { it.amount }
    }.filter { it.second > 0 }.sortedByDescending { it.second }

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
        else -> "7 hari terakhir"
    }

    val visible = allEntries.filter { entry ->
        ui.reportType == "all" ||
            (ui.reportType == "income" && entry.type == TYPE_INCOME) ||
            (ui.reportType == "expense" && entry.type == TYPE_EXPENSE) ||
            (ui.reportType == "transfer" && entry.type == TYPE_TRANSFER)
    }.sortedByDescending { it.timestamp ?: it.date }
    val shown = visible.take(ui.listLimit)

    Column(modifier.fillMaxWidth()) {
        // Heading with the wallet select on the right.
        Column(Modifier.padding(bottom = Spacing.s4)) {
            Eyebrow("KENALI POLA BELANJAMU")
            Spacer(Modifier.height(Spacing.s2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Laporan",
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.large,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                    letterSpacing = (-1).sp,
                )
            }
            Spacer(Modifier.height(Spacing.s1))
            Text(
                "Ringkasan pengeluaran yang bantu kamu ambil kendali.",
                style = AppTheme.typography.foot,
                color = colors.muted,
            )
            Spacer(Modifier.height(Spacing.s3))
            SelectField(
                value = walletId,
                options = listOf(SelectOption("all", "Semua Dompet")) +
                    budgetAll.wallets.map { SelectOption(it.id, it.name) },
                onSelect = onSelectWallet,
                ariaLabel = "Pilih dompet untuk laporan",
            )
        }

        SegmentedChoice(
            options = listOf(
                SelectOption("week", "7 hari"),
                SelectOption("month", "Bulan ini"),
                SelectOption("year", "Tahun ini"),
            ),
            selected = ui.reportPeriod,
            onSelect = onSelectPeriod,
        )
        Spacer(Modifier.height(Spacing.s3))

        TwoPane(
            gap = Spacing.s3,
            first = {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                    StatCard("Pengeluaran \u00B7 $periodLabel", periodExpenses.sumOf { it.amount }, Modifier.weight(1f))
                    StatCard("Pemasukan \u00B7 $periodLabel", periodIncome.sumOf { it.amount }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(Spacing.s3))

                ChartCard(periodLabel, chartItems, maxChartValue, periodExpenses.sumOf { it.amount })
                Spacer(Modifier.height(Spacing.s3))

                CategoryCard(categories)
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
                    onFrom = onFrom,
                    onTo = onTo,
                )
                Spacer(Modifier.height(Spacing.s3))

                AllTransactionsCard(
                    visible = visible,
                    shown = shown,
                    type = ui.reportType,
                    onSelectType = onSelectType,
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
private fun StatCard(label: String, amount: Long, modifier: Modifier = Modifier) {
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
    }
}

/** Bar chart: seven bars, one per day/week/month of the selected period. */
@Composable
private fun ChartCard(label: String, items: List<Pair<String, Long>>, maxValue: Long, total: Long) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Pengeluaran",
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Spacer(Modifier.height(Spacing.s1))
                Text(label, style = AppTheme.typography.foot, color = colors.muted)
            }
            Text(
                Money.rupiah(total),
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.text2,
            )
        }
        Spacer(Modifier.height(Spacing.s3))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(127.dp)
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
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.tintTrack),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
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
private fun CategoryCard(categories: List<Pair<String, Long>>) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Text(
            "Kategori terbanyak",
            style = AppTheme.typography.sub,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
        Spacer(Modifier.height(Spacing.s2))
        if (categories.isEmpty()) {
            EmptyInline(AppIcon.Chart, "Belum ada pengeluaran", "Catat transaksi untuk mulai melihat pola.")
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
                        category,
                        modifier = Modifier.weight(1f),
                        style = AppTheme.typography.foot,
                        color = colors.text2,
                    )
                    Text(
                        Money.rupiah(total),
                        style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

/** "Jatah / Pakai / Sisa" as three separate paragraphs — the test pins this. */
@Composable
private fun PerWalletCard(wallets: List<com.dompetjatah.app.domain.WalletBudget>) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Per dompet",
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Spacer(Modifier.height(Spacing.s1))
                Text("Jatah, pengeluaran, dan sisa tiap dompet.", style = AppTheme.typography.foot, color = colors.muted)
            }
            Text(
                "${wallets.size} dompet",
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(colors.tintSoft)
                    .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = colors.text2,
            )
        }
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
            Text(
                "Jatah ${Money.rupiah(wallet.dailyAllowance)}",
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Text(
                "Pakai ${Money.rupiah(wallet.spentToday)}",
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Text(
                "${display.label} ${Money.rupiah(display.amount)}",
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun ExportCard(
    range: String,
    from: String,
    to: String,
    onSetRange: (String) -> Unit,
    onExport: () -> Unit,
    onFrom: (String) -> Unit,
    onTo: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Text(
            "Ekspor laporan PDF",
            style = AppTheme.typography.sub,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text("Pilih rentang tanggal laporan.", style = AppTheme.typography.foot, color = colors.muted)
        Spacer(Modifier.height(Spacing.s3))
        SelectField(
            value = range,
            options = listOf(
                SelectOption("today", "Hari ini"),
                SelectOption("month", "Bulan ini"),
                SelectOption("custom", "Tanggal khusus"),
            ),
            onSelect = onSetRange,
            ariaLabel = "Rentang laporan",
        )
        if (range == "custom") {
            Spacer(Modifier.height(Spacing.s2))
            // Each end limits the other, so the range can never be inverted.
            DateFieldRow("Dari", from, min = null, max = to, onValue = onFrom)
            Spacer(Modifier.height(Spacing.s2))
            DateFieldRow("Sampai", to, min = from, max = null, onValue = onTo)
            Spacer(Modifier.height(Spacing.s1))
        }
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton("Ekspor PDF", onExport)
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
        DateField(value = value, onValue = onValue, label = "$label tanggal", min = min, max = max)
    }
}

@Composable
private fun AllTransactionsCard(
    visible: List<Entry>,
    shown: List<Entry>,
    type: String,
    onSelectType: (String) -> Unit,
    onLoadMore: () -> Unit,
    ui: UiState,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Semua transaksi",                modifier = Modifier.weight(1f),
                style = AppTheme.typography.sub,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Text(
                "${visible.size} catatan",
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(colors.tintSoft)
                    .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = colors.text2,
            )
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(
            Modifier
                .fillMaxWidth()
                .scrollsWhenNeeded(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            for ((value, label) in listOf(
                "all" to "Semua",
                "expense" to "Pengeluaran",
                "income" to "Pemasukan",
                "transfer" to "Transfer",
            )) {
                val active = type == value
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(if (active) colors.greenPale else colors.field)
                        .clickable(role = Role.Button) { onSelectType(value) }
                        .padding(horizontal = Spacing.s3),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = AppTheme.typography.foot,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.green else colors.text3,
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        if (shown.isEmpty()) {
            EmptyInline(AppIcon.Wallet, "Belum ada transaksi", "Catatanmu akan tampil di sini.")
            OutlineButton("Catat transaksi", onAddTransaction)
        } else {
            ExpenseList(shown, ui.wallets, onEditExpense)
            if (visible.size > shown.size) {
                Spacer(Modifier.height(Spacing.s3))
                OutlineButton(
                    "Tampilkan ${minOf(30, visible.size - shown.size)} lagi",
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
