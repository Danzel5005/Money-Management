package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeftoverTest {

    private val today = date(2026, 12, 26)
    private val base = wallet("w1", 750_000, dailyAllowance = 75_000).copy(leftover = Leftover("2026-12-25"))
    private fun spent(day: String, amount: Long, category: String = "Makanan") =
        entry("$day-$amount", amount = amount, date = day, category = category)

    private fun offer(wallet: Wallet, vararg entries: Entry, goals: List<Goal> = emptyList()): LeftoverOffer? {
        val special = listOf("Khusus")
        val budget = calculateWalletsBudget(listOf(wallet), entries.toList(), today, special, goals = goals).wallets.single()
        return leftoverOffer(budget, entries.toList(), special, today)
    }
    private fun allowance(wallet: Wallet, vararg entries: Entry) =
        calculateWalletsBudget(listOf(wallet), entries.toList(), today).dailyAllowance

    @Test
    fun `saving keeps the allowance and adding raises only today's`() {
        val yesterday = spent("2026-12-25", 45_000)
        assertEquals(LeftoverOffer(30_000, 30_000, 1, true), offer(base, yesterday))
        val saved = answerLeftover(base, false, "2026-12-26")
        val added = answerLeftover(base, true, "2026-12-26")
        assertEquals(75_000L, allowance(saved, yesterday))
        assertEquals(105_000L, allowance(added, yesterday))
        // A record corrected afterwards corrects the addition.
        assertEquals(85_000L, allowance(added, yesterday, spent("2026-12-25", 20_000)))
        assertNull(offer(saved, yesterday))
        assertNull(offer(added, yesterday))
        assertEquals(75_000L, calculateWalletsBudget(listOf(added), listOf(yesterday), date(2026, 12, 27)).dailyAllowance)
    }

    @Test
    fun `unanswered days add up and the addition stops at one allowance`() {
        val wallet = base.copy(leftover = Leftover("2026-12-23"))
        val entries = arrayOf(spent("2026-12-23", 45_000), spent("2026-12-24", 45_000), spent("2026-12-25", 45_000))
        assertEquals(LeftoverOffer(90_000, 75_000, 3, false), offer(wallet, *entries))
        assertEquals(150_000L, allowance(answerLeftover(wallet, true, "2026-12-26"), *entries))
        // Eight days ago is out of reach, a day without records and an overspent day say nothing.
        val old = base.copy(leftover = Leftover("2026-12-01"))
        assertNull(offer(old, spent("2026-12-18", 1_000), spent("2026-12-24", 80_000)))
        assertEquals(74_000L, offer(old, spent("2026-12-19", 1_000))!!.total)
    }

    @Test
    fun `the days left take the added allowance off the balance`() {
        val yesterday = entry("y", amount = 45_000, date = "2026-12-25")
        fun days(add: Boolean) = calculateWalletsBudget(
            listOf(answerLeftover(base.copy(amount = 795_000), add, "2026-12-26")), listOf(yesterday), today,
        ).remainingDays
        assertEquals(9, days(false))
        assertEquals(8, days(true))
    }

    @Test
    fun `a topped up day passes on what is left of the bigger allowance`() {
        val added = base.copy(leftover = Leftover("2026-12-25", mapOf("2026-12-25" to "2026-12-24")))
        val entries = arrayOf(spent("2026-12-24", 45_000), spent("2026-12-25", 60_000))
        assertEquals(45_000L, offer(added, *entries)!!.total)
    }

    @Test
    fun `nothing is offered when it is off, without an allowance or before it started`() {
        val yesterday = spent("2026-12-25", 45_000)
        assertNull(offer(base.copy(leftoverMode = LEFTOVER_OFF), yesterday))
        assertNull(offer(base.copy(dailyAllowance = 0), yesterday))
        assertNull(offer(base.copy(leftover = null), yesterday))
        assertEquals(75_000L, offer(base, spent("2026-12-25", 45_000, "Khusus"))!!.total)
    }

    @Test
    fun `a leftover the balance cannot pay is hidden until it can`() {
        // 30.000 left yesterday; today needs 75.000, so adding it takes 105.000.
        val yesterday = spent("2026-12-25", 45_000)
        fun balance(left: Long) = base.copy(amount = left + 45_000)
        assertNull(offer(balance(40_000), yesterday))
        assertNull(offer(balance(104_999), yesterday))
        assertNull(offer(balance(40_000).copy(leftoverMode = LEFTOVER_SHOW), yesterday))
        assertEquals(30_000L, offer(balance(105_000), yesterday)!!.total)
        // Money coming in brings it back.
        val income = entry("in", type = TYPE_INCOME, amount = 65_000, date = "2026-12-26")
        assertEquals(30_000L, offer(balance(40_000), yesterday, income)!!.total)
        // What was spent today no longer has to be covered.
        assertEquals(30_000L, offer(balance(105_000), yesterday, spent("2026-12-26", 50_000))!!.total)
        // Savings inside the wallet do not count.
        val goal = Goal(id = "g", name = "Laptop", target = 500_000, walletId = "w1", separate = false, saved = 10_000)
        assertNull(offer(balance(105_000), yesterday, goals = listOf(goal)))
    }

    @Test
    fun `a clock set back cannot add twice`() {
        val added = answerLeftover(base, true, "2026-12-26")
        assertEquals(added, answerLeftover(added, true, "2026-12-26"))
        assertEquals(added, answerLeftover(added, true, "2026-12-25"))
    }

    @Test
    fun `an update starts with yesterday and the choice survives saving`() {
        val state = AppState(wallets = listOf(base.copy(leftover = null, leftoverMode = LEFTOVER_SHOW)))
        val started = startLeftovers(state, today)!!
        assertEquals("2026-12-25", started.wallets[0].leftover?.from)
        assertNull(startLeftovers(started, today))
        val added = started.wallets[0].let { answerLeftover(it, true, "2026-12-26") }
        val loaded = Wallet.fromJson(org.json.JSONObject(added.toJson().toString()))
        assertEquals(added, loaded)
        assertTrue(loaded.extra.isEmpty())
        assertFalse(state.wallets[0].toJson().has("leftover"))
    }
}
