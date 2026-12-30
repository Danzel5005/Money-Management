package com.dompetjatah.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Goal
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.WalletBudget
import com.dompetjatah.app.domain.walletBills
import com.dompetjatah.app.domain.walletGoals
import com.dompetjatah.app.domain.walletHistory
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.ChoiceChip
import com.dompetjatah.app.ui.components.DatedEntries
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.TwoPane
import com.dompetjatah.app.ui.components.WalletHead
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.components.rememberIntro
import com.dompetjatah.app.ui.sheets.GoalProgress
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

/** Records shown at first, and added with every "Tampilkan lagi". */
private const val PAGE = 30

/** The longest word on the action buttons with its icon, in text heights. */
private const val LONGEST_ACTION = 8.5f

/** One wallet on a page of its own: its card as the head, what to do with it, and its records. */
@Composable
fun WalletScreen(
    ui: UiState,
    wallet: WalletBudget,
    onRecord: () -> Unit,
    onTransfer: () -> Unit,
    onReconcile: () -> Unit,
    onEditWallet: () -> Unit,
    onOpenGoal: (String) -> Unit,
    onOpenBill: (id: String, due: String) -> Unit,
    onEditEntry: (String) -> Unit,
    onReport: () -> Unit,
    headModifier: Modifier = Modifier,
) {
    val state = ui.state
    TwoPane(
        gap = Spacing.s4,
        first = {
            WalletHead(wallet, ui.walletLogos[wallet.id], headModifier)
            Spacer(Modifier.height(Spacing.s3))
            Actions(
                listOf(
                    Action(t("Catat"), AppIcon.Edit, onRecord),
                    Action("Transfer", AppIcon.Swap, onTransfer),
                    Action(t("Cocokkan saldo"), AppIcon.Check, onReconcile),
                    Action(t("Ubah dompet"), AppIcon.Wallet, onEditWallet),
                ),
            )
            val goals = remember(state.goals, wallet.id) { walletGoals(state.goals, wallet.id) }
            val bills = remember(state.bills, wallet.id) { walletBills(state.bills, wallet.id) }
            if (goals.isNotEmpty() || bills.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.s4))
                SavingsAndBills(ui, goals, bills, onOpenGoal, onOpenBill)
            }
        },
        second = {
            History(ui, wallet.id, onEditEntry)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onReport),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("Lihat laporan"), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.green)
                Icon(AppIcon.Arrow, size = 15.dp, color = AppTheme.colors.green, modifier = Modifier.padding(start = Spacing.s1))
            }
        },
    )
}

private class Action(val label: String, val icon: AppIcon, val onClick: () -> Unit)

/** Two beside each other, or one per line when large text would break a word. */
@Composable
private fun Actions(actions: List<Action>) = BoxWithConstraints {
    val word = with(LocalDensity.current) { AppTheme.typography.foot.fontSize.toDp() } * LONGEST_ACTION
    val perLine = if (maxWidth / 2 < word) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        for (line in actions.chunked(perLine)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                for (action in line) {
                    SettingsActionButton(action.label, action.onClick, Modifier.weight(1f)) {
                        Icon(action.icon, size = 17.dp, color = AppTheme.colors.green)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTitle(text: String) = Text(
    text,
    modifier = Modifier.semantics { heading() },
    style = AppTheme.typography.body,
    fontWeight = FontWeight.SemiBold,
    color = AppTheme.colors.ink,
)

@Composable
private fun SavingsAndBills(
    ui: UiState,
    goals: List<Goal>,
    bills: List<Bill>,
    onOpenGoal: (String) -> Unit,
    onOpenBill: (id: String, due: String) -> Unit,
) = Card(contentPadding = Spacing.s4) {
    CardTitle(
        when {
            bills.isEmpty() -> t("Target tabungan")
            goals.isEmpty() -> t("Tagihan dan cicilan")
            else -> t("Tabungan dan tagihan")
        },
    )
    Spacer(Modifier.height(Spacing.s2))
    goals.forEachIndexed { index, goal ->
        if (index > 0) Hairline()
        Column(
            Modifier
                .fillMaxWidth()
                .pressClickable(onClick = { onOpenGoal(goal.id) })
                .padding(vertical = Spacing.s2),
        ) {
            Text(goal.name, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
            Spacer(Modifier.height(Spacing.s1))
            GoalProgress(ui, goal)
        }
    }
    if (goals.isNotEmpty() && bills.isNotEmpty()) Hairline()
    BillList(bills.map { it to it.shownDue() }, ui.todayKey, onOpenBill)
}

@Composable
private fun History(ui: UiState, walletId: String, onEdit: (String) -> Unit) {
    var type by rememberSaveable(walletId) { mutableStateOf("all") }
    var limit by rememberSaveable(walletId) { mutableIntStateOf(PAGE) }
    val all = remember(ui.expenses, ui.wallets, walletId, type) { walletHistory(ui.expenses, ui.wallets, walletId, type) }
    val shown = remember(all, limit) { all.take(limit) }
    val intro = rememberIntro(walletId)
    Card(contentPadding = Spacing.s4) {
        CardTitle(t("Riwayat dompet ini"))
        Spacer(Modifier.height(Spacing.s2))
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
        if (all.isEmpty()) {
            EmptyInline(
                AppIcon.Wallet,
                when (type) {
                    TYPE_EXPENSE -> t("Belum ada pengeluaran")
                    TYPE_INCOME -> t("Belum ada pemasukan")
                    TYPE_TRANSFER -> t("Belum ada transfer")
                    else -> t("Belum ada transaksi")
                },
                t("Catatan di dompet ini akan tampil di sini."),
            )
        } else {
            DatedEntries(shown, all, type, ui.wallets, onEdit, intro, oneWallet = true)
        }
        if (all.size > shown.size) {
            Spacer(Modifier.height(Spacing.s3))
            OutlineButton(t("Tampilkan {0} lagi", minOf(PAGE, all.size - shown.size)), { limit += PAGE })
        }
    }
}
