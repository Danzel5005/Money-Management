package com.dompetjatah.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.Language
import com.dompetjatah.app.domain.addedAllowance
import com.dompetjatah.app.domain.dueIn
import com.dompetjatah.app.domain.dues
import com.dompetjatah.app.domain.freeBalance
import com.dompetjatah.app.domain.setAside
import com.dompetjatah.app.domain.getWalletDailyAllowance
import com.dompetjatah.app.domain.getWalletStatus
import com.dompetjatah.app.domain.getWorstStatus
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.heading
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.ui.components.PageHeading
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.components.statusSymbol
import com.dompetjatah.app.domain.STATUS_EMPTY
import com.dompetjatah.app.domain.STATUS_NEAR
import com.dompetjatah.app.domain.STATUS_OVER
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.LegendItem
import com.dompetjatah.app.ui.components.MonthGrid
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.monthSwipe
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import java.util.Calendar
import com.dompetjatah.app.ui.components.pressClickable

/**
 * Kalender, ported from `renderCalendar`.
 *
 * Gesture contract: swiping horizontally inside the calendar card changes month
 * (left = next, right = previous), and the grid follows the finger. Tapping a date
 * must never be swallowed, so a drag only claims the pointer after a clear
 * horizontal move and a tap is handled by the day cell itself.
 */
@Composable
fun CalendarScreen(
    ui: UiState,
    /** Months counted from year 0. */
    onMonth: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
    onOpenBill: (id: String, due: String) -> Unit,
    onAddBill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val budget = ui.budget ?: return
    val year = ui.calendarYear
    val month = ui.calendarMonth
    val shown = year * 12 + month
    val prev = { onMonth(shown - 1) }
    val next = { onMonth(shown + 1) }
    val todayKey = ui.todayKey
    val selectedKey = ui.selectedDate ?: todayKey
    val expectedEndKey = Dates.key(budget.expectedExhaustionDate)
    val special = state.categories.specialExpense
    val statusNames = mapOf(
        "safe" to t("Aman"),
        "near" to t("Hampir habis"),
        "over" to t("Keluar jatah"),
        "empty" to t("Habis"),
    )

    // Cumulative balance per wallet, computed once for the whole grid.
    val deltasByWallet = remember(state.wallets, state.expenses) {
        val map = state.wallets.associate { it.id to mutableMapOf<String, Long>() }
        for (entry in state.expenses) {
            if (entry.type == "transfer") {
                map[entry.fromWalletId]?.let { bucket ->
                    bucket[entry.date] = (bucket[entry.date] ?: 0L) - entry.amount
                }
                map[entry.toWalletId]?.let { bucket ->
                    bucket[entry.date] = (bucket[entry.date] ?: 0L) + entry.amount
                }
                continue
            }
            val bucket = map[entry.walletId] ?: continue
            bucket[entry.date] = (bucket[entry.date] ?: 0L) + if (entry.type == "income") entry.amount else -entry.amount
        }
        map
    }

    val extraByWallet = remember(state.wallets, state.expenses, special) {
        state.wallets.associate { it.id to addedAllowance(it, state.expenses, special) }
    }

    fun balanceAt(walletId: String, amount: Long, key: String): Long {
        var balance = amount
        deltasByWallet[walletId]?.forEach { (date, delta) -> if (date <= key) balance += delta }
        return balance
    }

    /** The worst wallet decides the colour of a day. */
    fun statusOn(key: String, day: Calendar, entries: List<Entry>): String = getWorstStatus(
        state.wallets.map { wallet ->
            val allowance = getWalletDailyAllowance(wallet, day) + (extraByWallet[wallet.id]?.get(key) ?: 0L)
            val quotaSpent = entries
                .filter { it.walletId == wallet.id && it.usesAllowance(special) }
                .sumOf { it.amount }
            // How much was set aside back then is not known, so savings only count from today on.
            val balance = balanceAt(wallet.id, wallet.amount, key).let { if (key < todayKey) it else freeBalance(it, setAside(state.goals, wallet.id)) }
            getWalletStatus(balance, allowance - quotaSpent, quotaSpent, allowance)
        },
    )

    val byDate = remember(state.expenses) {
        state.expenses.filter { it.type == TYPE_EXPENSE && it.isReported }.groupBy { it.date }
    }

    val selectedExpenses = (byDate[selectedKey] ?: emptyList()).sortedByDescending { it.timestamp ?: it.date }
    val dues = remember(state.bills, state.debts, Language.english) { state.dues }
    val monthDue = remember(state.bills, state.debts, shown) { state.dueIn(Dates.key(year, month + 1, 1).take(7)) }
    val selectedBills = dues.filter { it.isDueOn(selectedKey) }
    val selectedCalendar = Dates.parseKey(selectedKey)

    Column(modifier.fillMaxWidth()) {
        PageHeading(t("Kalender"), t("Status belanja tiap hari dan sampai kapan saldomu bertahan."))

        TwoPane(
            gap = Spacing.s3,
            firstShare = 0.52f,
            first = {
                Box(Modifier.fillMaxWidth().monthSwipe(prev, next)) {
                    // Narrow sides, so a day is still 44dp wide on a 360dp phone.
                    Card(contentPadding = Spacing.s2) {
                    Column(Modifier.padding(vertical = Spacing.s2)) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = Spacing.s2, end = Spacing.s2, bottom = Spacing.s4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(AppIcon.Left, t("Bulan sebelumnya"), prev)
                            Text(
                                Dates.monthLabel(Calendar.getInstance().apply { clear(); set(year, month, 1) }),
                                // Takes only what the arrows leave, so large text wraps instead of squeezing one.
                                modifier = Modifier.weight(1f).padding(horizontal = Spacing.s1),
                                style = AppTheme.typography.sub,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                            )
                            IconButton(AppIcon.Right, t("Bulan berikutnya"), next)
                        }
                        MonthGrid(shown, onMonth) { day, key, shownYear, shownMonth, cellModifier ->
                            val entries = byDate[key] ?: emptyList()
                            val totalAmount = entries.sumOf { it.amount }
                            val dayCalendar = Calendar.getInstance().apply {
                                clear()
                                set(shownYear, shownMonth, day)
                            }
                            val status = statusOn(key, dayCalendar, entries)
                            val bills = dues.filter { it.isDueOn(key) }
                            val unpaid = bills.filterNot { it.isPaid(key) }
                            val inBalancePeriod = budget.remainingToday > 0 && key >= todayKey && key <= expectedEndKey
                            val description = when {
                                entries.isNotEmpty() -> statusNames[status] ?: t("Aman")
                                key > todayKey -> t("Belum terjadi")
                                else -> t("Tidak ada transaksi")
                            }
                            DayCell(
                                day = day,
                                key = key,
                                status = status,
                                hasEntries = entries.isNotEmpty(),
                                isToday = key == todayKey,
                                isSelected = key == selectedKey,
                                isFuture = key > todayKey,
                                inBalancePeriod = inBalancePeriod,
                                billsPaid = if (unpaid.isNotEmpty()) false else if (bills.isNotEmpty()) true else null,
                                label = buildString {
                                    append("$day ${Dates.monthLabel(dayCalendar)}, $description")
                                    if (entries.isNotEmpty()) {
                                        append(t(", pengeluaran {0}", Money.rupiah(totalAmount)))
                                    }
                                    if (inBalancePeriod) append(t(", periode saldo bertahan"))
                                    if (unpaid.isNotEmpty()) append(t(", tagihan {0} belum dibayar", unpaid.joinToString { it.name }))
                                    else if (bills.isNotEmpty()) append(t(", tagihan sudah lunas"))
                                },
                                onClick = { onSelectDate(key) },
                                modifier = cellModifier,
                            )
                        }
                        if (monthDue > 0) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = Spacing.s2, vertical = Spacing.s2),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                            ) {
                                Text(
                                    t("Total tagihan dan cicilan"),
                                    modifier = Modifier.weight(1f),
                                    style = AppTheme.typography.foot,
                                    color = colors.text3,
                                )
                                Text(
                                    Money.rupiah(monthDue),
                                    style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink,
                                )
                            }
                        }
                        Spacer(Modifier.height(Spacing.s2))
                        FlowRow(
                            Modifier.fillMaxWidth().padding(horizontal = Spacing.s2),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s1),
                        ) {
                            LegendItem(t("Aman"), colors.inkSafe)
                            LegendItem(t("Hampir habis"), colors.inkNear, symbol = statusSymbol(STATUS_NEAR))
                            LegendItem(t("Keluar jatah"), colors.inkOver, symbol = statusSymbol(STATUS_OVER))
                            LegendItem(t("Habis"), colors.inkEmpty, symbol = statusSymbol(STATUS_EMPTY))
                            LegendItem(t("Periode saldo bertahan"), colors.greenLine, outlined = true)
                            if (dues.isNotEmpty()) {
                                LegendItem(t("Tagihan"), colors.ink)
                                LegendItem(t("Tagihan lunas"), colors.ink, outlined = true)
                            }
                        }
                    }
                }
                }
            },
            second = {
                Card(contentPadding = Spacing.s4) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                    ) {
                        Text(
                            text = selectedCalendar?.let { Dates.full(it) } ?: selectedKey,
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = AppTheme.typography.body,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                        )
                        // The cell's colour in words.
                        if (selectedCalendar != null && selectedExpenses.isNotEmpty()) {
                            StatusBadge(statusOn(selectedKey, selectedCalendar, selectedExpenses))
                        }
                    }
                    Spacer(Modifier.height(Spacing.s3))
                    Hairline(Modifier.fillMaxWidth(), colors.line)
                    if (selectedBills.isNotEmpty()) {
                        BillList(selectedBills.map { it to selectedKey }, todayKey, onOpenBill)
                        Hairline(Modifier.fillMaxWidth(), colors.line)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = Spacing.s3),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(t("Total pengeluaran"), style = AppTheme.typography.foot, color = colors.text3)
                        Text(
                            Money.rupiah(selectedExpenses.sumOf { it.amount }),
                            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                    }
                    if (selectedExpenses.isEmpty()) {
                        EmptyInline(
                            AppIcon.Calendar,
                            t("Belum ada catatan"),
                            t("Tidak ada pengeluaran di tanggal ini."),
                        )
                    } else {
                        ExpenseList(selectedExpenses, ui.wallets, onEditExpense)
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    OutlineButton(t("Catat transaksi"), onAddTransaction)
                }
                Spacer(Modifier.height(Spacing.s3))
                BillsCard(state.bills, todayKey, onOpenBill, onAddBill)
            },
        )
    }
}

@Composable
private fun IconButton(icon: AppIcon, label: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .border(1.dp, colors.line, RoundedCornerShape(Radius.control))
            .background(colors.field)
            .pressClickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, size = 20.dp, color = colors.text3)
    }
}

@Composable
private fun DayCell(
    day: Int,
    key: String,
    status: String,
    hasEntries: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    isFuture: Boolean,
    inBalancePeriod: Boolean,
    /** Null without a bill on this day, else whether every one is paid. */
    billsPaid: Boolean?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val (ink, tint) = when {
        hasEntries && status == "safe" -> colors.inkSafe to colors.tintSafe
        hasEntries && status == "near" -> colors.inkNear to colors.tintAmber
        hasEntries && status == "over" -> colors.inkOver to colors.tintRed
        hasEntries && status == "empty" -> colors.inkEmpty to colors.bluePale
        isFuture -> colors.text4 to colors.tintFuture
        else -> colors.text2 to colors.tintNeutral
    }
    // Grows with the text, so days with and without a mark stay equally tall.
    val markHeight = with(LocalDensity.current) { 15.sp.toDp() }
    Box(
        // The gap between days belongs to the tap area, and the focus ring sits in it.
        modifier = modifier
            .clip(RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(2.dp)
            // Square, but taller when large text needs it: the status mark must never be cut off.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = constraints.maxWidth))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .clip(RoundedCornerShape(10.dp))
            .background(tint)
            .then(
                when {
                    isToday -> Modifier.border(1.dp, colors.green, RoundedCornerShape(10.dp))
                    inBalancePeriod -> Modifier.border(1.dp, colors.greenLine, RoundedCornerShape(10.dp))
                    else -> Modifier
                },
            )
            .then(
                if (isSelected) Modifier.border(2.dp, colors.green, RoundedCornerShape(10.dp)) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // One above the other, so a large font on a narrow phone can not cover the dot.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = day.toString(),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) colors.green else ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Row(
            Modifier.heightIn(min = markHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (hasEntries && status != "safe") {
                Text(
                    statusSymbol(status),
                    style = AppTheme.typography.foot.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                )
            }
            // Hollow once paid, so the difference does not depend on colour.
            if (billsPaid != null) {
                Box(
                    Modifier.size(7.dp).clip(CircleShape).then(
                        if (billsPaid) Modifier.border(1.5.dp, colors.ink, CircleShape) else Modifier.background(colors.ink),
                    ),
                )
            }
        }
        }
    }
}