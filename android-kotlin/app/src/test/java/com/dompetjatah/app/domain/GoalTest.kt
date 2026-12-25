package com.dompetjatah.app.domain

import com.dompetjatah.app.backup.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTest {

    private val today = date(2026, 12, 26)
    private val inside = Goal("g", "Liburan", 6_000_000, "bca", separate = false, saved = 200_000)
    private val state = AppState(
        wallets = listOf(wallet("bca", 1_000_000, dailyAllowance = 50_000, name = "BCA"), wallet("tabung", 0, dailyAllowance = 0, name = "Tabungan")),
    )

    @Test
    fun `money set aside stays in the balance but not in the days`() {
        val before = state.budget(today).wallets[0]
        val after = state.copy(goals = listOf(inside)).budget(today).wallets[0]
        assertEquals(1_000_000L, after.balance)
        assertEquals(200_000L, after.setAside)
        assertEquals(listOf(19, 15), listOf(before.remainingDays, after.remainingDays))
        // The same money moved to a wallet of its own gives the same days.
        val moved = state.copy(
            expenses = listOf(entry("t", type = TYPE_TRANSFER, walletId = null, amount = 200_000, fromWalletId = "bca", toWalletId = "tabung")),
            goals = listOf(inside.copy(walletId = "tabung", separate = true, saved = 0)),
        )
        assertEquals(800_000L, moved.budget(today).wallets[0].balance)
        assertEquals(15, moved.budget(today).wallets[0].remainingDays)
        assertEquals(200_000L, moved.goals[0].collected(moved))
    }

    @Test
    fun `a wallet with only savings left is empty`() {
        val saved = state.copy(goals = listOf(inside.copy(saved = 980_000)))
        val wallet = saved.budget(today).wallets[0]
        assertEquals(STATUS_EMPTY, wallet.status)
        assertEquals(20_000L, getWalletDisplay(wallet).amount)
        assertEquals(0L, freeBalance(balance = 100, setAside = 500))
        assertEquals(-50L, freeBalance(balance = -50, setAside = 500))
        assertEquals(-50L, freeBalance(balance = -50, setAside = 0))
    }

    @Test
    fun `spending into savings is counted for the warning`() {
        val saved = state.copy(goals = listOf(inside))
        assertEquals(0L, savingsUsed(saved, "bca", 1_000_000, 800_000))
        assertEquals(50_000L, savingsUsed(saved, "bca", 1_000_000, 850_000))
        assertEquals(0L, savingsUsed(state, "bca", 1_000_000, 850_000))
    }

    @Test
    fun `the monthly suggestion follows the deadline`() {
        assertEquals(800_000L, monthlySuggestion(6_000_000, 1_200_000, "2027-06-26", today))
        assertEquals(960_000L, monthlySuggestion(6_000_000, 1_200_000, "2027-06-25", today))
        assertEquals(4_800_000L, monthlySuggestion(6_000_000, 1_200_000, "2026-12-26", today))
        assertNull(monthlySuggestion(6_000_000, 1_200_000, "2026-12-25", today))
        assertNull(monthlySuggestion(6_000_000, 1_200_000, null, today))
        assertNull(monthlySuggestion(6_000_000, 6_000_000, "2027-06-26", today))
    }

    @Test
    fun `more than the free balance, or a shared savings wallet, is refused`() {
        val saved = state.copy(goals = listOf(inside))
        assertNull(goalProblem(saved, inside.copy(saved = 1_000_000)))
        assertNotNull(goalProblem(saved, inside.copy(saved = 1_000_001)))
        assertNotNull(goalProblem(saved, inside.copy(id = "h", saved = 800_001)))
        assertNotNull(goalProblem(saved, inside.copy(saved = -1)))
        assertNotNull(goalProblem(saved, Goal("h", "HP", 1, "bca", separate = true)))
        assertNotNull(goalProblem(state.copy(goals = listOf(inside.copy(walletId = "tabung", separate = true))), Goal("h", "HP", 1, "tabung", separate = false)))
        // Already spent into: taking money back or renaming still works.
        val short = saved.copy(expenses = listOf(entry("e", walletId = "bca", amount = 950_000)))
        assertNull(goalProblem(short, inside.copy(name = "Bali", saved = 100_000)))
    }

    @Test
    fun `goals go with their wallet and survive a backup`() {
        val saved = state.copy(goals = listOf(inside, inside.copy(id = "h", walletId = "tabung", separate = true, deadline = "2027-06-26")))
        assertEquals(listOf("Liburan"), walletRemoval(saved, "bca")!!.goals)
        assertEquals(listOf("h"), removeWallet(saved, "bca").goals.map { it.id })
        val restored = (Backup.parse(Backup.serialize(saved)) as Backup.ParseResult.Ok).document
        assertEquals(saved.goals, restored.goals)
        assertTrue(restored.extra.isEmpty())
        val loaded = (StateLoader.load(saved.toJson().toString()) as LoadResult.Loaded).state
        assertEquals(saved.goals, loaded.goals)
        assertTrue(loaded.extra.isEmpty())
    }
}
