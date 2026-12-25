package com.dompetjatah.app.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.abs

const val TRASH_DAYS = 30

/** Records deleted together: one entry, plus the admin fee when it was a transfer. */
data class TrashItem(
    val id: String,
    /** Day it was deleted, "YYYY-MM-DD". */
    val deletedAt: String,
    val entries: List<Entry>,
    /** Adjustments left behind by "saldo tetap"; restoring takes them back out. */
    val adjustments: List<String> = emptyList(),
    /** Set when a whole debt was deleted; [entries] may then be empty. */
    val debt: Debt? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    val main: Entry get() = entries.firstOrNull() ?: debt!!.opening(null, null)

    /** Days until it is gone for good. */
    fun daysLeft(today: String): Int = (TRASH_DAYS + daysUntil(deletedAt, today)).coerceIn(0, TRASH_DAYS)

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("deletedAt", deletedAt)
        json.put("entries", JSONArray(entries.map { it.toJson() }))
        json.put("adjustments", JSONArray(adjustments))
        if (debt != null) json.put("debt", debt.toJson())
        return json
    }

    companion object {
        private val KNOWN = setOf("id", "deletedAt", "entries", "adjustments", "debt")

        fun listFrom(json: JSONObject): List<TrashItem> = json.optJSONArray("trash").toObjectList().mapNotNull { raw ->
            val entries = raw.optJSONArray("entries").toObjectList().map { Entry.fromJson(it) }
            val debt = raw.optJSONObject("debt")?.let { Debt.fromJson(it) }
            if (entries.isEmpty() && debt == null) return@mapNotNull null
            TrashItem(
                id = raw.optString("id").ifEmpty { newId() },
                deletedAt = raw.optString("deletedAt"),
                entries = entries,
                adjustments = raw.optJSONArray("adjustments").toStringList(),
                debt = debt,
                extra = extras(raw, KNOWN),
            )
        }
    }
}

/** A balance correction: it moves the balance by [delta] and counts nowhere else. */
fun adjustment(walletId: String, delta: Long, date: String, time: String?): Entry = Entry(
    id = newId(),
    type = if (delta > 0) TYPE_INCOME else TYPE_EXPENSE,
    walletId = walletId,
    amount = abs(delta),
    category = "Lainnya",
    // 2.2.0 does not know `kind`, so the note says it there.
    note = "Penyesuaian saldo",
    date = date,
    time = time,
    timestamp = "${date}T${time ?: "00:00"}:00",
    kind = KIND_ADJUSTMENT,
)

/** Moves an entry (a transfer with its fee) to the trash. [keepBalance] leaves adjustments in its place. */
fun trashEntry(state: AppState, id: String, keepBalance: Boolean, today: String): AppState? {
    val main = state.expenses.firstOrNull { it.id == id } ?: return null
    val gone = listOf(main) + state.expenses.filter { it.id != id && it.linkedTransferId == id }
    val left = state.expenses.filter { it !in gone }
    val fixes = if (!keepBalance) emptyList() else state.wallets.mapNotNull { wallet ->
        val delta = getWalletBalance(wallet, state.expenses) - getWalletBalance(wallet, left)
        if (delta == 0L) null else adjustment(wallet.id, delta, main.date, main.time)
    }
    return state.copy(
        expenses = left + fixes,
        trash = state.trash.filterNot { it.id == id } + TrashItem(id, today, gone, fixes.map { it.id }),
    )
}

/** Null when no wallet it belongs to is left; a debt can do without. */
fun restoreEntry(state: AppState, trashId: String): AppState? {
    val item = state.trash.firstOrNull { it.id == trashId } ?: return null
    val ids = state.wallets.map { it.id }.toSet()
    val back = item.entries.filter { it.walletId in ids || it.fromWalletId in ids || it.toWalletId in ids }
    if (item.debt == null && item.main !in back) return null
    return state.copy(
        expenses = state.expenses.filterNot { it.id in item.adjustments } + back.map { entry ->
            // A category deleted in the meantime moved its other records to Lainnya too.
            val known = entry.isTransfer || entry.linkedTransferId != null || entry.category in state.categories.forType(entry.type)
            if (known) entry else entry.copy(category = "Lainnya")
        },
        debts = state.debts + listOfNotNull(item.debt),
        trash = state.trash - item,
    )
}

/** Without what was deleted more than [TRASH_DAYS] ago; null when nothing is that old. */
fun purgeTrash(state: AppState, today: Calendar): AppState? {
    val oldest = Dates.key(Dates.addDays(today, -TRASH_DAYS))
    val kept = state.trash.filter { it.deletedAt > oldest || Dates.parseKey(it.deletedAt) == null }
    return if (kept.size == state.trash.size) null else state.copy(trash = kept)
}

data class BalanceChange(val wallet: String, val before: Long, val after: Long)

fun balanceChanges(before: AppState, after: AppState): List<BalanceChange> = before.wallets.map {
    BalanceChange(it.name, getWalletBalance(it, before.expenses), getWalletBalance(it, after.expenses))
}.filter { it.before != it.after }
