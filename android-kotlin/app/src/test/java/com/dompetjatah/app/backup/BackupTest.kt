package com.dompetjatah.app.backup

import com.dompetjatah.app.domain.ItemRules
import com.dompetjatah.app.domain.PercentReset
import com.dompetjatah.app.domain.Normalise
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.DEFAULT_CATEGORIES
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Greeting
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.date
import com.dompetjatah.app.domain.getWalletBalance
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun sampleState(): AppState = AppState(
    wallets = listOf(
        Wallet("bank", "Bank", 2_000_000, 0, "2026-11-01", 30, "daily"),
        Wallet("cash", "Tunai", 300_000, 0, "2026-11-01", 30, "daily"),
    ),
    expenses = listOf(
        Entry(
            id = "makan", type = "expense", walletId = "bank", amount = 35_000, category = "Makanan",
            note = "makan siang", date = "2026-12-02", time = "12:30",
            timestamp = "2026-12-02T12:30:00", createdAt = "2026-12-02T05:30:00.000Z",
        ),
        Entry(
            id = "gaji", type = "income", walletId = "bank", amount = 500_000, category = "Bonus",
            note = "", date = "2026-12-05", time = "08:15", timestamp = "2026-12-05T08:15:00",
        ),
        Entry(
            id = "transfer", type = "transfer", walletId = null, amount = 100_000, category = null,
            note = "isi dompet", date = "2026-12-07", time = "19:05", timestamp = "2026-12-07T19:05:00",
            fee = 2_500, fromWalletId = "bank", toWalletId = "cash",
        ),
    ),
    categories = Categories(listOf("Makanan", "Biaya Admin"), listOf("Bonus"), emptyList()),
    notifications = NotificationSettings(true, listOf("10:00", "15:00")),
    greeting = Greeting("Halo", "Semangat"),
    homeWalletId = "bank",
    reportWalletId = "all",
    sidebarCollapsed = false,
)

class BackupTest {

    @Test
    fun `round-trip keeps every transaction type with its date and time`() {
        val restored = Backup.parse(Backup.serialize(sampleState()))
        assertTrue(restored is Backup.ParseResult.Ok)
        val document = (restored as Backup.ParseResult.Ok).document
        val byId = document.expenses.associateBy { it.id }

        assertEquals("makan siang", byId["makan"]!!.note)
        assertEquals("12:30", byId["makan"]!!.time)
        assertEquals("income", byId["gaji"]!!.type)
        assertEquals("2026-12-05", byId["gaji"]!!.date)
        assertEquals("08:15", byId["gaji"]!!.time)
        assertEquals(2_500L, byId["transfer"]!!.fee)
        assertEquals("bank", byId["transfer"]!!.fromWalletId)
        assertEquals("cash", byId["transfer"]!!.toWalletId)
        assertEquals("19:05", byId["transfer"]!!.time)
        assertEquals(2, document.wallets.size)
        assertEquals("bank", document.homeWalletId)
    }

    @Test
    fun `summary counts each type and reports the date range`() {
        val summary = Backup.summary(sampleState())
        assertEquals(3, summary.total)
        assertEquals(1, summary.expense)
        assertEquals(1, summary.income)
        assertEquals(1, summary.transfer)
        assertEquals(2, summary.walletCount)
        assertEquals("2 Des 2026", summary.firstDate)
        assertEquals("7 Des 2026", summary.lastDate)

        val empty = Backup.summary(AppState())
        assertEquals(0, empty.total)
        assertEquals("-", empty.firstDate)
        assertEquals("-", empty.lastDate)
    }

    @Test
    fun `parseBackup rejects files it cannot trust`() {
        val broken = Backup.parse("{bukan json")
        assertTrue((broken as Backup.ParseResult.Error).message.isNotEmpty())

        val wrongApp = Backup.parse(Backup.create(sampleState()).put("app", "aplikasi-lain").toString())
        assertTrue((wrongApp as Backup.ParseResult.Error).message.isNotEmpty())

        val newer = Backup.parse(Backup.create(sampleState()).put("version", 2).toString())
        assertEquals("Berkas cadangan dari versi aplikasi yang lebih baru.", (newer as Backup.ParseResult.Error).message)

        val notArray = Backup.parse(Backup.create(sampleState()).put("expenses", "not an array").toString())
        assertTrue((notArray as Backup.ParseResult.Error).message.isNotEmpty())

        val invalidEntry = Backup.parse(
            Backup.create(sampleState()).put("expenses", JSONArray().put(JSONObject.NULL)).toString(),
        )
        assertTrue((invalidEntry as Backup.ParseResult.Error).message.isNotEmpty())
    }

    @Test
    fun `filename uses the local date key`() {
        assertEquals("dompet-den-backup-2026-12-17.json", Backup.filename(date(2026, 12, 17)))
    }

    // Gates for the rewrite: both directions, empty, corrupt, large.

    @Test
    fun `capacitor v1 file restores here`() {
        val capacitorFile = """
            {
              "app": "dompet-jatah",
              "version": 1,
              "createdAt": "2026-12-17T04:00:00.000Z",
              "wallets": [{ "id": "w1", "name": "Dompet Utama", "amount": 3000000, "dailyAllowance": 100000, "startDate": "2026-11-01" }],
              "expenses": [
                { "id": "e1", "type": "expense", "walletId": "w1", "amount": 25000, "category": "Makanan", "note": "Makan siang", "date": "2026-12-17", "time": "12:30", "timestamp": "2026-12-17T12:30:00" }
              ],
              "categories": { "expense": ["Makanan", "Lainnya"], "income": ["Gaji", "Lainnya"], "specialExpense": [] },
              "notifications": { "enabled": true, "times": ["10:00"] },
              "greeting": { "header": "", "footer": "" },
              "homeWalletId": "all",
              "reportWalletId": "all",
              "sidebarCollapsed": false
            }
        """.trimIndent()
        val result = Backup.parse(capacitorFile)
        assertTrue(result is Backup.ParseResult.Ok)
        val state = Backup.restoredState((result as Backup.ParseResult.Ok).document)
        assertEquals(1, state.wallets.size)
        assertEquals(25_000L, state.expenses[0].amount)
        assertEquals("2026-12-17", state.expenses[0].date)
        assertEquals("12:30", state.expenses[0].time)
    }

    @Test
    fun `a file saved by 2_2_0 restores, saves again, and every balance stays`() {
        // Written by the released 2.2.0 APK, sample data only.
        val raw = javaClass.getResource("/backup-2.2.0.json")!!.readText()
        val first = Backup.restoredState((Backup.parse(raw) as Backup.ParseResult.Ok).document)
        val again = Backup.restoredState((Backup.parse(Backup.serialize(first)) as Backup.ParseResult.Ok).document)
        for (state in listOf(first, again)) {
            assertEquals(listOf(7_754_500L, 370_000L, 6_000_000L), state.wallets.map { getWalletBalance(it, state.expenses) })
        }
        assertEquals(first, again)
        assertEquals(JSONObject(raw).getJSONArray("expenses").length(), first.expenses.size)
        assertEquals(2, first.bills.size)
    }

    @Test
    fun `kotlin export restores in the capacitor app`() {
        val json = Backup.create(sampleState())
        assertEquals("dompet-jatah", json.optString("app"))
        assertEquals(1, json.optInt("version"))
        assertTrue(json.opt("wallets") is JSONArray)
        assertTrue(json.opt("expenses") is JSONArray)
        val first = json.getJSONArray("expenses").getJSONObject(0)
        assertEquals("expense", first.optString("type"))
        assertEquals(35_000L, first.optLong("amount"))
        assertEquals("2026-12-02", first.optString("date"))
        for (key in listOf("categories", "notifications", "greeting", "homeWalletId", "reportWalletId", "sidebarCollapsed")) {
            assertTrue("missing $key", json.has(key))
        }
        // The old app's parseBackup reads these field names directly.
        val transfer = json.getJSONArray("expenses").toList().first { it.optString("type") == "transfer" }
        assertEquals(2_500L, transfer.optLong("fee"))
        assertEquals("bank", transfer.optString("fromWalletId"))
        assertEquals("cash", transfer.optString("toWalletId"))
    }

    @Test
    fun `what was decided about items survives a backup and the saved document`() {
        val rules = ItemRules(ignored = setOf("bayar budi"), merged = mapOf("kpoi" to "kopi"), stores = setOf("indomaret"))
        val state = sampleState().copy(items = rules)
        val parsed = Backup.parse(Backup.serialize(state)) as Backup.ParseResult.Ok
        assertEquals(rules, Backup.restoredState(parsed.document).items)
        assertEquals(rules, Normalise.normaliseState(state.toJson()).items)
        assertFalse("items" in parsed.document.extra)
    }

    @Test
    fun `the percentage reset survives a backup and the saved document`() {
        val reset = PercentReset(25, "2026-12-23T08:10")
        val state = sampleState().copy(percentReset = reset)
        val parsed = Backup.parse(Backup.serialize(state)) as Backup.ParseResult.Ok
        assertEquals(reset, Backup.restoredState(parsed.document).percentReset)
        assertEquals(reset, Normalise.normaliseState(state.toJson()).percentReset)
    }

    @Test
    fun `unknown fields survive import and re-export`() {
        val withFuture = Backup.create(sampleState())
        withFuture.put("futureFeature", "keep me")
        withFuture.getJSONArray("wallets").getJSONObject(0).put("creditLimit", 900_000)
        val parsed = Backup.parse(withFuture.toString()) as Backup.ParseResult.Ok
        val reExported = Backup.create(parsed.document.toState())
        assertEquals("keep me", reExported.optString("futureFeature"))
        assertEquals(900_000L, reExported.getJSONArray("wallets").getJSONObject(0).optLong("creditLimit"))
    }

    @Test
    fun `empty backup restores to an empty app`() {
        val parsed = Backup.parse(Backup.serialize(AppState())) as Backup.ParseResult.Ok
        val state = Backup.restoredState(parsed.document)
        assertEquals(0, state.wallets.size)
        assertEquals(0, state.expenses.size)
        assertEquals(DEFAULT_CATEGORIES, state.categories.expense)
    }

    @Test
    fun `ten thousand entries round-trip`() {
        val entries = (1..10_000).map { index ->
            Entry(
                id = "e$index", type = "expense", walletId = "bank", amount = index.toLong(),
                category = "Makanan", note = "catatan $index", date = "2026-01-02",
                time = "12:00", timestamp = "2026-01-02T12:00:00",
            )
        }
        val state = sampleState().copy(expenses = entries)
        val startedAt = System.currentTimeMillis()
        val parsed = Backup.parse(Backup.serialize(state)) as Backup.ParseResult.Ok
        assertEquals(10_000, parsed.document.expenses.size)
        assertEquals(entries.sumOf { it.amount }, parsed.document.expenses.sumOf { it.amount })
        assertFalse("10k entries should serialise well under five seconds", System.currentTimeMillis() - startedAt > 5_000)
    }
}

private fun JSONArray.toList(): List<JSONObject> = (0 until length()).map { optJSONObject(it)!! }
