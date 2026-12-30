package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Loading rules, ported from `normaliseState` and `migrateLegacyState`.
 *
 * Three shapes exist on real devices: the current multi-wallet document, the
 * single-wallet document from before wallets were plural, and a document that
 * cannot be read at all. Only the last one produces an empty app, and the caller
 * decides that, never this function.
 */
object Normalise {

    /** True when the JSON is a usable document; false means "read failed", not "empty". */
    fun isDocument(json: JSONObject?): Boolean = json != null && json.has("expenses") && json.optJSONArray("expenses") != null

    fun normaliseState(json: JSONObject?): AppState {
        val base = if (json != null && json.optJSONArray("expenses") != null) migrateLegacyState(json) else null
        val merged = base ?: AppState()
        return normalise(merged)
    }

    fun migrateLegacyState(saved: JSONObject): AppState? {
        val walletsArray = saved.optJSONArray("wallets")
        if (walletsArray != null) {
            val wallets = walletsArray.toObjectList().map { Wallet.fromJson(it) }
            val firstWalletId = wallets.firstOrNull()?.id
            val expenses = saved.optJSONArray("expenses").toObjectList().map { raw ->
                migrateEntry(raw, firstWalletId, forceWalletId = null)
            }
            // Every non-wallet field survives the migration exactly as saved: the
            // web app spread `...saved` here, so notification times, the greeting
            // and the chosen wallets were never reset by an update.
            return AppState(
                wallets = wallets,
                expenses = expenses,
                bills = Bill.listFrom(saved),
                trash = TrashItem.listFrom(saved),
                goals = Goal.listFrom(saved),
                debts = Debt.listFrom(saved),
                items = ItemRules.from(saved),
                percentReset = PercentReset.from(saved),
                categories = migrateCategories(saved, fallbackFromArray = true),
                notifications = saved.optJSONObject("notifications")?.let { NotificationSettings.fromJson(it) }
                    ?: NotificationSettings(),
                greeting = saved.optJSONObject("greeting")?.let { Greeting.fromJson(it) } ?: Greeting(),
                homeWalletId = saved.optString("homeWalletId", "all").ifEmpty { "all" },
                reportWalletId = saved.optString("reportWalletId", "all").ifEmpty { "all" },
                sidebarCollapsed = saved.optBoolean("sidebarCollapsed", false),
                selectedDate = saved.optStringOrNull("selectedDate"),
                extra = extras(saved, KNOWN_STATE_KEYS),
            )
        }
        val legacyWallet = saved.optJSONObject("wallet") ?: return null
        val wallet = Wallet.fromJson(legacyWallet).copy(
            id = "wallet-default",
            dailyAllowance = if (legacyWallet.has("dailyAllowance") && !legacyWallet.isNull("dailyAllowance")) {
                legacyWallet.optDouble("dailyAllowance").toLong()
            } else {
                getDailyAllowance(Wallet.fromJson(legacyWallet), startOf(Dates.now()))
            },
        )
        val expenses = saved.optJSONArray("expenses").toObjectList().map { raw ->
            migrateEntry(raw, wallet.id, forceWalletId = wallet.id)
        }
        return AppState(
            wallets = listOf(wallet),
            expenses = expenses,
            bills = Bill.listFrom(saved),
            categories = migrateCategories(saved, fallbackFromArray = true).copy(
                income = DEFAULT_INCOME_CATEGORIES_LIST,
                specialExpense = emptyList(),
            ),
            notifications = saved.optJSONObject("notifications")?.let { NotificationSettings.fromJson(it) }
                ?: NotificationSettings(),
            greeting = saved.optJSONObject("greeting")?.let { Greeting.fromJson(it) } ?: Greeting(),
            homeWalletId = "all",
            reportWalletId = "all",
            extra = extras(saved, KNOWN_STATE_KEYS + "wallet"),
        )
    }

    /**
     * Old entries carried no `type`, used "Pemasukan" as the income category and
     * had no fee column. Each rule here changed real records at some point, so
     * they are applied in the same order the web app did.
     */
    private fun migrateEntry(raw: JSONObject, defaultWalletId: String?, forceWalletId: String?): Entry {
        val entry = Entry.fromJson(raw)
        val rawType = raw.optString("type")
        val type = if (rawType == TYPE_INCOME || rawType == TYPE_TRANSFER) rawType else TYPE_EXPENSE
        val category = if (type == TYPE_INCOME && entry.category == "Pemasukan") "Lainnya" else entry.category
        val walletId = when {
            type == TYPE_TRANSFER -> null
            forceWalletId != null -> forceWalletId
            else -> entry.walletId ?: defaultWalletId
        }
        val fee = if (type == TYPE_TRANSFER) {
            val value = raw.opt("fee")
            val number = when (value) {
                is Number -> value.toDouble()
                is String -> value.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            if (number.isNaN()) 0L else maxOf(0L, number.toLong())
        } else {
            entry.fee
        }
        return entry.copy(type = type, category = category, walletId = walletId, fee = fee)
    }

    private fun migrateCategories(saved: JSONObject, fallbackFromArray: Boolean): Categories {
        val categories = saved.optJSONObject("categories")
        if (categories != null) return Categories.fromJson(categories)
        val legacyArray = saved.optJSONArray("categories")
        val expense = if (fallbackFromArray && legacyArray != null) legacyArray.toStringList() else DEFAULT_CATEGORIES
        return Categories(expense = expense)
    }

    /** Defaults and repair rules that apply to every load, including after a restore. */
    fun normalise(state: AppState): AppState {
        val expense = state.categories.expense.ifEmpty { DEFAULT_CATEGORIES }
        val income = state.categories.income.ifEmpty { DEFAULT_INCOME_CATEGORIES_LIST }
        val needsAdminFee = state.expenses.any { it.linkedTransferId != null } && !expense.contains("Biaya Admin")
        return state.copy(
            categories = state.categories.copy(
                expense = if (needsAdminFee) expense + "Biaya Admin" else expense,
                income = income,
            ),
            notifications = NotificationSettings(
                enabled = state.notifications.enabled,
                times = state.notifications.times.ifEmpty { DEFAULT_NOTIFICATION_TIMES },
            ),
            greeting = Greeting(header = state.greeting.header, footer = state.greeting.footer),
            homeWalletId = state.homeWalletId.ifEmpty { "all" },
            reportWalletId = state.reportWalletId.ifEmpty { "all" },
        )
    }

    private val KNOWN_STATE_KEYS = setOf(
        "wallets", "expenses", "bills", "trash", "goals", "debts", "items", "percentReset", "categories", "notifications", "greeting",
        "homeWalletId", "reportWalletId", "sidebarCollapsed", "selectedDate",
    )
}

/** Reads a saved document, distinguishing "nothing saved" from "saved but broken". */
sealed class LoadResult {
    data class Empty(val state: AppState) : LoadResult()
    data class Loaded(val state: AppState) : LoadResult()
    data class Failed(val raw: String?, val message: String) : LoadResult()
}

object StateLoader {
    fun load(raw: String?): LoadResult {
        if (raw == null || raw.isBlank()) return LoadResult.Empty(Normalise.normaliseState(null))
        val json = try {
            JSONObject(raw)
        } catch (error: Exception) {
            return LoadResult.Failed(raw, t("Data Dompet DEN tidak dapat dibaca."))
        }
        if (!Normalise.isDocument(json)) {
            // A document without wallets/expenses is still a document: it means onboarding.
            return LoadResult.Empty(Normalise.normaliseState(json))
        }
        return try {
            LoadResult.Loaded(Normalise.normaliseState(json))
        } catch (error: Exception) {
            LoadResult.Failed(raw, t("Data Dompet DEN tidak dapat dibaca."))
        }
    }
}

/** Helper so the migration test can build a JSONArray of strings. */
internal fun listOfStrings(values: List<String>): JSONArray = JSONArray(values)

/** Exposed for tests: the legacy single-wallet document shape. */
fun legacySingleWalletJson(wallet: JSONObject, expenses: JSONArray, categories: JSONArray?): JSONObject =
    JSONObject().apply {
        put("wallet", wallet)
        put("expenses", expenses)
        if (categories != null) put("categories", categories)
    }

@Suppress("unused")
private fun Calendar.placeholder() = Unit
