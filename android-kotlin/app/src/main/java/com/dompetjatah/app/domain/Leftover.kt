package com.dompetjatah.app.domain

import java.util.Calendar

/** Unanswered days older than this count as saved. */
const val LEFTOVER_DAYS = 7

const val LEFTOVER_SHOW = "show"
const val LEFTOVER_OFF = "off"

/**
 * What was decided about unspent allowance. Only days are stored; the money is
 * always worked out from the records, so correcting an old day corrects it too.
 */
data class Leftover(
    /** First day not answered yet. */
    val from: String,
    /** Day "Tambah ke hari ini" was tapped, to the first day it covered. */
    val added: Map<String, String> = emptyMap(),
)

/** [days] unspent days worth [total] together; [addable] is what one tap can add. */
data class LeftoverOffer(val total: Long, val addable: Long, val days: Int, val yesterdayOnly: Boolean)

private fun spendingByDay(wallet: Wallet, expenses: List<Entry>): Map<String, List<Entry>> =
    expenses.filter { it.type == TYPE_EXPENSE && it.isReported && it.walletId == wallet.id }.groupBy { it.date }

/** The unspent allowance of each day in [from, day), newest week only. A day without records says nothing. */
private fun unspent(
    wallet: Wallet,
    byDay: Map<String, List<Entry>>,
    special: List<String>,
    from: String,
    day: Calendar,
    extras: Map<String, Long>,
): Map<String, Long> = (LEFTOVER_DAYS downTo 1).map { Dates.addDays(day, -it) }.mapNotNull { date ->
    val key = Dates.key(date)
    val entries = byDay[key]
    if (key < from || entries == null) return@mapNotNull null
    val spent = entries.filter { it.usesAllowance(special) }.sumOf { it.amount }
    val left = getWalletDailyAllowance(wallet, date) + (extras[key] ?: 0L) - spent
    if (left > 0) key to left else null
}.toMap()

/** Extra allowance per day it was added on, at most one normal allowance each. */
fun addedAllowance(wallet: Wallet, expenses: List<Entry>, special: List<String>): Map<String, Long> {
    val added = wallet.leftover?.added.orEmpty()
    if (added.isEmpty()) return emptyMap()
    val byDay = spendingByDay(wallet, expenses)
    val extras = HashMap<String, Long>()
    // Oldest first: a day that was topped up can itself have something left.
    for ((key, from) in added.toSortedMap()) {
        val day = Dates.parseKey(key) ?: continue
        extras[key] = minOf(unspent(wallet, byDay, special, from, day, extras).values.sum(), getWalletDailyAllowance(wallet, day))
    }
    return extras
}

/**
 * What to show on the wallet's card, or null when there is nothing to say. That includes a leftover the
 * free balance cannot pay on top of today's allowance; its days stay open, so it returns with the money.
 */
fun leftoverOffer(budget: WalletBudget, expenses: List<Entry>, special: List<String>, today: Calendar): LeftoverOffer? {
    val wallet = budget.wallet
    val from = wallet.leftover?.from ?: return null
    val allowance = getWalletDailyAllowance(wallet, today)
    if (wallet.leftoverMode == LEFTOVER_OFF || allowance <= 0) return null
    val days = unspent(wallet, spendingByDay(wallet, expenses), special, from, today, addedAllowance(wallet, expenses, special))
    if (days.isEmpty()) return null
    val total = days.values.sum()
    val addable = minOf(total, allowance)
    if (budget.free < budget.remainingToday + addable) return null
    return LeftoverOffer(total, addable, days.size, days.keys.singleOrNull() == Dates.key(Dates.addDays(today, -1)))
}

/** Counting starts with yesterday, so an update does not offer weeks nobody was asked about. */
fun startLeftovers(state: AppState, today: Calendar): AppState? {
    if (state.wallets.all { it.leftover != null }) return null
    val yesterday = Leftover(Dates.key(Dates.addDays(today, -1)))
    return state.copy(wallets = state.wallets.map { if (it.leftover == null) it.copy(leftover = yesterday) else it })
}

/** Closes the open days; with [add] they raise today's allowance. */
fun answerLeftover(wallet: Wallet, add: Boolean, today: String): Wallet {
    val current = wallet.leftover ?: return wallet
    if (current.from >= today) return wallet
    return wallet.copy(leftover = Leftover(today, if (add) current.added + (today to current.from) else current.added))
}
