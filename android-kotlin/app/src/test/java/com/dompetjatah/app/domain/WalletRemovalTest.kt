package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deleting a wallet deletes its money, and never touches anyone else's. */
class WalletRemovalTest {

    private val state = AppState(
        wallets = listOf(
            wallet("cash", 100_000, name = "Cash"),
            wallet("bank", 500_000, name = "Bank"),
        ),
        expenses = listOf(
            entry("e1", walletId = "cash", amount = 10_000),
            entry("e2", type = TYPE_INCOME, walletId = "cash", amount = 5_000),
            entry("e3", walletId = "bank", amount = 50_000),
            entry("t1", type = TYPE_TRANSFER, walletId = null, amount = 20_000, fee = 1_000, fromWalletId = "cash", toWalletId = "bank"),
            entry("f1", walletId = "cash", amount = 1_000, linkedTransferId = "t1"),
        ),
        homeWalletId = "cash",
        reportWalletId = "cash",
    )

    private fun balance(state: AppState, id: String) =
        getWalletBalance(state.wallets.first { it.id == id }, state.expenses)

    @Test
    fun `the balance leaves the total instead of moving to another wallet`() {
        val removal = walletRemoval(state, "cash")!!
        assertEquals(74_000L, removal.balance)
        assertEquals(470_000L, removal.totalAfter)

        val after = removeWallet(state, "cash")
        val total = calculateWalletsBudget(after.wallets, after.expenses, date(2026, 11, 7)).totalBalance
        assertEquals(removal.totalAfter, total)
    }

    @Test
    fun `other wallets keep their balance, transfers included`() {
        val before = balance(state, "bank")
        val after = removeWallet(state, "cash")
        assertEquals(before, balance(after, "bank"))
        assertTrue(after.expenses.any { it.id == "t1" })
        assertEquals(500_000L, after.wallets.single().amount)
    }

    @Test
    fun `its own expenses, incomes and transfer fees go with it`() {
        val removal = walletRemoval(state, "cash")!!
        assertEquals(2, removal.expenses)
        assertEquals(1, removal.incomes)
        assertEquals(1, removal.keptTransfers)
        assertEquals(listOf("e3", "t1"), removeWallet(state, "cash").expenses.map { it.id })
    }

    @Test
    fun `filters that pointed at it fall back to every wallet`() {
        val after = removeWallet(state, "cash")
        assertEquals("all", after.homeWalletId)
        assertEquals("all", after.reportWalletId)
        assertEquals("cash", removeWallet(state, "bank").reportWalletId)
    }

    @Test
    fun `the last wallet can go and leaves nothing behind`() {
        val one = removeWallet(state, "cash")
        assertFalse(walletRemoval(state, "bank")!!.isLast)
        assertTrue(walletRemoval(one, "bank")!!.isLast)
        assertEquals(0, walletRemoval(one, "bank")!!.keptTransfers)
        val none = removeWallet(one, "bank")
        assertTrue(none.wallets.isEmpty())
        assertTrue(none.expenses.isEmpty())
    }

    @Test
    fun `an unknown wallet has nothing to remove`() {
        assertNull(walletRemoval(state, "x"))
        assertEquals(state, removeWallet(state, "x"))
    }
}
