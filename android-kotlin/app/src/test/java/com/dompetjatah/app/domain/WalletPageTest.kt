package com.dompetjatah.app.domain

import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.keepWallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the page of one wallet shows, and when it closes. */
class WalletPageTest {
    private val wallets = listOf("a", "b", "c").map { wallet(it, amount = 100_000, name = it.uppercase()) }

    private fun entry(id: String, type: String, day: Int, wallet: String? = null, from: String? = null, to: String? = null) = Entry(
        id = id, type = type, walletId = wallet, amount = 1_000, category = if (type == TYPE_TRANSFER) null else "Lainnya", note = null,
        date = "2026-12-%02d".format(day), time = "10:00", timestamp = "2026-12-%02dT10:00:00".format(day), fromWalletId = from, toWalletId = to,
    )

    private val entries = listOf(
        entry("spent", TYPE_EXPENSE, 1, wallet = "a"),
        entry("got", TYPE_INCOME, 2, wallet = "a"),
        entry("sent", TYPE_TRANSFER, 3, from = "a", to = "b"),
        entry("received", TYPE_TRANSFER, 4, from = "c", to = "a"),
        entry("elsewhere", TYPE_TRANSFER, 5, from = "b", to = "c"),
        entry("other", TYPE_EXPENSE, 6, wallet = "b"),
    )

    private fun ids(type: String = "all") = walletHistory(entries, wallets, "a", type).map { it.id }

    @Test
    fun `history holds this wallet only, newest first`() {
        assertEquals(listOf("received", "sent", "got", "spent"), ids())
        assertEquals(listOf("spent"), ids(TYPE_EXPENSE))
        assertEquals(listOf("got"), ids(TYPE_INCOME))
    }

    @Test
    fun `a transfer shows on both its wallets and on no other`() {
        assertEquals(listOf("received", "sent"), ids(TYPE_TRANSFER))
        assertEquals(listOf("elsewhere", "sent"), walletHistory(entries, wallets, "b", TYPE_TRANSFER).map { it.id })
    }

    @Test
    fun `bills of this wallet come most urgent first and finished ones last`() {
        fun bill(id: String, due: String, wallet: String?, paid: List<String> = emptyList()) =
            Bill(id = id, name = id, amount = 1_000, dueDate = due, monthly = false, paid = paid, walletId = wallet)
        val bills = listOf(
            bill("done", "2026-01-01", "a", paid = listOf("2026-01")),
            bill("late", "2027-02-01", "a"),
            bill("soon", "2027-01-05", "a"),
            bill("other", "2027-01-01", "b"),
            bill("none", "2027-01-01", null),
        )
        assertEquals(listOf("soon", "late", "done"), walletBills(bills, "a").map { it.id })
        assertTrue(walletBills(bills, "c").isEmpty())
    }

    @Test
    fun `savings show whether they are set aside in the wallet or are the wallet`() {
        val goals = listOf(
            Goal("in", "HP", 1_000, walletId = "a", separate = false, saved = 10),
            Goal("own", "Rumah", 1_000, walletId = "b", separate = true),
        )
        assertEquals(listOf("in"), walletGoals(goals, "a").map { it.id })
        assertEquals(listOf("own"), walletGoals(goals, "b").map { it.id })
    }

    @Test
    fun `the page closes when its wallet is deleted and stays when another one is`() {
        val state = AppState(wallets = wallets, expenses = entries)
        val open = UiState(state = state, openWallet = "a")
        assertEquals("a", open.copy(state = removeWallet(state, "b")).keepWallet().openWallet)
        assertNull(open.copy(state = removeWallet(state, "a")).keepWallet().openWallet)
    }
}
