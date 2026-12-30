package com.dompetjatah.app.domain

import com.dompetjatah.app.backup.Backup
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillTest {

    private fun bill(due: String, monthly: Boolean = true, times: Int = 0, paid: List<String> = emptyList(), name: String = "Motor") =
        Bill(id = "b-$name", name = name, amount = 350_000, dueDate = due, monthly = monthly, times = times, paid = paid)

    @Test
    fun `a bill on the 31st falls on the last day of shorter months and comes back`() {
        val bill = bill("2026-12-31")
        assertTrue(bill.isDueOn("2027-01-31"))
        assertTrue(bill.isDueOn("2027-02-28"))
        assertTrue(bill.isDueOn("2027-03-31"))
        assertFalse(bill.isDueOn("2027-03-28"))
        assertFalse(bill.isDueOn("2026-11-30"))
    }

    @Test
    fun `an installment stops after its last month`() {
        val bill = bill("2026-11-05", times = 3)
        assertTrue(bill.isDueOn("2027-01-05"))
        assertFalse(bill.isDueOn("2027-02-05"))
        assertEquals("Cicilan 3 dari 3", bill.progress("2027-01-05"))
    }

    @Test
    fun `the month total counts what is due that month, paid or not, but not receivables`() {
        fun debt(id: String, owed: Boolean) =
            Debt(id = id, name = id, owed = owed, amount = 600_000, date = "2026-10-01", dueDate = "2026-11-30", times = 3)
        val state = AppState(
            bills = listOf(bill("2026-12-31", paid = listOf("2027-02")), bill("2026-12-10", monthly = false, name = "Pajak")),
            debts = listOf(debt("utang", owed = true), debt("piutang", owed = false)),
        )
        assertEquals(0L, state.dueIn("2026-10"))
        assertEquals(200_000L, state.dueIn("2026-11"))
        assertEquals(900_000L, state.dueIn("2026-12"))
        assertEquals(550_000L, state.dueIn("2027-01"))
        assertEquals(350_000L, state.dueIn("2027-02"))
    }

    @Test
    fun `a bill due once has one date`() {
        val bill = bill("2026-12-10", monthly = false)
        assertTrue(bill.isDueOn("2026-12-10"))
        assertFalse(bill.isDueOn("2027-01-10"))
        assertNull(bill.withPaid("2026-12-10", true).nextDue())
        assertNull(bill.progress("2026-12-10"))
    }

    @Test
    fun `the next due date is the oldest unpaid one`() {
        val bill = bill("2026-11-05", times = 3)
        assertEquals("2026-11-05", bill.nextDue())
        assertEquals("2026-11-05", bill.withPaid("2026-12-05", true).nextDue())
        val done = listOf("2026-11-05", "2026-12-05", "2027-01-05").fold(bill) { it, due -> it.withPaid(due, true) }
        assertNull(done.nextDue())
        assertEquals("2027-01-05", done.shownDue())
        assertEquals("2026-12-05", done.withPaid("2026-12-05", false).nextDue())
    }

    @Test
    fun `moving the due day keeps the paid months`() {
        val moved = bill("2026-11-05").withPaid("2026-11-05", true).copy(dueDate = "2026-11-20")
        assertTrue(moved.isPaid("2026-11-20"))
        assertEquals("2026-12-20", moved.nextDue())
    }

    @Test
    fun `reminders cover the day before, the day and the day after, unpaid only`() {
        val bills = listOf(bill("2026-12-25", times = 12))
        assertNull(billNotice(bills, "2026-12-23"))
        assertEquals(BillNotice("Motor: jatuh tempo besok", "Rp350.000 \u00B7 Cicilan 1 dari 12"), billNotice(bills, "2026-12-24"))
        assertEquals("Motor: jatuh tempo hari ini", billNotice(bills, "2026-12-25")?.title)
        assertEquals("Motor: lewat 1 hari", billNotice(bills, "2026-12-26")?.title)
        assertNull(billNotice(bills, "2026-12-27"))
        assertNull(billNotice(listOf(bills[0].withPaid("2026-12-25", true)), "2026-12-25"))
        // Across the new year, and for two bills in one notice.
        val two = listOf(bill("2027-01-01"), bill("2026-12-31", name = "Listrik"))
        assertEquals(
            BillNotice("2 tagihan belum dibayar", "Listrik Rp350.000, jatuh tempo hari ini\nMotor Rp350.000, jatuh tempo besok"),
            billNotice(two, "2026-12-31"),
        )
    }

    @Test
    fun `an unpaid bill of this month lowers the days left and a paid one does not`() {
        val wallets = listOf(wallet("w1", 4_550_000, dailyAllowance = 50_000))
        val spent = entry("a", amount = 50_000, date = "2026-12-05")
        val december = bill("2026-12-10").copy(walletId = "w1")
        fun days(bill: Bill, today: String = "2026-12-05", entries: List<Entry> = listOf(spent.copy(date = today))) =
            calculateWalletsBudget(wallets, entries, Dates.parseKey(today)!!, bills = listOf(bill)).remainingDays

        assertEquals(83, days(december))
        assertEquals(90, days(december.withPaid("2026-12-10", true)))
        // January's payment counts from the first of January, and a late one stays counted.
        assertEquals(83, days(december.withPaid("2026-12-10", true), "2027-01-01"))
        assertEquals(76, days(december, "2027-01-01"))
        assertEquals(90, days(december, "2026-11-30"))
        assertEquals(90, days(december.copy(walletId = null)))
        assertEquals(0L, bill("2026-10-10", times = 2, paid = listOf("2026-10", "2026-11")).owedBy("2027-05-01"))
    }

    @Test
    fun `paying a bill lowers the balance but not today's allowance`() {
        val wallets = listOf(wallet("w1", 1_000_000, dailyAllowance = 50_000))
        val payment = entry("p", amount = 350_000, category = "Tagihan", date = "2026-12-10").copy(kind = KIND_BILL)
        val budget = calculateWalletsBudget(wallets, listOf(payment), date(2026, 12, 10))
        assertEquals(50_000L, budget.remainingToday)
        assertEquals(650_000L, budget.totalBalance)
        assertEquals(350_000L, budget.totalSpent)
        assertEquals(STATUS_SAFE, budget.status)
        assertEquals(payment, Entry.fromJson(JSONObject(payment.toJson().toString())))
    }

    @Test
    fun `deleting its wallet keeps the bill without a wallet`() {
        val state = AppState(wallets = listOf(wallet("w1", 1), wallet("w2", 1)), bills = listOf(bill("2026-12-10").copy(walletId = "w1")))
        assertEquals(listOf<String?>(null), removeWallet(state, "w1").bills.map { it.walletId })
        assertEquals(listOf<String?>("w1"), removeWallet(state, "w2").bills.map { it.walletId })
    }

    @Test
    fun `bills survive saving, a backup and an old document without them`() {
        val state = AppState(
            wallets = listOf(wallet("w1", 1_000_000)),
            bills = listOf(bill("2026-12-05", times = 12, paid = listOf("2026-12")).copy(walletId = "w1", extra = mapOf("warna" to "biru"))),
        )
        val loaded = StateLoader.load(state.toJson().toString()) as LoadResult.Loaded
        assertEquals(state.bills, loaded.state.bills)
        assertTrue(loaded.state.extra.isEmpty())

        val restored = Backup.parse(Backup.serialize(state)) as Backup.ParseResult.Ok
        assertEquals(state.bills, Backup.restoredState(restored.document).bills)

        val old = state.toJson().apply { remove("bills") }
        assertEquals(emptyList<Bill>(), (StateLoader.load(old.toString()) as LoadResult.Loaded).state.bills)
    }

    @Test
    fun `a bill with an unreadable date is left out instead of breaking the document`() {
        val json = JSONObject("""{"bills":[{"id":"x","dueDate":"besok"},{"id":"y","name":"Air","amount":-5,"dueDate":"2026-12-05"}]}""")
        val bills = Bill.listFrom(json)
        assertEquals(listOf("y"), bills.map { it.id })
        assertEquals(0L, bills[0].amount)
    }
}
