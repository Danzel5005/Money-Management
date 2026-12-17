package com.dompetjatah.app.data

import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.StateLoader
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.getWalletBalance
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The write path is where data loss would happen, so its rules are pinned here:
 * a write is atomic, a failed write leaves the previous document, and a restore
 * replaces everything at once.
 */
class DocumentRepositoryTest {

    @Test
    fun `saving is atomic and re-readable`() {
        val store = FileStore(Files.createTempDirectory("dompet-jatah").toFile())
        assertTrue(store.save(sampleState()))
        val parsed = StateLoader.load(store.read())
        assertTrue(parsed is LoadResult.Loaded)
    }

    @Test
    fun `a write that cannot complete leaves the previous document`() {
        val root = Files.createTempDirectory("dompet-jatah").toFile()
        val store = FileStore(root)
        assertTrue(store.save(sampleState()))
        val before = store.read()

        // A directory where the temp file must be written makes the save fail.
        File(root, "state/state.json.tmp").mkdirs()
        assertFalse(store.save(sampleState().copy(wallets = emptyList())))

        assertEquals(before, store.read())
    }

    @Test
    fun `verification rejects a document that lost a record`() {
        val store = FileStore(Files.createTempDirectory("dompet-jatah").toFile())
        val expected = sampleState()
        assertFalse(store.verify(expected.copy(expenses = expected.expenses.drop(1)), expected))
        assertTrue(store.verify(expected, expected))
    }

    @Test
    fun `a capacitor backup replaces the document completely`() {
        val store = FileStore(Files.createTempDirectory("dompet-jatah").toFile())
        assertTrue(store.save(sampleState()))

        val capacitor = """
            {"app":"dompet-jatah","version":1,"createdAt":"2026-12-17T04:00:00.000Z",
             "wallets":[{"id":"w9","name":"Dari Backup","amount":500000,"dailyAllowance":20000,"startDate":"2026-12-01"}],
             "expenses":[{"id":"x1","type":"expense","walletId":"w9","amount":12500,"category":"Makanan","note":"","date":"2026-12-17","time":"08:00","timestamp":"2026-12-17T08:00:00"}],
             "categories":{"expense":["Makanan","Lainnya"],"income":["Gaji"],"specialExpense":[]},
             "notifications":{"enabled":true,"times":["10:00"]},
             "greeting":{"header":"","footer":""},
             "homeWalletId":"all","reportWalletId":"all","sidebarCollapsed":false}
        """.trimIndent()

        val document = (Backup.parse(capacitor) as Backup.ParseResult.Ok).document
        assertTrue(store.save(Backup.restoredState(document)))

        val reloaded = StateLoader.load(store.read()) as LoadResult.Loaded
        assertEquals(1, reloaded.state.wallets.size)
        assertEquals("Dari Backup", reloaded.state.wallets[0].name)
        assertEquals(1, reloaded.state.expenses.size)
        assertEquals(12_500L, reloaded.state.expenses[0].amount)
        assertEquals(487_500L, getWalletBalance(reloaded.state.wallets[0], reloaded.state.expenses))
    }

    @Test
    fun `a corrupt file is reported as a failure, not an empty app`() {
        val root = Files.createTempDirectory("dompet-jatah").toFile()
        val store = FileStore(root)
        File(root, "state").mkdirs()
        File(root, "state/state.json").writeText("{ini bukan json", Charsets.UTF_8)
        val loaded = StateLoader.load(store.read())
        assertTrue(loaded is LoadResult.Failed)
        assertNotNull((loaded as LoadResult.Failed).raw)
    }

    private fun sampleState(): AppState = AppState(
        wallets = listOf(Wallet("w1", "Dompet Utama", 3_000_000, 100_000, "2026-11-01")),
        expenses = listOf(
            Entry("e1", "expense", "w1", 17_500, "Makanan", "", "2026-12-17", "15:12", "2026-12-17T15:12:00"),
            Entry("e2", "expense", "w1", 25_000, "Makanan", "", "2026-12-17", "18:56", "2026-12-17T18:56:00"),
        ),
        categories = Categories(listOf("Makanan", "Lainnya"), listOf("Gaji", "Lainnya"), emptyList()),
        notifications = NotificationSettings(true, listOf("10:00")),
    )

    /** Same read/write shape as [DocumentStore] with an injectable root. */
    private class FileStore(private val root: File) {
        private val dir: File get() = File(root, "state").apply { mkdirs() }
        private val file: File get() = File(dir, "state.json")

        fun read(): String? = if (file.exists()) file.readText(Charsets.UTF_8) else null

        fun save(state: AppState): Boolean {
            val json = state.toJson()
            val verify = runCatching { JSONObject(json.toString()) }.getOrNull() ?: return false
            if (!verify.has("wallets") || !verify.has("expenses")) return false
            val temp = File(dir, "state.json.tmp")
            return try {
                java.io.FileOutputStream(temp).use { stream ->
                    stream.write(json.toString().toByteArray(Charsets.UTF_8))
                    stream.flush()
                    stream.fd.sync()
                }
                if (!temp.renameTo(file)) {
                    if (!file.delete()) return false
                    if (!temp.renameTo(file)) return false
                }
                true
            } catch (error: Exception) {
                temp.delete()
                false
            }
        }

        fun verify(imported: AppState, expected: AppState): Boolean {
            if (imported.wallets.size != expected.wallets.size) return false
            if (imported.expenses.size != expected.expenses.size) return false
            for (wallet in expected.wallets) {
                val actual = imported.wallets.firstOrNull { it.id == wallet.id } ?: return false
                if (actual.amount != wallet.amount) return false
            }
            val balanceOf = { state: AppState ->
                state.wallets.associate { it.id to getWalletBalance(it, state.expenses) }
            }
            return balanceOf(imported) == balanceOf(expected)
        }
    }
}
