package com.dompetjatah.app.domain

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one-time migration. These tests exist because a wrong read here shows the
 * user an empty app, which is the only failure the rewrite must never have.
 */
class NormaliseTest {

    private fun legacyDocument(notifications: JSONObject? = null, greeting: JSONObject? = null): JSONObject {
        val json = JSONObject()
            .put(
                "wallets",
                JSONArray().put(
                    JSONObject()
                        .put("id", "w1")
                        .put("name", "Dompet Utama")
                        .put("amount", 3_000_000)
                        .put("dailyAllowance", 100_000)
                        .put("startDate", "2026-11-01"),
                ),
            )
            .put(
                "expenses",
                JSONArray().put(
                    JSONObject()
                        .put("id", "e1")
                        .put("type", "expense")
                        .put("walletId", "w1")
                        .put("amount", 17_500)
                        .put("category", "Makanan")
                        .put("date", "2026-12-17")
                        .put("time", "15:12"),
                ),
            )
            .put(
                "categories",
                JSONObject()
                    .put("expense", JSONArray(listOf("Makanan", "Lainnya")))
                    .put("income", JSONArray(listOf("Gaji", "Lainnya")))
                    .put("specialExpense", JSONArray()),
            )
        if (notifications != null) json.put("notifications", notifications)
        if (greeting != null) json.put("greeting", greeting)
        return json
    }

    @Test
    fun `migration keeps the wallet and its records exactly`() {
        val state = Normalise.normaliseState(legacyDocument())

        assertEquals(1, state.wallets.size)
        assertEquals("Dompet Utama", state.wallets[0].name)
        assertEquals(3_000_000L, state.wallets[0].amount)
        assertEquals(100_000L, state.wallets[0].dailyAllowance)
        assertEquals(1, state.expenses.size)
        assertEquals(17_500L, state.expenses[0].amount)
        assertEquals("2026-12-17", state.expenses[0].date)
        assertEquals("15:12", state.expenses[0].time)
        // The saldo on Beranda is derived, so it is the real proof of the transfer.
        assertEquals(2_982_500L, getWalletBalance(state.wallets[0], state.expenses))
    }

    @Test
    fun `migration does not reset saved reminder times`() {
        val state = Normalise.normaliseState(
            legacyDocument(notifications = JSONObject().put("enabled", true).put("times", JSONArray(listOf("10:00")))),
        )
        assertEquals(listOf("10:00"), state.notifications.times)
        assertTrue(state.notifications.enabled)
    }

    @Test
    fun `invalid times fall back to the four defaults`() {
        val state = Normalise.normaliseState(
            legacyDocument(notifications = JSONObject().put("times", JSONArray(listOf("99:99", "abc")))),
        )
        assertEquals(DEFAULT_NOTIFICATION_TIMES, state.notifications.times)
    }

    @Test
    fun `migration keeps the greeting and the chosen wallets`() {
        val json = legacyDocument(greeting = JSONObject().put("header", "Halo").put("footer", "Semangat"))
            .put("homeWalletId", "w1")
            .put("reportWalletId", "w1")
            .put("sidebarCollapsed", true)
        val state = Normalise.normaliseState(json)

        assertEquals("Halo", state.greeting.header)
        assertEquals("Semangat", state.greeting.footer)
        assertEquals("w1", state.homeWalletId)
        assertEquals("w1", state.reportWalletId)
        assertTrue(state.sidebarCollapsed)
    }

    @Test
    fun `a document with no wallets is a valid state, not a read failure`() {
        val json = JSONObject().put("wallets", JSONArray()).put("expenses", JSONArray())
        val loaded = StateLoader.load(json.toString())
        assertTrue(loaded is LoadResult.Loaded)
        assertEquals(0, (loaded as LoadResult.Loaded).state.wallets.size)
    }

    @Test
    fun `anything that is not json is a failure, never an empty app`() {
        assertTrue(StateLoader.load("{bukan json") is LoadResult.Failed)
        assertTrue(StateLoader.load("") is LoadResult.Empty)
        assertNull(StateLoader.load(null).let { (it as? LoadResult.Failed)?.raw })
    }

    @Test
    fun `a document without an expenses array is treated as onboarding`() {
        // A saved theme-only document must not look like corruption.
        assertTrue(StateLoader.load(JSONObject().put("theme", "dark").toString()) is LoadResult.Empty)
    }

    @Test
    fun `admin fee category is added when a transfer already exists`() {
        val json = legacyDocument()
        json.put(
            "expenses",
            JSONArray()
                .put(JSONObject().put("id", "t1").put("type", "transfer").put("fromWalletId", "w1").put("toWalletId", "w1").put("amount", 1000).put("date", "2026-12-17"))
                .put(JSONObject().put("id", "f1").put("type", "expense").put("walletId", "w1").put("amount", 1000).put("category", "Biaya Admin").put("linkedTransferId", "t1").put("date", "2026-12-17")),
        )
        val state = Normalise.normaliseState(json)
        assertTrue(state.categories.expense.contains("Biaya Admin"))
        assertNotNull(state.expenses.firstOrNull { it.linkedTransferId == "t1" })
    }
}
