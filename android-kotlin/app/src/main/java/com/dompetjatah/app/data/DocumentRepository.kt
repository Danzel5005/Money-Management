package com.dompetjatah.app.data

import com.dompetjatah.app.t
import android.util.Log
import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Debt
import com.dompetjatah.app.domain.DebtPayment
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.payDebt
import com.dompetjatah.app.domain.removePayment
import com.dompetjatah.app.domain.saveDebt
import com.dompetjatah.app.domain.trashDebt
import com.dompetjatah.app.domain.Greeting
import com.dompetjatah.app.domain.ItemRules
import com.dompetjatah.app.domain.PercentReset
import com.dompetjatah.app.domain.itemKey
import com.dompetjatah.app.domain.Goal
import com.dompetjatah.app.domain.Leftover
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.domain.Normalise
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.answerLeftover
import com.dompetjatah.app.domain.budget
import com.dompetjatah.app.domain.startLeftovers
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.domain.purgeTrash
import com.dompetjatah.app.domain.removeWallet
import com.dompetjatah.app.domain.restoreEntry
import com.dompetjatah.app.domain.trashEntry
import com.dompetjatah.app.domain.today
import com.dompetjatah.app.migration.LegacyLocalStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.util.Calendar

private const val TAG = "DocumentRepository"

/**
 * Where the app's document lives and how it changes.
 *
 * Every mutation goes through [mutate], which writes to disk *first* and only
 * then publishes the new state. A failed write therefore leaves both the file
 * and the screen on the previous, consistent values, the alternative (update
 * the screen, hope the write lands) is how a force-kill loses a transaction the
 * user saw being saved.
 */
class DocumentRepository(private val store: DocumentStore) {

    sealed class Boot {
        /** Nothing was ever saved and this device never ran the old app: onboarding. */
        data object Fresh : Boot()

        /** No native document yet, so the legacy read has to run before deciding. */
        data object MigrationPending : Boot()

        /** Data restored from the Capacitor build. */
        data class Migrated(val walletCount: Int, val entryCount: Int) : Boot()

        /** Existing native data, or an already-migrated install. */
        data class Ready(val state: AppState) : Boot()

        /** The document exists but cannot be read. Never falls through to an empty app. */
        data class Failed(val message: String) : Boot()
    }

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _boot = MutableStateFlow<Boot?>(null)
    val boot: StateFlow<Boot?> = _boot.asStateFlow()

    var saveFailed: Boolean = false
        private set

    fun current(): AppState = _state.value

    /**
     * Startup, in the order the safety rules demand:
     * native document -> legacy localStorage -> onboarding.
     *
     * A read failure never produces an empty app; it produces [Boot.Failed].
     */
    fun boot(): Boot {
        val existing = store.load()
        val resolved = when {
            existing is LoadResult.Loaded -> {
                _state.value = existing.state
                store.markMigrated()
                Boot.Ready(existing.state)
            }
            existing is LoadResult.Failed -> Boot.Failed(existing.message)
            store.hasMigrated() -> {
                // Already migrated once and the file is empty: the user deleted
                // every wallet, which is a legitimate state, not a failure.
                _state.value = Normalise.normaliseState(null)
                Boot.Ready(_state.value)
            }
            // Nothing native yet and this device never migrated. The old app may
            // still hold data, so the caller must read it before showing anything.
            else -> Boot.MigrationPending
        }
        _boot.value = resolved
        return resolved
    }

    /**
     * Handles the outcome of reading the Capacitor build's localStorage.
     *
     * Three outcomes, and the difference between them is the whole point:
     * - read succeeded with data  -> import it
     * - read succeeded with no data but a WebView profile exists -> report a
     *   failed read, never an empty app
     * - read failed -> report a failed read, never an empty app
     *
     * Only a device with no WebView profile at all is a genuine fresh install.
     */
    fun import(
        result: LegacyLocalStorage.Result,
        legacyProfileExists: Boolean,
        seedAppearance: (String?, String?) -> Unit,
    ): Boot {
        when (result) {
            is LegacyLocalStorage.Result.Unavailable -> {
                val outcome = Boot.Failed(t("Data lama tidak dapat dibaca dari HP ini."))
                _boot.value = outcome
                return outcome
            }
            is LegacyLocalStorage.Result.Ok -> {
                val raw = result.state
                if (raw.isNullOrBlank()) {
                    if (legacyProfileExists) {
                        // The old app ran here and stored nothing we can read: treat it
                        // as a failed read rather than dropping the user into an empty app.
                        val outcome = Boot.Failed(t("Data lama tidak ditemukan pada HP ini."))
                        _boot.value = outcome
                        return outcome
                    }
                    seedAppearance(result.theme, result.font)
                    store.markMigrated()
                    val empty = Normalise.normaliseState(null)
                    _state.value = empty
                    val outcome = Boot.Fresh
                    _boot.value = outcome
                    return outcome
                }
                return importRaw(raw, result.theme, result.font, seedAppearance)
            }
        }
    }

    /** Writes the legacy document exactly once, verifies it, then lets the import proceed. */
    private fun importRaw(
        raw: String,
        theme: String?,
        font: String?,
        seedAppearance: (String?, String?) -> Unit,
    ): Boot {
        // Raw bytes first, before any parsing: the recovery screen exports this file.
        if (!store.writeLegacyRaw(raw)) {
            Log.e(TAG, "Legacy document could not be preserved on disk")
            val result = Boot.Failed(t("Data lama tidak dapat disimpan."))
            _boot.value = result
            return result
        }
        seedAppearance(theme, font)
        val imported = when (val parsed = com.dompetjatah.app.domain.StateLoader.load(raw)) {
            is LoadResult.Loaded -> parsed.state
            is LoadResult.Empty -> parsed.state
            is LoadResult.Failed -> {
                val result = Boot.Failed(parsed.message)
                _boot.value = result
                return result
            }
        }
        if (!store.save(imported)) {
            val result = Boot.Failed(t("Data lama tidak dapat disimpan ke HP."))
            _boot.value = result
            return result
        }
        val verifyRead = store.load()
        val verified = verifyRead is LoadResult.Loaded && store.verify(verifyRead.state, imported)
        if (!verified) {
            val result = Boot.Failed(t("Data lama tidak dapat diverifikasi."))
            _boot.value = result
            return result
        }
        store.markMigrated()
        _state.value = imported
        val result = Boot.Migrated(imported.wallets.size, imported.expenses.size)
        _boot.value = result
        return result
    }

    /** Used by the recovery screen's "Coba lagi". */
    fun retryLoad(): Boot = boot()

    fun dismissBoot() {
        val existing = _state.value
        _boot.value = Boot.Ready(existing)
    }

    /**
     * Applies [transform] and persists it. Returning null from the transform means
     * "nothing changed" and skips the write entirely.
     */
    fun mutate(transform: (AppState) -> AppState?): Boolean {
        val previous = _state.value
        val next = transform(previous) ?: return true
        val document = Normalise.normalise(next)
        if (!store.save(document)) {
            saveFailed = true
            Log.e(TAG, "Document save failed; state left unchanged")
            return false
        }
        saveFailed = false
        _state.value = document
        return true
    }

    /** Restore from a backup: atomic, and a failure leaves today's data intact. */
    fun restore(document: Backup.Document): Boolean {
        val restored = Backup.restoredState(document)
        if (!store.save(restored)) {
            Log.e(TAG, "Backup restore could not be saved; keeping existing data")
            return false
        }
        _state.value = restored
        return true
    }

    fun replaceRawForDebug(raw: String): Boolean = store.saveRaw(raw).also { ok ->
        if (ok) store.load().let { if (it is LoadResult.Loaded) _state.value = it.state }
    }

    // Wallet operations

    fun addWallet(name: String, amount: Long, dailyAllowance: Long?, edit: (Wallet) -> Wallet = { it }): Boolean = mutate { state ->
        val day = Dates.key(today())
        state.copy(
            wallets = state.wallets + edit(Wallet(
                id = newId(),
                name = name.trim().ifEmpty { "Dompet Utama" },
                amount = amount,
                dailyAllowance = dailyAllowance,
                startDate = day,
                leftover = Leftover(day),
            )),
        )
    }

    fun updateWallet(id: String, name: String, amount: Long, dailyAllowance: Long?, edit: (Wallet) -> Wallet = { it }): Boolean = mutate { state ->
        state.copy(
            wallets = state.wallets.map {
                if (it.id != id) it
                else edit(
                    it.copy(
                        name = name.trim().ifEmpty { "Dompet Utama" },
                        amount = amount,
                        dailyAllowance = dailyAllowance,
                    ),
                )
            },
        )
    }

    /** Deletes the wallet with its balance and its own records; see [removeWallet]. */
    fun deleteWallet(id: String): Boolean = mutate { removeWallet(it, id) }

    // Transactions

    /** [store] is the shop a notification named, so its name is never counted as an item. */
    fun addExpense(entry: Entry, store: String? = null): Boolean = mutate { state ->
        val key = itemKey(store.orEmpty())
        state.copy(
            expenses = state.expenses + entry,
            items = if (key.isEmpty()) state.items else state.items.copy(stores = state.items.stores + key),
        )
    }

    fun updateExpense(entry: Entry): Boolean = mutate { state ->
        state.copy(expenses = state.expenses.map { if (it.id == entry.id) entry else it })
    }

    fun deleteExpense(id: String): Boolean = mutate { state ->
        state.copy(expenses = state.expenses.filterNot { it.id == id })
    }

    /** Deletes to the trash; false when the document could not be written. */
    fun trash(id: String, keepBalance: Boolean): Boolean = mutate { trashEntry(it, id, keepBalance, Dates.key(today())) }

    /** False when nothing was put back: no wallet left for it, or the write failed. */
    fun restoreFromTrash(id: String): Boolean = restoreEntry(current(), id)?.let { next -> mutate { next } } ?: false

    /** Null empties the trash. */
    fun deleteFromTrash(id: String?): Boolean = mutate { state ->
        state.copy(trash = if (id == null) emptyList() else state.trash.filterNot { it.id == id })
    }

    /** Once per app start, new day and restore: old trash goes, new wallets start counting leftovers. */
    fun dailyUpkeep(): Boolean = mutate { state ->
        val purged = purgeTrash(state, today())
        startLeftovers(purged ?: state, today()) ?: purged
    }

    fun answerLeftover(walletId: String, add: Boolean): Boolean = mutate { state ->
        state.copy(wallets = state.wallets.map { if (it.id == walletId) answerLeftover(it, add, Dates.key(today())) else it })
    }

    fun deleteTransfer(id: String): Boolean = mutate { state ->
        state.copy(expenses = state.expenses.filterNot { it.id == id || it.linkedTransferId == id })
    }

    /** Transfer plus its admin fee, written as one document change. */
    fun saveTransfer(transfer: Entry, previousId: String?): Boolean = mutate { state ->
        val kept = state.expenses.filterNot { entry ->
            if (entry.type == TYPE_TRANSFER) entry.id == (previousId ?: transfer.id)
            else entry.linkedTransferId == (previousId ?: transfer.id)
        }
        val next = kept.toMutableList()
        next.add(transfer)
        val fee = transfer.fee ?: 0L
        if (fee > 0) {
            next.add(
                Entry(
                    id = newId(),
                    type = "expense",
                    walletId = transfer.fromWalletId,
                    amount = fee,
                    category = "Biaya Admin",
                    note = "Biaya admin transfer",
                    date = transfer.date,
                    time = transfer.time,
                    timestamp = transfer.timestamp,
                    linkedTransferId = transfer.id,
                ),
            )
        }
        val categories = if (fee > 0 && !state.categories.expense.contains("Biaya Admin")) {
            state.categories.copy(expense = state.categories.expense + "Biaya Admin")
        } else {
            state.categories
        }
        state.copy(expenses = next, categories = categories)
    }

    // Bills

    fun saveBill(bill: Bill): Boolean = mutate { state ->
        state.copy(
            bills = if (state.bills.any { it.id == bill.id }) state.bills.map { if (it.id == bill.id) bill else it }
            else state.bills + bill,
        )
    }

    fun deleteBill(id: String): Boolean = mutate { state -> state.copy(bills = state.bills.filterNot { it.id == id }) }

    /** Marks one due date; a payment recorded with it lands in the same write. */
    fun setBillPaid(id: String, due: String, paid: Boolean, payment: Entry? = null): Boolean = mutate { state ->
        state.copy(
            bills = state.bills.map { if (it.id == id) it.withPaid(due, paid) else it },
            expenses = state.expenses + listOfNotNull(payment),
        )
    }

    fun saveGoal(goal: Goal): Boolean = mutate { state ->
        state.copy(
            goals = if (state.goals.any { it.id == goal.id }) state.goals.map { if (it.id == goal.id) goal else it }
            else state.goals + goal,
        )
    }

    fun saveDebt(debt: Debt, walletId: String?, time: String): Boolean = mutate { saveDebt(it, debt, walletId, time) }

    fun payDebt(debtId: String, payment: DebtPayment, walletId: String?, time: String): Boolean =
        mutate { payDebt(it, debtId, payment, walletId, time) }

    fun removePayment(debtId: String, paymentId: String): Boolean = mutate { removePayment(it, debtId, paymentId) }

    fun trashDebt(id: String): Boolean = mutate { trashDebt(it, id, Dates.key(today())) }

    fun deleteGoal(id: String): Boolean = mutate { state -> state.copy(goals = state.goals.filterNot { it.id == id }) }

    // Categories

    fun addCategory(type: String, name: String, special: Boolean): Boolean = mutate { state ->
        if (state.categories.forType(type).contains(name)) return@mutate null
        val categories = when (type) {
            TYPE_INCOME -> state.categories.copy(income = state.categories.income + name)
            else -> state.categories.copy(expense = state.categories.expense + name)
        }
        state.copy(
            categories = if (special && type != TYPE_INCOME) {
                categories.copy(specialExpense = categories.specialExpense + name)
            } else {
                categories
            },
        )
    }

    fun updateCategory(type: String, oldName: String, name: String, special: Boolean): Boolean = mutate { state ->
        if (name != oldName && state.categories.forType(type).contains(name)) return@mutate null
        val list = state.categories.forType(type).map { if (it == oldName) name else it }
        var categories = when (type) {
            TYPE_INCOME -> state.categories.copy(income = list)
            else -> state.categories.copy(expense = list)
        }
        // Renaming a category also renames it on the records that use it.
        val expenses = state.expenses.map {
            if (it.type == type && it.category == oldName) it.copy(category = name) else it
        }
        if (type != TYPE_INCOME) {
            val withoutOld = categories.specialExpense.filterNot { it == oldName || it == name }
            categories = categories.copy(specialExpense = if (special) withoutOld + name else withoutOld)
        }
        state.copy(categories = categories, expenses = expenses)
    }

    fun deleteCategory(type: String, name: String): Boolean {
        if (name == "Lainnya") return false
        return mutate { state ->
            val used = state.expenses.any { it.type == type && it.category == name }
            val list = state.categories.forType(type)
            val withFallback = if (used && !list.contains("Lainnya")) list + "Lainnya" else list
            val categories = when (type) {
                TYPE_INCOME -> state.categories.copy(income = withFallback.filterNot { it == name })
                else -> state.categories.copy(
                    expense = withFallback.filterNot { it == name },
                    specialExpense = state.categories.specialExpense.filterNot { it == name },
                )
            }
            state.copy(
                categories = categories,
                expenses = if (used) {
                    state.expenses.map {
                        if (it.type == type && it.category == name) it.copy(category = "Lainnya") else it
                    }
                } else {
                    state.expenses
                },
            )
        }
    }

    // Preferences that live in the document

    fun setGreeting(header: String, footer: String): Boolean = mutate { state ->
        state.copy(greeting = Greeting(header = header, footer = footer))
    }

    fun setPercentReset(reset: PercentReset): Boolean = mutate { state -> state.copy(percentReset = reset) }

    fun setItemRules(change: (ItemRules) -> ItemRules): Boolean = mutate { state -> state.copy(items = change(state.items)) }

    /** Shops of the captures accepted before items were tracked; writes only when one is new. */
    fun addStores(names: List<String>): Boolean = mutate { state ->
        val stores = state.items.stores + names.map(::itemKey).filter { it.isNotEmpty() }
        if (stores.size == state.items.stores.size) null else state.copy(items = state.items.copy(stores = stores))
    }

    fun setNotifications(settings: NotificationSettings): Boolean = mutate { state ->
        state.copy(notifications = settings.copy(extra = state.notifications.extra))
    }

    fun setReportWallet(id: String): Boolean = mutate { state -> state.copy(reportWalletId = id) }

    fun setSidebarCollapsed(collapsed: Boolean): Boolean = mutate { state ->
        state.copy(sidebarCollapsed = collapsed)
    }

    fun setSelectedDate(date: String?): Boolean = mutate { state -> state.copy(selectedDate = date) }

    /** Wallet balance with every record applied, used by every validation rule. */
    fun balanceOf(wallet: Wallet, state: AppState = _state.value): Long = getWalletBalance(wallet, state.expenses)

    /** Wallet totals used by the notification snapshot. */
    fun notificationWallets(state: AppState, date: Calendar): List<com.dompetjatah.app.domain.WalletBudget> =
        state.budget(date).wallets

    fun exportJson(state: AppState = _state.value): JSONObject = Backup.create(state)

    @Suppress("unused")
    private fun emptyCategories() = Categories()
}

/** Exposed for the migration test: the exact shape written to disk. */
internal fun rawDocumentOf(state: AppState): String = state.toJson().toString()
