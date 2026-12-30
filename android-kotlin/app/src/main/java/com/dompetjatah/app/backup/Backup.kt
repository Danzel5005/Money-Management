package com.dompetjatah.app.backup

import com.dompetjatah.app.t
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.DEFAULT_CATEGORIES
import com.dompetjatah.app.domain.DEFAULT_INCOME_CATEGORIES_LIST
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Debt
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Goal
import com.dompetjatah.app.domain.Greeting
import com.dompetjatah.app.domain.ItemRules
import com.dompetjatah.app.domain.PercentReset
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.TrashItem
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.extras
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.domain.putValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * The backup file, ported from `src/backup.js`.
 *
 * This module is a contract: a file written here must restore in the Capacitor
 * app and vice versa. Field names, defaults, validation order and error strings
 * are therefore copied verbatim rather than improved.
 */
object Backup {
    const val BACKUP_VERSION = 1
    // Not the shown name: backups made before the rename carry it and must stay readable.
    const val BACKUP_APP = "dompet-jatah"

    data class Document(
        val wallets: List<Wallet>,
        val expenses: List<Entry>,
        val bills: List<Bill>,
        val trash: List<TrashItem>,
        val goals: List<Goal>,
        val debts: List<Debt>,
        val items: ItemRules,
        val percentReset: PercentReset,
        val categories: Categories,
        val notifications: NotificationSettings,
        val greeting: Greeting,
        val homeWalletId: String,
        val reportWalletId: String,
        val sidebarCollapsed: Boolean,
        /** Keys this build does not understand, kept so a re-export loses nothing. */
        val extra: Map<String, Any?> = emptyMap(),
    ) {
        fun toState(): AppState = AppState(
            wallets = wallets,
            expenses = expenses,
            bills = bills,
            trash = trash,
            goals = goals,
            debts = debts,
            items = items,
            percentReset = percentReset,
            categories = categories,
            notifications = notifications,
            greeting = greeting,
            homeWalletId = homeWalletId,
            reportWalletId = reportWalletId,
            sidebarCollapsed = sidebarCollapsed,
            extra = extra,
        )
    }

    sealed class ParseResult {
        data class Ok(val document: Document) : ParseResult()
        data class Error(val message: String) : ParseResult()
    }

    fun create(state: AppState, createdAt: Calendar = Dates.now()): JSONObject {
        val json = JSONObject()
        json.put("app", BACKUP_APP)
        json.put("version", BACKUP_VERSION)
        json.put("createdAt", isoInstant(createdAt))
        json.put("wallets", JSONArray(state.wallets.map { it.toJson() }))
        json.put("expenses", JSONArray(state.expenses.map { it.toJson() }))
        json.put("bills", JSONArray(state.bills.map { it.toJson() }))
        json.put("trash", JSONArray(state.trash.map { it.toJson() }))
        json.put("goals", JSONArray(state.goals.map { it.toJson() }))
        json.put("debts", JSONArray(state.debts.map { it.toJson() }))
        if (!state.items.isEmpty) json.put("items", state.items.toJson())
        json.put("percentReset", state.percentReset.toJson())
        json.put("categories", state.categories.toJson())
        json.put("notifications", state.notifications.toJson())
        json.put("greeting", state.greeting.toJson())
        json.put("homeWalletId", state.homeWalletId)
        json.put("reportWalletId", state.reportWalletId)
        json.put("sidebarCollapsed", state.sidebarCollapsed)
        for ((key, value) in state.extra) putValue(json, key, value)
        return json
    }

    fun serialize(state: AppState, createdAt: Calendar = Dates.now()): String = create(state, createdAt).toString(2)

    @Suppress("UNCHECKED_CAST")
    fun parse(text: String): ParseResult {
        val data = try {
            JSONObject(text)
        } catch (error: Exception) {
            return ParseResult.Error(t("Berkas cadangan tidak dapat dibaca. Pilih berkas .json hasil cadangan."))
        }
        if (data.optString("app") != BACKUP_APP) {
            return ParseResult.Error(t("Berkas ini bukan cadangan Dompet DEN."))
        }
        val version = data.opt("version")
        if (version is Number && version.toInt() > BACKUP_VERSION) {
            return ParseResult.Error(t("Berkas cadangan dari versi aplikasi yang lebih baru."))
        }
        val walletsArray = data.optJSONArray("wallets")
        val expensesArray = data.optJSONArray("expenses")
        if (walletsArray == null || expensesArray == null) {
            return ParseResult.Error(t("Berkas cadangan tidak memuat daftar dompet dan catatan."))
        }
        if (!allObjects(walletsArray) || !allObjects(expensesArray)) {
            return ParseResult.Error(t("Berkas cadangan berisi catatan yang tidak dikenali."))
        }
        val categoriesJson = data.optJSONObject("categories")
        val expenseCategories = categoriesJson?.optJSONArray("expense")?.toStringListSafe()
        val incomeCategories = categoriesJson?.optJSONArray("income")?.toStringListSafe()
        val specialExpense = categoriesJson?.optJSONArray("specialExpense")?.toStringListSafe()
        val notificationsJson = data.optJSONObject("notifications")
        val greetingJson = data.optJSONObject("greeting")
        val document = Document(
            wallets = walletsArray.toObjectListSafe().map { Wallet.fromJson(it) },
            expenses = expensesArray.toObjectListSafe().map { Entry.fromJson(it) },
            bills = Bill.listFrom(data),
            trash = TrashItem.listFrom(data),
            goals = Goal.listFrom(data),
            debts = Debt.listFrom(data),
            items = ItemRules.from(data),
            percentReset = PercentReset.from(data),
            categories = Categories(
                expense = if (!expenseCategories.isNullOrEmpty()) expenseCategories else DEFAULT_CATEGORIES,
                income = if (!incomeCategories.isNullOrEmpty()) incomeCategories else DEFAULT_INCOME_CATEGORIES_LIST,
                specialExpense = specialExpense ?: emptyList(),
                extra = if (categoriesJson == null) emptyMap()
                else extras(categoriesJson, setOf("expense", "income", "specialExpense")),
            ),
            notifications = notificationsJson?.let { NotificationSettings.fromJson(it) } ?: NotificationSettings(),
            greeting = greetingJson?.let { Greeting.fromJson(it) } ?: Greeting(),
            homeWalletId = if (isString(data, "homeWalletId")) data.optString("homeWalletId") else "all",
            reportWalletId = if (isString(data, "reportWalletId")) data.optString("reportWalletId") else "all",
            sidebarCollapsed = data.optBoolean("sidebarCollapsed", false),
            extra = extras(data, KNOWN_KEYS),
        )
        return ParseResult.Ok(document)
    }

    data class Summary(
        val total: Int,
        val expense: Int,
        val income: Int,
        val transfer: Int,
        val firstDate: String,
        val lastDate: String,
        val walletCount: Int,
    )

    fun summary(state: AppState): Summary {
        val expenses = state.expenses
        val dates = expenses.map { it.date }.filter { it.isNotEmpty() }.sorted()
        val first = dates.firstOrNull()?.let { Dates.parseKey(it) }
        val last = dates.lastOrNull()?.let { Dates.parseKey(it) }
        return Summary(
            total = expenses.size,
            expense = expenses.count { it.type != "income" && it.type != "transfer" },
            income = expenses.count { it.type == "income" },
            transfer = expenses.count { it.type == "transfer" },
            firstDate = first?.let { Dates.short(it) } ?: "-",
            lastDate = last?.let { Dates.short(it) } ?: "-",
            walletCount = state.wallets.size,
        )
    }

    /** Same name the web app used, so a device holds one recognisable set of files. */
    fun filename(date: Calendar = Dates.now(), profile: String? = null): String =
        "dompet-den-backup-" + (if (profile == null) "" else "$profile-") + "${Dates.key(date)}.json"

    /** `Date.prototype.toISOString()`: UTC, millisecond precision, trailing Z. */
    fun isoInstant(calendar: Calendar): String {
        val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = calendar.timeInMillis
        }
        return String.format(
            java.util.Locale.US,
            "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ",
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH) + 1,
            utc.get(Calendar.DAY_OF_MONTH),
            utc.get(Calendar.HOUR_OF_DAY),
            utc.get(Calendar.MINUTE),
            utc.get(Calendar.SECOND),
            utc.get(Calendar.MILLISECOND),
        )
    }

    private val KNOWN_KEYS = setOf(
        "app", "version", "createdAt", "wallets", "expenses", "bills", "trash", "goals", "debts", "items", "percentReset", "categories",
        "notifications", "greeting", "homeWalletId", "reportWalletId", "sidebarCollapsed",
    )

    private fun isString(json: JSONObject, key: String) =
        json.has(key) && !json.isNull(key) && json.opt(key) is String

    private fun allObjects(array: JSONArray): Boolean {
        for (index in 0 until array.length()) {
            val value = array.opt(index)
            if (value !is JSONObject) return false
        }
        return true
    }

    /** Called by restore to re-apply defaults, exactly like `normaliseState(restored)`. */
    fun restoredState(document: Document): AppState = com.dompetjatah.app.domain.Normalise.normalise(document.toState())

    @Suppress("unused")
    private fun unusedId() = newId()
}

private fun JSONArray.toStringListSafe(): List<String> {
    val list = ArrayList<String>(length())
    for (index in 0 until length()) {
        if (isNull(index)) continue
        list.add(optString(index, ""))
    }
    return list
}

private fun JSONArray.toObjectListSafe(): List<JSONObject> {
    val list = ArrayList<JSONObject>(length())
    for (index in 0 until length()) {
        optJSONObject(index)?.let { list.add(it) }
    }
    return list
}
