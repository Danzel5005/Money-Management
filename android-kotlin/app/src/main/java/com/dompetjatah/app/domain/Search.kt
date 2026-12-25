package com.dompetjatah.app.domain

import com.dompetjatah.app.categoryLabel

/** Everything a search can be narrowed by; the defaults narrow nothing. */
data class EntryFilter(
    val query: String = "",
    val type: String = "all",
    val walletId: String = "all",
    /** First and last day, both included; empty is open. */
    val from: String = "",
    val to: String = "",
    val categories: Set<String> = emptySet(),
)

private val AMOUNT = Regex("(rp)?[0-9.,]*[0-9][0-9.,]*")

/** The records that pass every filter, newest first. Each word may match a different field. */
fun searchEntries(entries: List<Entry>, wallets: List<Wallet>, filter: EntryFilter): List<Entry> {
    val names = wallets.associate { it.id to it.name.lowercase() }
    val words = filter.query.lowercase().split(' ').filter { it.isNotBlank() && it != "rp" }
    fun matches(entry: Entry, word: String): Boolean {
        if (AMOUNT.matches(word) && entry.amount.toString().startsWith(word.filter { it.isDigit() })) return true
        val fields = listOf(
            entry.note?.lowercase(),
            entry.category?.lowercase(),
            entry.category?.let { categoryLabel(it).lowercase() },
            names[entry.walletId], names[entry.fromWalletId], names[entry.toWalletId],
        )
        return fields.any { it != null && word in it }
    }
    return entries.filter { entry ->
        (filter.type == "all" || (entry.type == filter.type && entry.isReported)) &&
            (filter.walletId == "all" || filter.walletId in listOf(entry.walletId, entry.fromWalletId, entry.toWalletId)) &&
            (filter.from.isEmpty() || entry.date >= filter.from) &&
            (filter.to.isEmpty() || entry.date <= filter.to) &&
            (filter.categories.isEmpty() || entry.category in filter.categories) &&
            words.all { matches(entry, it) }
    }.sortedByDescending { it.timestamp ?: it.date }
}
