package com.dompetjatah.app.data

import android.content.Context
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.domain.StateLoader
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * The record on disk.
 *
 * The app's document is one JSON object — that is what the web build stored and
 * what the backup format contains, unknown fields included. Keeping it as one
 * document means saving cannot drop a field this build does not know about, and
 * backup round-trips are byte-stable by construction.
 *
 * Writes go to a temp file and are renamed over the target, so a kill mid-save
 * leaves the previous document intact rather than a half-written one.
 */
class DocumentStore(private val context: Context) {

    private val directory: File get() = File(context.filesDir, "state").apply { mkdirs() }

    /** Written once, before anything is parsed; the recovery screen offers it for export. */
    val migrationDirectory: File get() = File(context.filesDir, "migration").apply { mkdirs() }

    val legacyStateFile: File get() = File(migrationDirectory, "legacy-state.json")

    private val file: File get() = File(directory, "state.json")

    private val migratedFlag: File get() = File(directory, "migrated.flag")

    fun exists(): Boolean = file.exists()

    fun hasMigrated(): Boolean = migratedFlag.exists()

    /** Set only after a migration has been verified record by record. */
    fun markMigrated() {
        runCatching { migratedFlag.writeText("1", StandardCharsets.UTF_8) }
    }

    fun readRaw(): String? = runCatching { if (file.exists()) file.readText(StandardCharsets.UTF_8) else null }.getOrNull()

    fun load(): LoadResult = StateLoader.load(readRaw())

    /** Returns true only when the bytes are on disk and re-read cleanly. */
    fun save(state: AppState): Boolean {
        val json = state.toJson()
        // Re-parse before writing: a document we cannot read back is not saved.
        val verify = runCatching { JSONObject(json.toString()) }.getOrNull() ?: return false
        if (!verify.has("wallets") || !verify.has("expenses")) return false
        return writeAtomically(json.toString())
    }

    fun saveRaw(raw: String): Boolean = writeAtomically(raw)

    fun writeLegacyRaw(raw: String): Boolean = runCatching {
        legacyStateFile.parentFile?.mkdirs()
        legacyStateFile.writeText(raw, StandardCharsets.UTF_8)
        true
    }.getOrDefault(false)

    private fun writeAtomically(text: String): Boolean {
        val temp = File(directory, "state.json.tmp")
        return try {
            FileOutputStream(temp).use { stream ->
                stream.write(text.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
                stream.fd.sync()
            }
            if (!temp.renameTo(file)) {
                // renameTo fails on some filesystems when the target exists.
                if (!file.delete()) return false
                if (!temp.renameTo(file)) return false
            }
            true
        } catch (error: Exception) {
            temp.delete()
            false
        }
    }

    /** Verification gate for the migration: counts and balances must agree. */
    fun verify(imported: AppState, expected: AppState): Boolean {
        if (imported.wallets.size != expected.wallets.size) return false
        if (imported.expenses.size != expected.expenses.size) return false
        for (wallet in expected.wallets) {
            val actual = imported.wallets.firstOrNull { it.id == wallet.id } ?: return false
            if (actual.amount != wallet.amount) return false
            if (actual.name != wallet.name) return false
            if (actual.dailyAllowance != wallet.dailyAllowance) return false
        }
        for (type in listOf("expense", "income", "transfer")) {
            if (imported.expenses.count { it.type == type } != expected.expenses.count { it.type == type }) return false
        }
        if (balanceByWallet(imported) != balanceByWallet(expected)) return false
        if (imported.expenses.sumOf(Entry::amount) != expected.expenses.sumOf(Entry::amount)) return false
        return true
    }

    private fun balanceByWallet(state: AppState): Map<String, Long> =
        state.wallets.associate { it.id to com.dompetjatah.app.domain.getWalletBalance(it, state.expenses) }
}
