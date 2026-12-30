package com.dompetjatah.app.domain

/** Everything recorded in one wallet, newest first; a transfer belongs to both its wallets. */
fun walletHistory(entries: List<Entry>, wallets: List<Wallet>, walletId: String, type: String = "all"): List<Entry> =
    searchEntries(entries, wallets, EntryFilter(type = type, walletId = walletId))

/** The bills paid from this wallet, the most urgent first. */
fun walletBills(bills: List<Bill>, walletId: String): List<Bill> = bills.filter { it.walletId == walletId }.byUrgency()

/** The savings goals whose money is in this wallet. */
fun walletGoals(goals: List<Goal>, walletId: String): List<Goal> = goals.filter { it.walletId == walletId }

/** What still has to be paid first, then what is finished. */
fun List<Bill>.byUrgency(): List<Bill> = sortedWith(compareBy({ it.nextDue() == null }, { it.shownDue() }))
