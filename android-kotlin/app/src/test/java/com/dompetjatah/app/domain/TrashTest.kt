package com.dompetjatah.app.domain

import com.dompetjatah.app.backup.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashTest {

    private val day = "2026-12-26"

    private fun AppState.balance(id: String) = getWalletBalance(wallets.first { it.id == id }, expenses)

    private fun single(entry: Entry) =
        AppState(wallets = listOf(wallet("w1", 1_000_000, dailyAllowance = 50_000)), expenses = listOf(entry.copy(date = day)))

    private fun transfers() = AppState(
        wallets = listOf(wallet("bca", 1_000_000, name = "BCA"), wallet("gopay", 100_000, name = "GoPay")),
        expenses = listOf(
            entry("t", type = TYPE_TRANSFER, walletId = null, amount = 200_000, fee = 2_500, fromWalletId = "bca", toWalletId = "gopay"),
            entry("f", walletId = "bca", amount = 2_500, category = "Biaya Admin", linkedTransferId = "t"),
        ),
    )

    @Test
    fun `an expense gives its money back or leaves the balance as it is`() {
        val state = single(entry("a", amount = 50_000, category = "Makanan"))
        assertEquals(950_000L, state.balance("w1"))
        assertEquals(1_000_000L, trashEntry(state, "a", false, day)!!.balance("w1"))
        assertEquals(950_000L, trashEntry(state, "a", true, day)!!.balance("w1"))
    }

    @Test
    fun `an income gives its money back or leaves the balance as it is`() {
        val state = single(entry("a", type = TYPE_INCOME, amount = 200_000, category = "Gaji"))
        assertEquals(1_200_000L, state.balance("w1"))
        assertEquals(1_000_000L, trashEntry(state, "a", false, day)!!.balance("w1"))
        assertEquals(1_200_000L, trashEntry(state, "a", true, day)!!.balance("w1"))
    }

    @Test
    fun `a transfer goes with its fee on both sides`() {
        val state = transfers()
        val back = trashEntry(state, "t", false, day)!!
        assertEquals(listOf(1_000_000L, 100_000L), listOf(back.balance("bca"), back.balance("gopay")))
        assertTrue(back.expenses.isEmpty())
        val same = trashEntry(state, "t", true, day)!!
        assertEquals(listOf(797_500L, 300_000L), listOf(same.balance("bca"), same.balance("gopay")))
        assertTrue(same.expenses.all { it.kind == KIND_ADJUSTMENT })
    }

    @Test
    fun `an adjustment is in no total and leaves the allowance alone`() {
        val state = single(entry("a", amount = 50_000, category = "Makanan"))
        val budget = trashEntry(state, "a", true, day)!!.budget(Dates.parseKey(day)!!)
        assertEquals(listOf(0L, 0L, 0L), listOf(budget.totalSpent, budget.totalIncome, budget.spentToday))
        assertEquals(0L, budget.wallets[0].totalSpent)
        // Reconciling down by 30.000 is the same kind of row.
        val matched = state.copy(expenses = state.expenses + adjustment("w1", -30_000, day, "10:00"))
        assertEquals(920_000L, matched.balance("w1"))
        assertEquals(50_000L, matched.budget(Dates.parseKey(day)!!).totalSpent)
        assertEquals(50_000L, matched.budget(Dates.parseKey(day)!!).spentToday)
    }

    @Test
    fun `restoring puts everything back, whichever way it was deleted`() {
        for (state in listOf(transfers(), single(entry("t", amount = 50_000, category = "Makanan")))) {
            for (keep in listOf(true, false)) {
                val restored = restoreEntry(trashEntry(state, "t", keep, day)!!, "t")!!
                assertEquals(state.expenses.toSet(), restored.expenses.toSet())
                assertTrue(restored.trash.isEmpty())
            }
        }
    }

    @Test
    fun `restoring needs a wallet and a category that still exist`() {
        val state = trashEntry(single(entry("a", amount = 1, category = "Kopi")), "a", false, day)!!
        assertEquals("Lainnya", restoreEntry(state, "a")!!.expenses[0].category)
        assertNull(restoreEntry(removeWallet(state, "w1"), "a"))
        // One side of a transfer is enough; its fee belonged to the wallet that is gone.
        val half = restoreEntry(removeWallet(trashEntry(transfers(), "t", false, day)!!, "bca"), "t")!!
        assertEquals(listOf("t"), half.expenses.map { it.id })
        assertEquals(300_000L, half.balance("gopay"))
    }

    @Test
    fun `the trash is emptied after thirty days`() {
        val state = trashEntry(single(entry("a", amount = 1)), "a", false, day)!!
        assertNull(purgeTrash(state, date(2027, 1, 24)))
        assertEquals(1, state.trash[0].daysLeft("2027-01-24"))
        assertTrue(purgeTrash(state, date(2027, 1, 25))!!.trash.isEmpty())
    }

    @Test
    fun `the trash survives saving and a backup`() {
        val state = trashEntry(transfers(), "t", true, day)!!
        val loaded = (StateLoader.load(state.toJson().toString()) as LoadResult.Loaded).state
        assertEquals(state.trash, loaded.trash)
        assertTrue(loaded.extra.isEmpty())
        val restored = Backup.parse(Backup.serialize(state)) as Backup.ParseResult.Ok
        assertEquals(state.trash, restored.document.trash)
        assertTrue(restored.document.extra.isEmpty())
    }
}
