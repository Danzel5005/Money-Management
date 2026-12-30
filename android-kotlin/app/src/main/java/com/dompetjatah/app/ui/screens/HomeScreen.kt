package com.dompetjatah.app.ui.screens

import com.dompetjatah.app.t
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.leftoverOffer
import com.dompetjatah.app.domain.moneyLeft
import com.dompetjatah.app.domain.start
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.WalletBudget
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.Intro
import com.dompetjatah.app.ui.components.RollingAmount
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.ExpenseList
import com.dompetjatah.app.ui.components.PageHeading
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.WalletSlider
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.HeroGreen
import com.dompetjatah.app.ui.theme.HeroTrack
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * Beranda, ported from `renderHome`.
 *
 * Layout order is the contract: heading, over-budget alert, total-balance card,
 * the wallet slider, then the two recent lists. Beranda always summarises every
 * wallet, the wallet filter lives in Laporan only.
 */
@Composable
fun HomeScreen(
    ui: UiState,
    onEditGreeting: () -> Unit,
    onViewAll: (String) -> Unit,
    onOpenExpense: () -> Unit,
    onOpenIncome: () -> Unit,
    onEditExpense: (String) -> Unit,
    onOpenWallet: (String) -> Unit,
    onLeftover: (walletId: String, add: Boolean) -> Unit,
    intro: Intro,
    modifier: Modifier = Modifier,
) {
    val state = ui.state
    val budget = ui.budget ?: return
    val allWallets = budget.wallets
    val recentExpenses = state.expenses
        .filter { it.type == TYPE_EXPENSE && it.isReported }
        .sortedByDescending { it.timestamp ?: it.date }
        .take(4)
    val recentIncome = state.expenses
        .filter { it.type == TYPE_INCOME && it.isReported }
        .sortedByDescending { it.timestamp ?: it.date }
        .take(4)
    val offers = remember(state, budget, ui.todayKey) {
        allWallets.mapNotNull { wallet ->
            leftoverOffer(wallet, state.expenses, state.categories.specialExpense, Dates.now())?.let { wallet.id to it }
        }.toMap()
    }
    val percentStart = state.percentReset.start(Dates.now())
    val remaining = remember(state, budget, percentStart) { state.moneyLeft(budget.totalBalance, percentStart) }
    val overBudget = allWallets.filter { it.status == "over" }

    Column(modifier.fillMaxWidth()) {
        PageHeading(state.greeting.headerOr(), state.greeting.footerOr()) {
            Box(
                modifier = Modifier
                    .padding(start = Spacing.s2)
                    .size(48.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .pressClickable(onClick = onEditGreeting)
                    .semantics { contentDescription = t("Ubah teks sambutan") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Edit, size = 18.dp, color = AppTheme.colors.text3)
            }
        }

        if (overBudget.isNotEmpty()) {
            OverBudgetAlert(overBudget)
            Spacer(Modifier.height(Spacing.s4))
        }

        // Side by side in landscape: the summary on the left, the lists on the right.
        TwoPane(
            gap = Spacing.s4,
            first = {
                BalanceCard(
                    totalBalance = budget.totalBalance,
                    remainingDays = budget.remainingDays,
                    expectedExhaustionDate = Dates.short(budget.expectedExhaustionDate),
                    remaining = remaining,
                    since = Dates.short(Dates.parseKey(percentStart) ?: Dates.now()),
                )

                Spacer(Modifier.height(Spacing.s6))

                WalletSlider(allWallets, onOpenWallet, offers, ui.walletLogos, onLeftover)

                Spacer(Modifier.height(Spacing.s2))
            },
            second = {
                RecentCard(
                    title = t("Pengeluaran terbaru"),
                    entries = recentExpenses,
                    intro = intro,
                    introFrom = 0,
                    ui = ui,
                    emptyIcon = AppIcon.Out,
                    emptyTitle = t("Belum ada pengeluaran"),
                    emptySubtitle = t("Catat yang pertama, biar jatahmu terpantau."),
                    emptyAction = t("Catat pengeluaran pertama"),
                    onEmptyAction = onOpenExpense,
                    onViewAll = { onViewAll(TYPE_EXPENSE) },
                    onEdit = onEditExpense,
                )

                Spacer(Modifier.height(Spacing.s3))

                RecentCard(
                    title = t("Pemasukan terbaru"),
                    entries = recentIncome,
                    intro = intro,
                    introFrom = recentExpenses.size,
                    ui = ui,
                    emptyIcon = AppIcon.In,
                    emptyTitle = t("Belum ada pemasukan"),
                    emptySubtitle = t("Pemasukan yang kamu catat akan tampil di sini."),
                    emptyAction = t("Catat pemasukan pertama"),
                    onEmptyAction = onOpenIncome,
                    onViewAll = { onViewAll(TYPE_INCOME) },
                    onEdit = onEditExpense,
                )
            },
        )
    }
}

/** "Kamu keluar jatah" warning; one line per wallet, with its own remaining days. */
@Composable
private fun OverBudgetAlert(entries: List<WalletBudget>) {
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
                OverBudgetLine(entry, colors.inkOver)
                if (index < entries.lastIndex) Spacer(Modifier.height(Spacing.s1))
            }
        }
    }
}

@Composable
private fun OverBudgetLine(wallet: WalletBudget, color: Color) {
    // One paragraph, so it wraps like a sentence instead of squeezing the last words.
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(wallet.name) }
            append(t(" sudah keluar jatah hari ini. "))
            if (wallet.remainingDays > 0) {
                append(t("Sisa saldo cukup sekitar "))
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t("{0} hari", wallet.remainingDays)) }
                append(t(" lagi."))
            } else {
                append(if (wallet.balance > 0) t("Sisa saldo hanya cukup untuk hari ini.") else t("Saldonya sudah habis."))
            }
        },
        style = AppTheme.typography.foot,
        color = color,
    )
}

/** The green hero card: total balance, how long it lasts, and how much of it is left. */
@Composable
private fun BalanceCard(
    totalBalance: Long,
    remainingDays: Int,
    expectedExhaustionDate: String,
    remaining: Float,
    since: String,
) {
    val dim = AppTheme.colors.inkOnGreenDim
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.group))
            .background(HeroGreen)
            .padding(Spacing.s5),
    ) {
        Text(t("Total saldo"), style = AppTheme.typography.sub, fontWeight = FontWeight.Medium, color = dim)
        Spacer(Modifier.height(Spacing.s1))
        RollingAmount(
            amount = totalBalance,
            style = AppTheme.typography.large,
            color = Color.White,
            maxLines = Int.MAX_VALUE,
        )
        Spacer(Modifier.height(Spacing.s1))
        Text(
            text = buildAnnotatedString {
                if (remainingDays > 0) {
                    append(t("Cukup sekitar "))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(t("{0} hari", remainingDays)) }
                    append(t(" lagi, sampai {0}", expectedExhaustionDate))
                } else {
                    append(if (totalBalance > 0) t("Hanya cukup untuk hari ini") else t("Saldo sudah habis"))
                }
            },
            style = AppTheme.typography.sub,
            color = dim,
        )
        Spacer(Modifier.height(Spacing.s5))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(Radius.pill))
                .background(HeroTrack),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(remaining)
                    .height(6.dp)
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Color.White),
            )
        }
        Spacer(Modifier.height(Spacing.s2))
        Text(
            t("Tersisa {0}% sejak {1}", (remaining * 100).toInt(), since),
            style = AppTheme.typography.foot,
            color = dim,
        )
    }
}

@Composable
private fun RecentCard(
    title: String,
    entries: List<com.dompetjatah.app.domain.Entry>,
    intro: Intro,
    introFrom: Int,
    ui: UiState,
    emptyIcon: AppIcon,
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
                modifier = Modifier.weight(1f).semantics { heading() },
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = t("Lihat semua {0}", title.lowercase()), onClick = onViewAll)
                    .padding(horizontal = Spacing.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("Lihat semua"), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
                Icon(AppIcon.Arrow, size = 15.dp, color = colors.green, modifier = Modifier.padding(start = Spacing.s1))
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        if (entries.isEmpty()) {
            EmptyInline(emptyIcon, emptyTitle, emptySubtitle)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onEmptyAction),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(emptyAction, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
            }
        } else {
            ExpenseList(entries, ui.wallets, onEdit, compact = true, intro = intro, introFrom = introFrom)
        }
    }
}
