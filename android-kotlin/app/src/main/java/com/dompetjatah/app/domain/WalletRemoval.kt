package com.dompetjatah.app.domain

/** What deleting one wallet takes with it, counted before anything is written. */
data class WalletRemoval(
    val balance: Long,
    val expenses: Int,
    val incomes: Int,
    /** Transfers shared with a wallet that stays; those records are kept. */
    val keptTransfers: Int,
    /** Money left across every other wallet once this one is gone. */
    val totalAfter: Long,
    val isLast: Boolean,
    /** Savings goals that live in this wallet and go with it. */
    val goals: List<String> = emptyList(),
)

fun walletRemoval(state: AppState, walletId: String): WalletRemoval? {
    val wallet = state.wallets.firstOrNull { it.id == walletId } ?: return null
    val others = state.wallets.filter { it.id != walletId }
    val own = state.expenses.filter { it.type != TYPE_TRANSFER && it.walletId == walletId }
    return WalletRemoval(
        balance = getWalletBalance(wallet, state.expenses),
        expenses = own.count { it.type == TYPE_EXPENSE },
        incomes = own.count { it.type == TYPE_INCOME },
        keptTransfers = state.expenses.count { it.type == TYPE_TRANSFER && it.touches(walletId) && it.touchesAny(others) },
        totalAfter = others.sumOf { getWalletBalance(it, state.expenses) },
        isLast = others.isEmpty(),
        goals = state.goals.filter { it.walletId == walletId }.map { it.name },
    )
}

/**
 * The document without the wallet, its balance and its own expenses and incomes.
 *
 * A transfer with a wallet that stays is that wallet's history too: dropping it
 * would change the other wallet's balance, so it is kept and shown with "Dompet
 * dihapus" on the missing side. It goes once neither side exists any more.
 */
fun removeWallet(state: AppState, walletId: String): AppState {
    val left = state.wallets.filter { it.id != walletId }
    return state.copy(
        wallets = left,
        expenses = state.expenses.filter { entry ->
            if (entry.type == TYPE_TRANSFER) !entry.touches(walletId) || entry.touchesAny(left)
            else entry.walletId != walletId
        },
        bills = state.bills.map { if (it.walletId == walletId) it.copy(walletId = null) else it },
        goals = state.goals.filter { it.walletId != walletId },
        homeWalletId = if (state.homeWalletId == walletId) "all" else state.homeWalletId,
        reportWalletId = if (state.reportWalletId == walletId) "all" else state.reportWalletId,
    )
}

private fun Entry.touches(walletId: String) = fromWalletId == walletId || toWalletId == walletId

private fun Entry.touchesAny(wallets: List<Wallet>) = wallets.any { touches(it.id) }
