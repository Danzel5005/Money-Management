package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * The persisted document, field for field.
 *
 * `extra` holds any key this build does not know about. It is written back
 * untouched on export, which is what keeps a newer app's backup restorable
 * through an older one without losing data.
 */

const val DEFAULT_EXPENSE_CATEGORIES = "Makanan,Transportasi,Belanja,Tagihan,Hiburan,Lainnya"
const val DEFAULT_INCOME_CATEGORIES = "Gaji,Bonus,Lainnya"
val DEFAULT_CATEGORIES = listOf("Makanan", "Transportasi", "Belanja", "Tagihan", "Hiburan", "Lainnya")
val DEFAULT_INCOME_CATEGORIES_LIST = listOf("Gaji", "Bonus", "Lainnya")
val DEFAULT_NOTIFICATION_TIMES = listOf("10:00", "15:00", "19:00", "23:00")

val DEFAULT_GREETING_HEADER: String get() = t("Halo, tetap di jalur")
val DEFAULT_GREETING_FOOTER: String get() = t("Setiap keputusan kecil bikin uangmu bertahan lebih lama")

const val TYPE_EXPENSE = "expense"
const val TYPE_INCOME = "income"
const val TYPE_TRANSFER = "transfer"

/**
 * What an expense or income really was. It sits beside `type`, never instead of it, so
 * 2.2.0 still reads the right direction and keeps the wallet balance correct.
 */
const val KIND_BILL = "bill"

/** A balance correction; not spending and not earning. */
const val KIND_ADJUSTMENT = "adjustment"

/** Money borrowed, lent or paid back; [Entry.debtId] says which debt. */
const val KIND_DEBT = "debt"

fun newId(): String = UUID.randomUUID().toString()

data class Wallet(
    val id: String,
    val name: String,
    val amount: Long,
    val dailyAllowance: Long?,
    val startDate: String?,
    val periods: Int = 0,
    val mode: String? = null,
    /** LEFTOVER_SHOW or LEFTOVER_OFF; null asks what to do with unspent allowance. */
    val leftoverMode: String? = null,
    val leftover: Leftover? = null,
    /** "#RRGGBB" of its card, and the name of a built-in logo; null is automatic and none. */
    val color: String? = null,
    val icon: String? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("name", name)
        json.put("amount", amount)
        if (dailyAllowance != null) json.put("dailyAllowance", dailyAllowance) else json.remove("dailyAllowance")
        if (startDate != null) json.put("startDate", startDate) else json.remove("startDate")
        if (periods > 0) json.put("periods", periods) else json.remove("periods")
        if (mode != null) json.put("mode", mode) else json.remove("mode")
        if (leftoverMode != null) json.put("leftoverMode", leftoverMode)
        if (color != null) json.put("color", color)
        if (icon != null) json.put("icon", icon)
        if (leftover != null) json.put("leftover", JSONObject().put("from", leftover.from).put("added", JSONObject(leftover.added)))
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): Wallet {
            val known = setOf("id", "name", "amount", "dailyAllowance", "startDate", "periods", "mode", "leftoverMode", "leftover", "color", "icon")
            return Wallet(
                id = json.optString("id").ifEmpty { newId() },
                name = json.optString("name", "Dompet Utama"),
                amount = json.optLong("amount", 0L),
                dailyAllowance = if (json.has("dailyAllowance") && !json.isNull("dailyAllowance")) {
                    json.optDouble("dailyAllowance", 0.0).toLong()
                } else {
                    null
                },
                startDate = if (json.has("startDate") && !json.isNull("startDate")) json.optString("startDate") else null,
                periods = json.optInt("periods", 0),
                mode = if (json.has("mode") && !json.isNull("mode")) json.optString("mode") else null,
                leftoverMode = json.optStringOrNull("leftoverMode"),
                color = json.optStringOrNull("color"),
                icon = json.optStringOrNull("icon"),
                leftover = json.optJSONObject("leftover")?.takeIf { Dates.parseKey(it.optString("from")) != null }?.let { raw ->
                    val added = raw.optJSONObject("added") ?: JSONObject()
                    Leftover(raw.getString("from"), added.keys().asSequence().associateWith { added.optString(it) })
                },
                extra = extras(json, known),
            )
        }
    }
}

data class Entry(
    val id: String,
    val type: String,
    val walletId: String?,
    val amount: Long,
    val category: String?,
    val note: String?,
    val date: String,
    val time: String?,
    val timestamp: String?,
    val fee: Long? = null,
    val fromWalletId: String? = null,
    val toWalletId: String? = null,
    val linkedTransferId: String? = null,
    val createdAt: String? = null,
    /** One of the KIND_ values; null for an ordinary record. */
    val kind: String? = null,
    val debtId: String? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    val isTransfer: Boolean get() = type == TYPE_TRANSFER
    val isIncome: Boolean get() = type == TYPE_INCOME

    /** Whether it counts as spending or earning in totals, charts and reports. */
    val isReported: Boolean get() = kind != KIND_ADJUSTMENT && kind != KIND_DEBT

    /** Whether it eats into the daily allowance. */
    fun usesAllowance(specialCategories: List<String>): Boolean =
        type == TYPE_EXPENSE && kind == null && category !in specialCategories

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("type", type)
        if (type == TYPE_TRANSFER) {
            json.remove("walletId")
            if (fromWalletId != null) json.put("fromWalletId", fromWalletId) else json.remove("fromWalletId")
            if (toWalletId != null) json.put("toWalletId", toWalletId) else json.remove("toWalletId")
            json.put("fee", fee ?: 0L)
        } else {
            if (walletId != null) json.put("walletId", walletId) else json.remove("walletId")
            if (fee != null) json.put("fee", fee) else json.remove("fee")
            json.remove("fromWalletId")
            json.remove("toWalletId")
        }
        json.put("amount", amount)
        if (category != null) json.put("category", category) else json.remove("category")
        if (note != null) json.put("note", note) else json.remove("note")
        json.put("date", date)
        if (time != null) json.put("time", time) else json.remove("time")
        if (timestamp != null) json.put("timestamp", timestamp) else json.remove("timestamp")
        if (linkedTransferId != null) json.put("linkedTransferId", linkedTransferId) else json.remove("linkedTransferId")
        if (createdAt != null) json.put("createdAt", createdAt) else json.remove("createdAt")
        if (kind != null) json.put("kind", kind) else json.remove("kind")
        if (debtId != null) json.put("debtId", debtId)
        return json
    }

    companion object {
        private val KNOWN = setOf(
            "id", "type", "walletId", "amount", "category", "note", "date", "time", "timestamp",
            "fee", "fromWalletId", "toWalletId", "linkedTransferId", "createdAt", "kind", "debtId",
        )

        fun fromJson(json: JSONObject): Entry {
            val rawType = json.optString("type")
            return Entry(
                id = json.optString("id").ifEmpty { newId() },
                type = if (rawType == TYPE_INCOME || rawType == TYPE_TRANSFER) rawType else TYPE_EXPENSE,
                walletId = json.optStringOrNull("walletId"),
                amount = json.optDouble("amount", 0.0).toLong(),
                category = json.optStringOrNull("category"),
                note = json.optStringOrNull("note"),
                date = json.optString("date", ""),
                time = json.optStringOrNull("time"),
                timestamp = json.optStringOrNull("timestamp"),
                fee = if (json.has("fee")) json.optDouble("fee", 0.0).toLong() else null,
                fromWalletId = json.optStringOrNull("fromWalletId"),
                toWalletId = json.optStringOrNull("toWalletId"),
                linkedTransferId = json.optStringOrNull("linkedTransferId"),
                createdAt = json.optStringOrNull("createdAt"),
                kind = json.optStringOrNull("kind"),
                debtId = json.optStringOrNull("debtId"),
                extra = extras(json, KNOWN),
            )
        }
    }
}

data class Categories(
    val expense: List<String> = DEFAULT_CATEGORIES,
    val income: List<String> = DEFAULT_INCOME_CATEGORIES_LIST,
    val specialExpense: List<String> = emptyList(),
    val extra: Map<String, Any?> = emptyMap(),
) {
    fun forType(type: String): List<String> = if (type == TYPE_INCOME) income else expense

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("expense", JSONArray(expense))
        json.put("income", JSONArray(income))
        json.put("specialExpense", JSONArray(specialExpense))
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): Categories {
            val expense = json.optJSONArray("expense").toStringList().ifEmpty { DEFAULT_CATEGORIES }
            val income = json.optJSONArray("income").toStringList().ifEmpty { DEFAULT_INCOME_CATEGORIES_LIST }
            return Categories(
                expense = expense,
                income = income,
                specialExpense = json.optJSONArray("specialExpense").toStringList(),
                extra = extras(json, setOf("expense", "income", "specialExpense")),
            )
        }
    }
}

data class NotificationSettings(
    val enabled: Boolean = true,
    val times: List<String> = DEFAULT_NOTIFICATION_TIMES,
    val extra: Map<String, Any?> = emptyMap(),
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("enabled", enabled)
        json.put("times", JSONArray(times))
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): NotificationSettings = NotificationSettings(
            enabled = if (json.has("enabled")) json.optBoolean("enabled", true) else true,
            times = validTimes(json.optJSONArray("times")) ?: DEFAULT_NOTIFICATION_TIMES,
            extra = extras(json, setOf("enabled", "times")),
        )

        /** Keeps only real "HH:mm" values, de-duplicated and sorted. */
        fun validTimes(array: JSONArray?): List<String>? {
            if (array == null) return null
            val valid = array.toStringList().filter { Dates.parseTime(it) != null }
            return valid.distinct().sorted().ifEmpty { null }
        }
    }
}

data class Greeting(
    val header: String = "",
    val footer: String = "",
    val extra: Map<String, Any?> = emptyMap(),
) {
    fun headerOr(): String = header.trim().ifEmpty { DEFAULT_GREETING_HEADER }
    fun footerOr(): String = footer.trim().ifEmpty { DEFAULT_GREETING_FOOTER }

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("header", header)
        json.put("footer", footer)
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): Greeting = Greeting(
            header = json.optString("header", ""),
            footer = json.optString("footer", ""),
            extra = extras(json, setOf("header", "footer")),
        )
    }
}

/** Everything the app persists, in the order the web app writes it. */
/** When "Tersisa" on Beranda goes back to 100%. */
data class PercentReset(
    val day: Int = 1,
    /** "2026-12-23T08:10", set by "Mulai ulang sekarang". */
    val restarted: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("day", day).putOpt("restarted", restarted)

    companion object {
        fun from(root: JSONObject): PercentReset = root.optJSONObject("percentReset")?.let { json ->
            PercentReset(json.optInt("day", 1).coerceIn(1, 31), json.optStringOrNull("restarted")?.takeIf { Dates.parseKey(it) != null })
        } ?: PercentReset()
    }
}

data class AppState(
    val wallets: List<Wallet> = emptyList(),
    val expenses: List<Entry> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val trash: List<TrashItem> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val items: ItemRules = ItemRules(),
    val percentReset: PercentReset = PercentReset(),
    val categories: Categories = Categories(),
    val notifications: NotificationSettings = NotificationSettings(),
    val greeting: Greeting = Greeting(),
    val homeWalletId: String = "all",
    val reportWalletId: String = "all",
    val sidebarCollapsed: Boolean = false,
    val selectedDate: String? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    val hasWallets: Boolean get() = wallets.isNotEmpty()

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("wallets", JSONArray(wallets.map { it.toJson() }))
        json.put("expenses", JSONArray(expenses.map { it.toJson() }))
        json.put("bills", JSONArray(bills.map { it.toJson() }))
        json.put("trash", JSONArray(trash.map { it.toJson() }))
        json.put("goals", JSONArray(goals.map { it.toJson() }))
        json.put("debts", JSONArray(debts.map { it.toJson() }))
        if (!items.isEmpty) json.put("items", items.toJson())
        json.put("percentReset", percentReset.toJson())
        json.put("categories", categories.toJson())
        json.put("notifications", notifications.toJson())
        json.put("greeting", greeting.toJson())
        json.put("homeWalletId", homeWalletId)
        json.put("reportWalletId", reportWalletId)
        json.put("sidebarCollapsed", sidebarCollapsed)
        if (selectedDate != null) json.put("selectedDate", selectedDate) else json.remove("selectedDate")
        return json
    }

    companion object {
        private val KNOWN = setOf(
            "wallets", "expenses", "bills", "trash", "goals", "debts", "items", "percentReset", "categories", "notifications", "greeting",
            "homeWalletId", "reportWalletId", "sidebarCollapsed", "selectedDate",
        )

        /** Reads the document as-is; [normalise] applies the defaults and the legacy shape. */
        fun fromJson(json: JSONObject): AppState = AppState(
            wallets = json.optJSONArray("wallets").toObjectList().map { Wallet.fromJson(it) },
            expenses = json.optJSONArray("expenses").toObjectList().map { Entry.fromJson(it) },
            bills = Bill.listFrom(json),
            trash = TrashItem.listFrom(json),
            goals = Goal.listFrom(json),
            debts = Debt.listFrom(json),
            items = ItemRules.from(json),
            percentReset = PercentReset.from(json),
            categories = json.optJSONObject("categories")?.let { Categories.fromJson(it) } ?: Categories(),
            notifications = json.optJSONObject("notifications")?.let { NotificationSettings.fromJson(it) }
                ?: NotificationSettings(),
            greeting = json.optJSONObject("greeting")?.let { Greeting.fromJson(it) } ?: Greeting(),
            homeWalletId = json.optString("homeWalletId", "all"),
            reportWalletId = json.optString("reportWalletId", "all"),
            sidebarCollapsed = json.optBoolean("sidebarCollapsed", false),
            selectedDate = json.optStringOrNull("selectedDate"),
            extra = extras(json, KNOWN),
        )
    }
}

// Small JSON helpers. Kept here so every parser treats missing values the same.

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key)

internal fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    val list = ArrayList<String>(length())
    for (index in 0 until length()) {
        if (isNull(index)) continue
        list.add(optString(index, ""))
    }
    return list
}

internal fun JSONArray?.toObjectList(): List<JSONObject> {
    if (this == null) return emptyList()
    val list = ArrayList<JSONObject>(length())
    for (index in 0 until length()) {
        optJSONObject(index)?.let { list.add(it) }
    }
    return list
}

/** Deep-reads a JSON value into plain Kotlin values so it can be written back. */
internal fun readValue(value: Any?): Any? = when (value) {
    null, JSONObject.NULL -> null
    is JSONObject -> {
        val map = LinkedHashMap<String, Any?>()
        for (key in value.keys()) map[key] = readValue(value.opt(key))
        map
    }
    is JSONArray -> (0 until value.length()).map { readValue(value.opt(it)) }
    else -> value
}

internal fun extras(json: JSONObject, known: Set<String>): Map<String, Any?> {
    val map = LinkedHashMap<String, Any?>()
    for (key in json.keys()) {
        if (known.contains(key)) continue
        map[key] = readValue(json.opt(key))
    }
    return map
}

@Suppress("UNCHECKED_CAST")
internal fun putValue(json: JSONObject, key: String, value: Any?) {
    when (value) {
        null -> json.put(key, JSONObject.NULL)
        is Map<*, *> -> {
            val nested = JSONObject()
            for ((nestedKey, nestedValue) in value as Map<String, Any?>) putValue(nested, nestedKey, nestedValue)
            json.put(key, nested)
        }
        is List<*> -> {
            val array = JSONArray()
            for (item in value) {
                when (item) {
                    is Map<*, *> -> {
                        val nested = JSONObject()
                        for ((nestedKey, nestedValue) in item as Map<String, Any?>) putValue(nested, nestedKey, nestedValue)
                        array.put(nested)
                    }
                    else -> array.put(item ?: JSONObject.NULL)
                }
            }
            json.put(key, array)
        }
        else -> json.put(key, value)
    }
}
