package com.dompetjatah.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.getWalletDailyAllowance
import com.dompetjatah.app.domain.getWalletStatus
import com.dompetjatah.app.domain.getWorstStatus
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.Eyebrow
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
 * (left = next, right = previous). Tapping a date must never be swallowed, so
 * the drag handler only claims the pointer after a clear horizontal move and a
 * tap is handled by the day cell itself.
 */
@Composable
fun CalendarScreen(
    ui: UiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onEditExpense: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val budget = ui.budget ?: return
    val year = ui.calendarYear
    val month = ui.calendarMonth
    val todayKey = ui.todayKey
    val selectedKey = ui.selectedDate ?: todayKey
    val expectedEndKey = Dates.key(budget.expectedExhaustionDate)
    val special = state.categories.specialExpense
    val statusNames = mapOf(
        "safe" to "Aman",
        "near" to "Hampir habis",
        "over" to "Keluar jatah",
        "empty" to "Habis",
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

    fun balanceAt(walletId: String, amount: Long, key: String): Long {
        var balance = amount
        deltasByWallet[walletId]?.forEach { (date, delta) -> if (date <= key) balance += delta }
        return balance
    }

    val byDate = remember(state.expenses) {
        state.expenses.filter { it.type == TYPE_EXPENSE }.groupBy { it.date }
    }

    val selectedExpenses = (byDate[selectedKey] ?: emptyList()).sortedByDescending { it.timestamp ?: it.date }
    val selectedCalendar = Dates.parseKey(selectedKey)

    Column(modifier.fillMaxWidth()) {
        Column(Modifier.padding(bottom = Spacing.s5)) {
            Eyebrow("JEJAK PENGELUARAN")
            Spacer(Modifier.height(Spacing.s2))
            Text(
                "Kalender",
                style = AppTheme.typography.large,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.height(Spacing.s1))
            Text(
                "Lihat status belanja dan perkiraan periode saldo bertahan.",
                style = AppTheme.typography.foot,
                color = colors.muted,
            )
        }

        TwoPane(
            gap = Spacing.s3,
            firstShare = 0.52f,
            first = {
                Box(Modifier.fillMaxWidth().monthSwipe(onPrevMonth, onNextMonth)) {
                    Card(contentPadding = Spacing.s4) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = Spacing.s4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(AppIcon.Left, "Bulan sebelumnya", onPrevMonth)
                            Text(
                                Dates.monthLabel(Calendar.getInstance().apply { clear(); set(year, month, 1) }),
                                style = AppTheme.typography.sub,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink,
                            )
                            IconButton(AppIcon.Right, "Bulan berikutnya", onNextMonth)
                        }
                        MonthGrid(year, month) { day, key, shownYear, shownMonth, cellModifier ->
                            val entries = byDate[key] ?: emptyList()
                            val totalAmount = entries.sumOf { it.amount }
                            val dayCalendar = Calendar.getInstance().apply {
                                clear()
                                set(shownYear, shownMonth, day)
                            }
                            val status = getWorstStatus(
                                state.wallets.map { wallet ->
                                    val allowance = getWalletDailyAllowance(wallet, dayCalendar)
                                    val quotaSpent = entries
                                        .filter { it.walletId == wallet.id && !special.contains(it.category) }
                                        .sumOf { it.amount }
                                    getWalletStatus(
                                        balanceAt(wallet.id, wallet.amount, key),
                                        allowance - quotaSpent,
                                        quotaSpent,
                                        allowance,
                                    )
                                },
                            )
                            val inBalancePeriod = budget.remainingToday > 0 && key >= todayKey && key <= expectedEndKey
                            val description = when {
                                entries.isNotEmpty() -> statusNames[status] ?: "Aman"
                                key > todayKey -> "Belum terjadi"
                                else -> "Tidak ada transaksi"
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
                                label = buildString {
                                    append("$day ${Dates.monthLabel(dayCalendar)}, $description")
                                    if (entries.isNotEmpty()) {
                                        append(", pengeluaran ${Money.rupiah(totalAmount)}")
                                    }
                                    if (inBalancePeriod) append(", periode saldo bertahan")
                                },
                                onClick = { onSelectDate(key) },
                                modifier = cellModifier,
                            )
                        }
                        Spacer(Modifier.height(Spacing.s2))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
                        ) {
                            LegendItem("Aman", colors.inkSafe)
                            LegendItem("Hampir habis", colors.inkNear)
                        }
                        Spacer(Modifier.height(Spacing.s1))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
                        ) {
                            LegendItem("Keluar jatah", colors.inkOver)
                            LegendItem("Habis", colors.inkEmpty)
                            LegendItem("Periode saldo bertahan", Color(0xFF8AB698), outlined = true)
                        }
                    }
                }
                }
            },
            second = {
                Card(contentPadding = Spacing.s4) {
                    Eyebrow("RINCIAN HARI")
                    Spacer(Modifier.height(Spacing.s2))
                    Text(
                        text = selectedCalendar?.let { Dates.full(it) } ?: selectedKey,
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(Spacing.s3))
                    Hairline(Modifier.fillMaxWidth(), colors.line)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = Spacing.s3),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Total pengeluaran", style = AppTheme.typography.foot, color = colors.text3)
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
                            "Belum ada catatan",
                            "Mulai pantau hari ini dengan mencatat transaksi.",
                        )
                    } else {
                        ExpenseList(selectedExpenses, ui.wallets, onEditExpense)
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    OutlineButton("Catat transaksi", onAddTransaction)
                }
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
    Box(
        modifier = modifier
            .padding(2.dp)
            .heightIn(min = 48.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(tint)
            .then(
                when {
                    isToday -> Modifier.border(1.dp, colors.green, RoundedCornerShape(10.dp))
                    inBalancePeriod -> Modifier.border(1.dp, Color(0xFF8AB698), RoundedCornerShape(10.dp))
                    else -> Modifier
                },
            )
            .then(
                if (isSelected) Modifier.border(2.dp, colors.green, RoundedCornerShape(10.dp)) else Modifier,
            )
            .pressClickable(onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Text(
            text = day.toString(),
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.s2),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) colors.green else ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}