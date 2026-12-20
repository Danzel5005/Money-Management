package com.dompetjatah.app.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.rememberCounted
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.Eyebrow
import com.dompetjatah.app.ui.components.StackFrame
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.WalletStack
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * Beranda, ported from `renderHome`.
 *
 * Layout order is the contract: heading, over-budget alert, total-balance card,
 * the wallet stack, then the two recent lists. Beranda always summarises every
 * wallet â€” the wallet filter lives in Laporan only.
 */
@Composable
fun HomeScreen(
    ui: UiState,
    onEditGreeting: () -> Unit,
    onSettings: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenExpense: () -> Unit,
    onOpenIncome: () -> Unit,
    onEditExpense: (String) -> Unit,
    onExpandStack: () -> Unit,
    onPickWallet: (String) -> Unit,
    modifier: Modifier = Modifier,
    stack: StackFrame? = null,
) {
    val state = ui.state
    val budget = ui.budget ?: return
    val allWallets = budget.wallets
    val recentExpenses = state.expenses
        .filter { it.type == TYPE_EXPENSE }
        .sortedByDescending { it.timestamp ?: it.date }
        .take(4)
    val recentIncome = state.expenses
        .filter { it.type == TYPE_INCOME }
        .sortedByDescending { it.timestamp ?: it.date }
        .take(4)
    val spentPercent = budget.totalSpent.toDouble() /
        maxOf(budget.totalBalance + budget.totalSpent - budget.totalIncome, 1L).toDouble()
    val overBudget = allWallets.filter { it.status == "over" }

    Column(modifier.fillMaxWidth()) {
        PageHeading(
            eyebrow = "RINGKASAN DOMPET",
            title = state.greeting.headerOr(),
            subtitle = state.greeting.footerOr(),
            onEditGreeting = onEditGreeting,
            onSettings = onSettings,
        )

        if (overBudget.isNotEmpty()) {
            OverBudgetAlert(overBudget.map { it.name to it.remainingDays })
            Spacer(Modifier.height(Spacing.s4))
        }

        // Side by side in landscape: the summary on the left, the lists on the right.
        TwoPane(
            gap = Spacing.s4,
            first = {
                BalanceCard(
                    // Above the wallet stack in z-order, and the line it may not cross.
                    modifier = Modifier
                        .zIndex(1f)
                        .onGloballyPositioned { card ->
                            stack?.topOf(card)?.let { stack.balanceBottom = it + card.size.height }
                        },
                    totalBalance = budget.totalBalance,
                    remainingDays = budget.remainingDays,
                    walletCount = allWallets.size,
                    expectedExhaustionDate = Dates.short(budget.expectedExhaustionDate),
                    spentPercent = spentPercent,
                )

                Spacer(Modifier.height(Spacing.s4))

                WalletStack(
                    wallets = allWallets,
                    homeWalletId = state.homeWalletId,
                    expanded = ui.showWalletBalances,
                    onOpen = onExpandStack,
                    onPick = onPickWallet,
                    frame = stack,
                )
            },
            second = {
                RecentCard(
                    title = "Pengeluaran terbaru",
                    entries = recentExpenses,
                    ui = ui,
                    emptyTitle = "Belum ada pengeluaran",
                    emptySubtitle = "Catat yang pertama, biar jatahmu terpantau.",
                    emptyAction = "Catat pengeluaran pertama",
                    onEmptyAction = onOpenExpense,
                    onViewAll = onOpenReports,
                    onEdit = onEditExpense,
                )

                Spacer(Modifier.height(Spacing.s3))

                RecentCard(
                    title = "Pemasukan terbaru",
                    entries = recentIncome,
                    ui = ui,
                    emptyTitle = "Belum ada pemasukan",
                    emptySubtitle = "Pemasukan yang kamu catat akan tampil di sini.",
                    emptyAction = "Catat pemasukan pertama",
                    onEmptyAction = onOpenIncome,
                    onViewAll = onOpenReports,
                    onEdit = onEditExpense,
                )
            },
        )
    }
}

@Composable
private fun PageHeading(
    eyebrow: String,
    title: String,
    subtitle: String,
    onEditGreeting: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.s4)) {
        Eyebrow(eyebrow)
        Spacer(Modifier.height(Spacing.s2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.large,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                letterSpacing = (-1.2).sp,
                lineHeight = AppTheme.typography.large.lineHeight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .padding(start = Spacing.s2)
                    .size(44.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .clickable(role = Role.Button, onClick = onEditGreeting)
                    .semantics { contentDescription = "Ubah teks sambutan" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Edit, size = 17.dp, color = colors.green)
            }
        }
        Spacer(Modifier.height(Spacing.s1))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = subtitle,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.foot,
                color = colors.muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .clickable(role = Role.Button, onClick = onSettings)
                    .padding(horizontal = Spacing.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcon.Edit, size = 16.dp, color = colors.green)
                Spacer(Modifier.size(Spacing.s1))
                Text("Atur dompet", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
            }
        }
    }
}

/** "Kamu keluar jatah" warning; one line per wallet, with its own remaining days. */
@Composable
private fun OverBudgetAlert(entries: List<Pair<String, Int>>) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.tintRed)
            .padding(horizontal = Spacing.s3, vertical = Spacing.s3),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(RoundedCornerShape(Radius.pill))
                .background(colors.inkOver),
            contentAlignment = Alignment.Center,
        ) {
            Text("!", style = AppTheme.typography.foot, fontWeight = FontWeight.Bold, color = colors.body)
        }
        Column(Modifier.weight(1f)) {
            entries.forEachIndexed { index, entry ->
                OverBudgetLine(entry.first, entry.second, colors.inkOver)
                if (index < entries.lastIndex) Spacer(Modifier.height(Spacing.s1))
            }
        }
    }
}

@Composable
private fun OverBudgetLine(name: String, days: Int, color: Color) {
    val style = AppTheme.typography.foot
    Row {
        Text("[", style = style, color = color)
        Text(name, style = style, fontWeight = FontWeight.Bold, color = color)
        Text("] Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar ", style = style, color = color)
        Text(days.toString(), style = style, fontWeight = FontWeight.Bold, color = color)
        Text(" hari lagi.", style = style, color = color)
    }
}

/** The green hero card: total balance, coverage, wallets, expected date, progress. */
@Composable
private fun BalanceCard(
    modifier: Modifier,
    totalBalance: Long,
    remainingDays: Int,
    walletCount: Int,
    expectedExhaustionDate: String,
    spentPercent: Double,
) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 178.dp)
            .clip(RoundedCornerShape(Radius.group))
            .background(Color(0xFF26714E))
            .padding(Spacing.s4),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "TOTAL SALDO",
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = Color(0xFFDEEAE4),
            )
            Icon(AppIcon.Wallet, size = 18.dp, color = Color(0xD0FFFFFF))
        }
        Spacer(Modifier.height(Spacing.s5))
        Text(
            text = Money.rupiah(rememberCounted(totalBalance)),
            style = AppTheme.typography.large.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = (-1).sp,
        )
        Spacer(Modifier.height(Spacing.s2))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Color(0xFFB9EDC3)),
            )
            if (remainingDays > 0) {
                Text("Cukup sekitar ", style = AppTheme.typography.foot, color = Color(0xFFDEEAE4))
                Text(
                    "$remainingDays hari lagi",
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            } else {
                Text("Jatah harian sudah terpakai", style = AppTheme.typography.foot, color = Color(0xFFDEEAE4))
            }
        }
        Spacer(Modifier.height(Spacing.s4))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x2AFFFFFF)),
        )
        Spacer(Modifier.height(Spacing.s3))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$walletCount dompet", style = AppTheme.typography.foot, color = Color(0xFFDEEAE4))
            Text(
                "Perkiraan habis $expectedExhaustionDate",
                style = AppTheme.typography.foot,
                color = Color(0xFFDEEAE4),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        Spacer(Modifier.height(Spacing.s3))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x30FFFFFF)),
        ) {
            val remaining = (100 - spentPercent * 100).coerceIn(0.0, 100.0)
            Box(
                Modifier
                    .fillMaxWidth((remaining / 100).toFloat())
                    .height(3.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFC4EBC9)),
            )
        }
    }
}

@Composable
private fun RecentCard(
    title: String,
    entries: List<com.dompetjatah.app.domain.Entry>,
    ui: UiState,
    emptyTitle: String,
    emptySubtitle: String,
    emptyAction: String,
    onEmptyAction: () -> Unit,
    onViewAll: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.sub,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                letterSpacing = (-0.3).sp,
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClick = onViewAll)
                    .padding(horizontal = Spacing.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lihat semua", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
                Icon(AppIcon.Arrow, size = 15.dp, color = colors.green, modifier = Modifier.padding(start = Spacing.s1))
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        if (entries.isEmpty()) {
            EmptyInline(AppIcon.Wallet, emptyTitle, emptySubtitle)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onEmptyAction),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(emptyAction, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
            }
        } else {
            ExpenseList(entries, ui.wallets, onEdit, compact = true)
        }
    }
}
