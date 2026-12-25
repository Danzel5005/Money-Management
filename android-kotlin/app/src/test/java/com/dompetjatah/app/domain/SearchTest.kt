package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {

    private val wallets = listOf(wallet("bca", 0, name = "BCA"), wallet("gopay", 0, name = "GoPay"))
    private val entries = listOf(
        entry("kopi", walletId = "bca", amount = 50_000, category = "Makanan", date = "2026-12-01").copy(note = "Kopi susu"),
        entry("bus", walletId = "gopay", amount = 5_000, category = "Transportasi", date = "2026-12-10"),
        entry("gaji", type = TYPE_INCOME, walletId = "bca", amount = 4_000_000, category = "Gaji", date = "2026-12-20"),
        entry("pindah", type = TYPE_TRANSFER, walletId = null, amount = 200_000, fromWalletId = "bca", toWalletId = "gopay", date = "2026-12-21"),
        adjustment("bca", -7_000, "2026-12-22", null).copy(id = "cocok"),
    )

    private fun find(filter: EntryFilter) = searchEntries(entries, wallets, filter).map { it.id }

    @Test
    fun `words look in the note, category, wallet and amount`() {
        assertEquals(listOf("cocok", "pindah", "gaji", "bus", "kopi"), find(EntryFilter()))
        assertEquals(listOf("kopi"), find(EntryFilter("KOPI")))
        assertEquals(listOf("bus"), find(EntryFilter("transp")))
        assertEquals(listOf("pindah", "bus"), find(EntryFilter("gopay")))
        for (amount in listOf("50000", "50.000", "Rp50.000", "Rp 50.000")) assertEquals(listOf("kopi"), find(EntryFilter(amount)))
        assertEquals(listOf("kopi"), find(EntryFilter("susu bca")))
        assertEquals(emptyList<String>(), find(EntryFilter("susu gopay")))
    }

    @Test
    fun `each filter narrows on its own`() {
        assertEquals(listOf("bus", "kopi"), find(EntryFilter(type = TYPE_EXPENSE)))
        assertEquals(listOf("pindah"), find(EntryFilter(type = TYPE_TRANSFER)))
        assertEquals(listOf("pindah", "bus"), find(EntryFilter(walletId = "gopay")))
        assertEquals(listOf("gaji", "bus"), find(EntryFilter(from = "2026-12-10", to = "2026-12-20")))
        assertEquals(listOf("gaji", "kopi"), find(EntryFilter(categories = setOf("Gaji", "Makanan"))))
    }

    @Test
    fun `filters combine and may leave nothing`() {
        assertEquals(
            listOf("kopi"),
            find(EntryFilter("kopi", TYPE_EXPENSE, "bca", "2026-12-01", "2026-12-01", setOf("Makanan"))),
        )
        assertEquals(emptyList<String>(), find(EntryFilter("kopi", from = "2026-12-02")))
    }
}
