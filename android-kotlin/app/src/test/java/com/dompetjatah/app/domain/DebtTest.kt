package com.dompetjatah.app.domain

import com.dompetjatah.app.backup.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtTest {

    private val day = "2026-12-26"
    private val start = AppState(wallets = listOf(wallet("bca", 1_000_000, dailyAllowance = 50_000, name = "BCA")))
    private val budi = Debt("d", "Budi", owed = true, amount = 500_000, date = day)
    private val sari = Debt("s", "Sari", owed = false, amount = 200_000, date = day)

    private fun AppState.balance() = getWalletBalance(wallets[0], expenses)
    private fun AppState.debt(id: String) = debts.first { it.id == id }
    private fun pay(id: String, amount: Long) = DebtPayment(id, amount, day)

    @Test
    fun `borrowing, paying back and lending move the balance and what is left`() {
        val borrowed = saveDebt(start, budi, "bca", "10:00")
        assertEquals(listOf(1_500_000L, 500_000L), listOf(borrowed.balance(), borrowed.debt("d").left))
        val part = payDebt(borrowed, "d", pay("p", 200_000), "bca", "10:00")!!
        assertEquals(listOf(1_300_000L, 300_000L), listOf(part.balance(), part.debt("d").left))
        val outside = saveDebt(start, budi, null, "10:00")
        assertEquals(listOf(1_000_000L, 500_000L), listOf(outside.balance(), outside.debt("d").left))
        val lent = saveDebt(start, sari, "bca", "10:00")
        assertEquals(listOf(800_000L, 200_000L), listOf(lent.balance(), lent.debt("s").left))
        val back = payDebt(lent, "s", pay("q", 200_000), "bca", "10:00")!!
        assertEquals(listOf(1_000_000L, 0L), listOf(back.balance(), back.debt("s").left))
        assertEquals(borrowed, removePayment(part, "d", "p"))
    }

    @Test
    fun `it is in no total and takes nothing from the allowance`() {
        val state = saveDebt(saveDebt(start, sari, "bca", "10:00"), budi, "bca", "10:00")
        val budget = state.budget(Dates.parseKey(day)!!)
        assertEquals(listOf(0L, 0L, 0L), listOf(budget.totalSpent, budget.totalIncome, budget.spentToday))
    }

    @Test
    fun `changing it changes its record and nothing twice`() {
        val state = payDebt(saveDebt(start, budi, "bca", "10:00"), "d", pay("p", 200_000), "bca", "11:00")!!
        val changed = saveDebt(state, state.debt("d").copy(name = "Budi S", amount = 600_000), "bca", "12:00")
        assertEquals(1_400_000L, changed.balance())
        assertEquals(listOf("Budi S", "Budi S"), changed.expenses.map { it.note })
        assertEquals("10:00", changed.expenses.first { it.id == "d" }.time)
        assertEquals(800_000L, saveDebt(state, state.debt("d"), null, "12:00").balance())
    }

    @Test
    fun `payments stop at what is left and at the balance`() {
        val state = saveDebt(start, budi, "bca", "10:00")
        assertNull(paymentProblem(state, budi, pay("p", 500_000), "bca"))
        assertNotNull(paymentProblem(state, budi, pay("p", 500_001), "bca"))
        assertNotNull(paymentProblem(state, budi.copy(amount = 9_000_000), pay("p", 1_500_001), "bca"))
        assertNull(paymentProblem(state, budi.copy(amount = 9_000_000), pay("p", 1_500_001), null))
        assertNotNull(debtProblem(start, sari.copy(amount = 1_000_001), "bca"))
        assertNull(debtProblem(start, sari.copy(amount = 1_000_001), null))
        assertNotNull(debtProblem(start, budi.copy(amount = 100, payments = listOf(pay("p", 200))), null))
        assertNotNull(debtProblem(start, budi.copy(times = 3), null))
    }

    @Test
    fun `instalments follow the schedule and the last takes the rest`() {
        val debt = Debt("d", "Bank", owed = true, amount = 1_000_000, date = day, dueDate = "2027-01-31", times = 3)
        assertEquals(333_333L, debt.nextAmount)
        assertEquals("2027-01-31", debt.asBill()!!.nextDue())
        val once = debt.copy(payments = listOf(pay("1", 333_333)))
        assertEquals("2027-02-28", once.asBill()!!.nextDue())
        val more = once.copy(payments = once.payments + pay("2", 400_000))
        assertEquals("2027-03-31", more.asBill()!!.nextDue())
        assertEquals(266_667L, more.nextAmount)
        assertNull(more.copy(payments = more.payments + pay("3", 266_667)).asBill()!!.nextDue())
    }

    @Test
    fun `a due date is reminded until it is paid`() {
        val due = start.copy(debts = listOf(budi.copy(dueDate = "2026-12-27"), sari))
        assertEquals(listOf("Utang ke Budi"), due.dues.map { it.name })
        assertEquals("Utang ke Budi: jatuh tempo besok", billNotice(due.dues, day)!!.title)
        val paid = due.copy(debts = listOf(budi.copy(dueDate = "2026-12-27", payments = listOf(pay("p", 500_000)))))
        assertNull(billNotice(paid.dues, day))
    }

    @Test
    fun `deleting takes every record to the trash and restoring brings all of it back`() {
        val state = payDebt(saveDebt(start, budi, "bca", "10:00"), "d", pay("p", 200_000), "bca", "11:00")!!
        val gone = trashDebt(state, "d", day)!!
        assertEquals(1_000_000L, gone.balance())
        assertTrue(gone.debts.isEmpty() && gone.expenses.isEmpty())
        assertEquals(state.copy(trash = emptyList()), restoreEntry(gone, "d"))
        val outside = saveDebt(start, budi, null, "10:00")
        val trashed = trashDebt(outside, "d", day)!!
        assertEquals(500_000L, trashed.trash[0].main.amount)
        assertEquals(outside, restoreEntry(trashed, "d"))
    }

    @Test
    fun `the debt outlives its wallet and survives a backup`() {
        val state = payDebt(saveDebt(start, budi.copy(dueDate = "2027-01-26"), "bca", "10:00"), "d", pay("p", 200_000), "bca", "11:00")!!
        val left = removeWallet(state, "bca")
        assertEquals(300_000L, left.debt("d").left)
        assertTrue(left.expenses.isEmpty())
        for (saved in listOf(state, trashDebt(state, "d", day)!!, trashDebt(left, "d", day)!!)) {
            val restored = (Backup.parse(Backup.serialize(saved)) as Backup.ParseResult.Ok).document
            assertEquals(listOf(saved.debts, saved.expenses, saved.trash), listOf(restored.debts, restored.expenses, restored.trash))
            assertTrue(restored.extra.isEmpty())
        }
        val loaded = (StateLoader.load(state.toJson().toString()) as LoadResult.Loaded).state
        assertEquals(state.debts, loaded.debts)
        assertTrue(loaded.extra.isEmpty())
    }
}
