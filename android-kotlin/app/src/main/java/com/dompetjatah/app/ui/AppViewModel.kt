package com.dompetjatah.app.ui

import com.dompetjatah.app.ui.components.DELETED_WALLET
import com.dompetjatah.app.widget.WalletWidget
import com.dompetjatah.app.widget.WidgetPrefs
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.native.BugReport
import com.dompetjatah.app.native.Downloads
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.data.DocumentRepository
import com.dompetjatah.app.data.DocumentStore
import com.dompetjatah.app.data.NavIconStore
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.DEFAULT_GREETING_HEADER
import com.dompetjatah.app.domain.DEFAULT_NOTIFICATION_TIMES
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Greeting
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.Normalise
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.buildNotificationSnapshot
import com.dompetjatah.app.domain.calculateWalletsBudget
import com.dompetjatah.app.domain.getTransferBalances
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.migration.LegacyLocalStorage
import com.dompetjatah.app.native.PdfExporter
import com.dompetjatah.app.native.BillReminder
import com.dompetjatah.app.native.Reminders
import com.dompetjatah.app.ui.components.CustomNavIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Everything the screens can do, in one place.
 *
 * Screens never write to the repository directly: an action either changes
 * session state (a sheet, a filter) or asks the repository for a document
 * change, and only a change the repository persisted is reflected here.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = DocumentStore(application)
    private val repository = DocumentRepository(store)
    private val appearance = AppearancePrefs(application)
    private val navIcons = NavIconStore(application, appearance)
    private val widgetPrefs = WidgetPrefs(application)

    private val _ui = MutableStateFlow(
        UiState(
            theme = appearance.theme,
            font = appearance.font,
            glass = appearance.glass,
            widgetWallets = widgetPrefs.walletIds,
            widgetTotal = widgetPrefs.showTotal,
            widgetBackground = widgetPrefs.background,
            todayKey = Dates.key(Dates.now()),
        ),
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var toastCounter = 0L
    private var lastDayKey = Dates.key(Dates.now())
    private val hiddenSheets = mutableSetOf<String>()

    init {
        viewModelScope.launch { start() }
        viewModelScope.launch { refreshNavIcons() }
    }

    // -----------------------------------------------------------------------
    // Startup and migration
    // -----------------------------------------------------------------------

    private suspend fun start() {
        val result = withContext(Dispatchers.IO) { repository.boot() }
        when (result) {
            is DocumentRepository.Boot.Failed -> {
                _ui.update { it.copy(ready = true, migrationFailed = result.message) }
                return
            }
            is DocumentRepository.Boot.MigrationPending -> Unit
            is DocumentRepository.Boot.Fresh,
            is DocumentRepository.Boot.Ready,
            is DocumentRepository.Boot.Migrated,
            -> Unit
        }
        // The native document is absent and this device never migrated: read the
        // Capacitor build's localStorage before deciding anything.
        if (result is DocumentRepository.Boot.MigrationPending) {
            // The read hops to the main thread internally: WebView requires it.
            val legacy = LegacyLocalStorage.read(getApplication())
            val profile = withContext(Dispatchers.IO) { LegacyLocalStorage.legacyDocumentOnDisk(getApplication()) }
            val imported = withContext(Dispatchers.IO) {
                repository.import(legacy, profile) { theme, font -> appearance.seedIfAbsent(theme, font) }
            }
            if (imported is DocumentRepository.Boot.Failed) {
                _ui.update {
                    it.copy(
                        ready = true,
                        migrationFailed = imported.message,
                        theme = appearance.theme,
                        font = appearance.font,
                    )
                }
                return
            }
        }
        publishReady()
    }

    private fun publishReady() {
        val state = repository.current()
        _ui.update {
            it.copy(
                ready = true,
                state = state,
                budget = budgetOf(state),
                theme = appearance.theme,
                font = appearance.font,
                selectedDate = state.selectedDate ?: Dates.key(Dates.now()),
                calendarYear = Dates.now().get(Calendar.YEAR),
                calendarMonth = Dates.now().get(Calendar.MONTH),
                reportFrom = "${Dates.key(Dates.now()).take(7)}-01",
                reportTo = Dates.key(Dates.now()),
                migrationFailed = null,
            )
        }
        syncNotifications()
        refreshAutoCapture()
    }

    private fun budgetOf(state: AppState) = calculateWalletsBudget(
        state.wallets,
        state.expenses,
        Dates.now(),
        state.categories.specialExpense,
    )

    /** Called from the recovery screen's "Coba lagi". */
    fun retryStartup() {
        viewModelScope.launch {
            _ui.update { it.copy(migrationFailed = null, ready = false) }
            start()
        }
    }

    /** Exports the untouched legacy bytes when they exist, otherwise the current document. */
    fun exportRawLegacy() {
        val context = getApplication<Application>()
        val raw = store.legacyStateFile.takeIf { it.exists() }?.readText(Charsets.UTF_8)
            ?: store.readRaw()
        val file = raw?.let { PdfExporter.writeBackup(context, "dompet-den-data-mentah.json", it) }
        if (file == null) {
            toast("Data mentah tidak dapat disimpan.")
            return
        }
        saveToDownloads(file, "application/json", "Data mentah tidak dapat disimpan.")
    }

    // -----------------------------------------------------------------------
    // Navigation
    // -----------------------------------------------------------------------

    fun setView(view: View) {
        if (_ui.value.view == view) return
        _ui.update { it.copy(view = view) }
        refreshTodayIfNeeded()
    }

    fun setSidebarCollapsed(collapsed: Boolean) {
        repository.setSidebarCollapsed(collapsed)
        _ui.update { it.copy(state = repository.current(), saveFailed = repository.saveFailed) }
    }

    fun shiftCalendarMonth(delta: Int) {
        _ui.update {
            val next = Dates.addMonthsClamped(
                Calendar.getInstance().apply {
                    clear()
                    set(it.calendarYear, it.calendarMonth, 1)
                },
                delta,
            )
            it.copy(
                calendarYear = next.get(Calendar.YEAR),
                calendarMonth = next.get(Calendar.MONTH),
            )
        }
    }

    fun selectDate(dateKey: String) {
        _ui.update { it.copy(selectedDate = dateKey) }
        repository.setSelectedDate(dateKey)
    }

    fun setReportWallet(walletId: String) {
        repository.setReportWallet(walletId)
        _ui.update { it.copy(state = repository.current(), saveFailed = repository.saveFailed) }
    }

    fun setReportPeriod(period: String) {
        _ui.update { it.copy(reportPeriod = period) }
    }

    fun setReportType(type: String) {
        _ui.update { it.copy(reportType = type, listLimit = 30) }
    }

    fun setReportRange(range: String) {
        _ui.update { it.copy(reportRange = range) }
    }

    fun setReportDates(from: String, to: String) {
        _ui.update { it.copy(reportFrom = from, reportTo = to) }
    }

    fun loadMore() {
        _ui.update { it.copy(listLimit = it.listLimit + 30) }
    }

    /**
     * Rolls "today" over at midnight and when the app comes back to the front, the
     * same rule `refreshToday` applied in the web build.
     */
    fun refreshToday() {
        refreshTodayIfNeeded()
        refreshAutoCapture()
    }

    private fun refreshTodayIfNeeded() {
        val key = Dates.key(Dates.now())
        if (key == lastDayKey && _ui.value.todayKey == key) return
        lastDayKey = key
        _ui.update {
            it.copy(
                todayKey = key,
                budget = budgetOf(it.state),
                calendarYear = Dates.now().get(Calendar.YEAR),
                calendarMonth = Dates.now().get(Calendar.MONTH),
            )
        }
        syncNotifications()
    }

    // -----------------------------------------------------------------------
    // Sheets
    // -----------------------------------------------------------------------

    fun openSheet(sheet: Sheet) {
        hiddenSheets.clear()
        // Inside a stacked modal (an edit card, its delete confirmation) the next one replaces it.
        _ui.update {
            if (it.overSheet != null) it.copy(overSheet = sheet, overVisible = true)
            else it.copy(sheet = sheet, sheetVisible = true)
        }
    }

    /** Opens [sheet] on top of the visible one, or on its own when none is open. */
    private fun openOnTop(sheet: Sheet) {
        val current = _ui.value
        if (current.sheet != null && current.sheetVisible && current.overSheet == null) {
            _ui.update { it.copy(overSheet = sheet, overVisible = true) }
        } else {
            openSheet(sheet)
        }
    }

    fun openAllEntries(type: String) = openSheet(Sheet.AllEntries(type))

    /** Back on Beranda with nothing open asks before leaving. */
    fun confirmExit() = confirm(
        title = "Keluar dari aplikasi?",
        message = "Semua catatanmu sudah tersimpan otomatis.",
        confirmLabel = "Keluar",
        danger = false,
        action = ConfirmAction.ExitApp,
    )

    /** Opens Atur with the time picker already visible, as the web app did. */
    fun openTimePicker(target: String, key: String) {
        val current = if (target == "draft") _ui.value.addTimeDraft else key
        val time = if (Dates.parseTime(current) != null) current else "12:00"
        _ui.update { it.copy(timePicker = Sheet.TimePicker(target, key, time)) }
    }

    // Each wheel changes only its own half, read from the current state. Passing the
    // pair let a wheel write back the other half as it was when the picker opened.
    fun pickHour(hour: Int) = editPickedTime { Dates.withHour(it, hour) }

    fun pickMinute(minute: Int) = editPickedTime { Dates.withMinute(it, minute) }

    private fun editPickedTime(change: (String) -> String) {
        _ui.update { state ->
            state.copy(timePicker = state.timePicker?.let { it.copy(time = change(it.time)) })
        }
    }

    fun applyTimePicker() {
        val picker = _ui.value.timePicker ?: return
        if (picker.target == "draft") {
            _ui.update { it.copy(addTimeDraft = picker.time, timePicker = null) }
        } else {
            setNotificationTime(picker.key, picker.time)
            _ui.update { it.copy(timePicker = null) }
        }
    }

    fun closeTimePicker() {
        _ui.update { it.copy(timePicker = null) }
    }

    /** Closes the top modal; a stacked one goes back to the sheet under it. */
    fun closeSheet() {
        if (_ui.value.sheet == null && _ui.value.overSheet == null) return
        hiddenSheets.clear()
        _ui.update { it.withTopClosed() }
    }

    fun hideSheetTemporarily() {
        val sheet = _ui.value.sheet ?: return
        hiddenSheets.add(sheetKey(sheet))
        _ui.update { it.copy(sheetVisible = false) }
    }

    fun restoreHiddenSheet() {
        val sheet = _ui.value.sheet
        if (sheet != null && hiddenSheets.remove(sheetKey(sheet))) {
            _ui.update { it.copy(sheetVisible = true) }
        }
    }

    private fun sheetKey(sheet: Sheet): String = sheet::class.simpleName ?: "sheet"

    fun openTransactionChoice() = openSheet(Sheet.TransactionChoice)

    fun openExpense(captureId: String? = null, row: PendingCaptureRow? = null) {
        openSheet(
            Sheet.TransactionEntry(
                entryType = row?.type ?: TYPE_EXPENSE,
                prefillAmount = row?.amount,
                prefillCategory = row?.suggestedCategory,
                prefillNote = row?.merchant,
                captureId = captureId ?: row?.id,
            ),
        )
    }

    fun openBillForm(editingId: String? = null) {
        refreshNotificationPermission()
        val ui = _ui.value
        openSheet(Sheet.BillForm(editingId, date = maxOf(ui.selectedDate ?: ui.todayKey, ui.todayKey)))
    }

    /** The payment goes through the normal expense form, so wallet and balance rules apply. */
    fun payBill(bill: Bill, due: String) = openSheet(
        Sheet.TransactionEntry(
            prefillAmount = bill.amount,
            prefillCategory = "Tagihan",
            prefillNote = bill.name,
            bill = Sheet.BillDetail(bill.id, due),
        ),
    )

    fun openIncome() = openSheet(Sheet.TransactionEntry(entryType = TYPE_INCOME))

    /** Every row on every page edits through here; a transfer has its own form. */
    fun openEditEntry(id: String) {
        val entry = _ui.value.expenses.firstOrNull { it.id == id } ?: return
        openOnTop(editSheet(entry))
    }

    fun openTransfer(editingId: String? = null) = openSheet(Sheet.Transfer(editingId))

    fun openSettings() {
        openSheet(Sheet.Wallets)
        refreshNotificationPermission()
    }

    fun confirm(
        title: String,
        message: String,
        confirmLabel: String,
        danger: Boolean,
        action: ConfirmAction,
    ) {
        openSheet(Sheet.Confirmation(title, message, confirmLabel, danger, action))
    }

    // -----------------------------------------------------------------------
    // Toasts
    // -----------------------------------------------------------------------

    fun toast(message: String, undo: UndoAction? = null, long: Boolean = undo != null) {
        toastCounter += 1
        val id = toastCounter
        _ui.update { it.copy(toast = Toast(message, undo, id)) }
        viewModelScope.launch {
            delay(if (long) 5_000 else 2_800)
            _ui.update { current -> if (current.toast?.id == id) current.copy(toast = null) else current }
        }
    }

    fun undo(action: UndoAction) {
        dismissToast()
        when (action) {
            is UndoAction.Transfer -> undoLastTransfer(action.transferId)
            is UndoAction.CaptureAccept -> AutoCaptureActions.undoAccept(this, action)
            is UndoAction.CaptureIgnore -> AutoCaptureActions.undoIgnore(this, action)
        }
    }

    fun dismissToast() {
        _ui.update { it.copy(toast = null) }
    }

    // -----------------------------------------------------------------------
    // Setup and wallets
    // -----------------------------------------------------------------------

    fun createFirstWallet(name: String, amount: Long, dailyAllowance: Long?): Boolean {
        val created = repository.addWallet(name, amount, dailyAllowance)
        if (!created) {
            toast("Penyimpanan gagal. Periksa ruang perangkat.")
            return false
        }
        publishReady()
        requestNotificationPermission()
        return true
    }

    fun saveWallet(editingId: String?, name: String, amount: Long, dailyAllowance: Long?): Boolean {
        val saved = if (editingId == null) {
            repository.addWallet(name, amount, dailyAllowance)
        } else {
            repository.updateWallet(editingId, name, amount, dailyAllowance)
        }
        if (!saved) {
            toast("Penyimpanan gagal. Periksa ruang perangkat.")
            return false
        }
        _ui.update {
            it.copy(state = repository.current(), budget = budgetOf(repository.current())).withTopClosed()
        }
        syncNotifications()
        toast(if (editingId == null) "Dompet ditambahkan." else "Dompet diperbarui.")
        return true
    }

    /** False when the document could not be written; the wallet is then still there. */
    fun deleteWallet(id: String): Boolean {
        val name = _ui.value.wallets.firstOrNull { it.id == id }?.name
        if (!repository.deleteWallet(id)) return false
        widgetPrefs.walletIds = widgetPrefs.walletIds?.minus(id)?.ifEmpty { null }
        _ui.update {
            val state = repository.current()
            it.copy(
                state = state,
                budget = budgetOf(state),
                // After the last one the first-wallet screen takes over; it leads back to Beranda.
                view = if (state.wallets.isEmpty()) View.Home else it.view,
            ).withTopClosed()
        }
        publishWidget()
        syncNotifications()
        toast("Dompet ${name ?: ""} dihapus.")
        return true
    }

    /** A wallet card on Beranda opens Laporan, already narrowed to that wallet. */
    fun openWalletReport(id: String) {
        setReportWallet(id)
        setView(View.Reports)
    }

    // -----------------------------------------------------------------------
    // Transactions
    // -----------------------------------------------------------------------

    data class ExpenseInput(
        val amount: Long,
        val walletId: String,
        val category: String,
        val note: String,
        val entryType: String,
        val editingId: String? = null,
        val captureId: String? = null,
        /** Only a capture supplies this: the record keeps the notification's clock. */
        val time: String? = null,
        val bill: Sheet.BillDetail? = null,
    )

    /** Returns an error message, or null when the record was written. */
    fun saveExpense(input: ExpenseInput): String? {
        val state = _ui.value.state
        val wallet = state.wallets.firstOrNull { it.id == input.walletId }
            ?: return "Periksa nominal, dompet, dan kategori transaksi."
        if (!Money.isSafe(input.amount) || input.amount <= 0) {
            return "Periksa nominal, dompet, dan kategori transaksi."
        }
        if (!state.categories.forType(input.entryType).contains(input.category)) {
            return "Periksa nominal, dompet, dan kategori transaksi."
        }
        if (input.entryType == TYPE_EXPENSE) {
            val available = getWalletBalance(
                wallet,
                state.expenses.filter { it.id != input.editingId },
            )
            if (input.amount > available) {
                return "Nominal melebihi saldo tersedia ${Money.formatRupiah(available)} di ${wallet.name}. " +
                    "Kurangi nominal atau pilih dompet lain."
            }
        }
        val previous = input.editingId?.let { id -> state.expenses.firstOrNull { it.id == id } }
        val recordedAt = Calendar.getInstance()
        val date = previous?.date ?: Dates.key(recordedAt)
        val time = previous?.time ?: input.time ?: String.format(
            java.util.Locale.US, "%02d:%02d",
            recordedAt.get(Calendar.HOUR_OF_DAY), recordedAt.get(Calendar.MINUTE),
        )
        val entry = Entry(
            id = previous?.id ?: newId(),
            type = input.entryType,
            walletId = input.walletId,
            amount = input.amount,
            category = input.category,
            note = input.note.trim(),
            date = date,
            time = time,
            timestamp = previous?.timestamp ?: "${date}T${time}:00",
        )
        val written = when {
            previous != null -> repository.updateExpense(entry)
            input.bill != null -> repository.setBillPaid(input.bill.id, input.bill.due, true, payment = entry)
            else -> repository.addExpense(entry)
        }
        if (!written) {
            toast("Penyimpanan gagal. Periksa ruang perangkat.")
            return "Penyimpanan gagal. Periksa ruang perangkat."
        }
        _ui.update {
            it.copy(
                state = repository.current(),
                budget = budgetOf(repository.current()),
            ).withTopClosed()
        }
        syncNotifications()
        if (input.captureId != null) {
            // Claimed only after the record is on disk, so a cancelled or failed
            // edit never consumes the pending row. The claim path owns the toast so
            // the undo action is only offered once the row really is claimed.
            viewModelScope.launch {
                AutoCaptureActions.claimAfterSave(this@AppViewModel, input.captureId, entry)
            }
        } else {
            toast(
                when {
                    input.bill != null -> "Tagihan lunas dan pengeluaran tersimpan."
                    input.entryType == TYPE_INCOME -> "Pemasukan tersimpan dan menambah saldo."
                    else -> "Pengeluaran tersimpan."
                },
            )
        }
        return null
    }

    data class TransferInput(
        val fromWalletId: String,
        val toWalletId: String,
        val amount: Long,
        val fee: Long,
        val date: String,
        val note: String,
        val editingId: String? = null,
    )

    /** Returns an error message, or null when both records were written. */
    fun saveTransfer(input: TransferInput): String? {
        val state = _ui.value.state
        val validation = com.dompetjatah.app.domain.transferValidation(
            input.fromWalletId, input.toWalletId, input.amount, input.fee,
        )
        if (validation.isNotEmpty()) return validation
        val effectEntries = com.dompetjatah.app.domain.entriesExcludingTransfer(state.expenses, input.editingId)
        val balances = getTransferBalances(
            state.wallets, effectEntries, input.fromWalletId, input.toWalletId, input.amount, input.fee,
        )
        if (!balances.sufficient) return "Saldo asal atau tujuan tidak boleh minus setelah transfer."

        val previous = input.editingId?.let { id -> state.expenses.firstOrNull { it.id == id } }
        val recordedAt = Calendar.getInstance()
        val time = previous?.time ?: String.format(
            java.util.Locale.US, "%02d:%02d",
            recordedAt.get(Calendar.HOUR_OF_DAY), recordedAt.get(Calendar.MINUTE),
        )
        val transfer = Entry(
            id = previous?.id ?: newId(),
            type = TYPE_TRANSFER,
            walletId = null,
            amount = input.amount,
            category = null,
            note = input.note.trim(),
            date = input.date,
            time = time,
            timestamp = previous?.timestamp ?: "${input.date}T${time}:00",
            fee = input.fee,
            fromWalletId = input.fromWalletId,
            toWalletId = input.toWalletId,
            createdAt = previous?.createdAt ?: Backup.isoInstant(Calendar.getInstance()),
        )
        if (!repository.saveTransfer(transfer, input.editingId)) {
            toast("Penyimpanan gagal. Periksa ruang perangkat.")
            return "Penyimpanan gagal. Periksa ruang perangkat."
        }
        _ui.update {
            it.copy(
                state = repository.current(),
                budget = budgetOf(repository.current()),
            ).withTopClosed()
        }
        syncNotifications()
        toast("Transfer tersimpan", UndoAction.Transfer(transfer.id))
        return null
    }

    fun undoLastTransfer(transferId: String) {
        repository.deleteTransfer(transferId)
        _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
        syncNotifications()
        toast("Transfer dibatalkan.")
    }

    fun runConfirmation(action: ConfirmAction) {
        when (action) {
            is ConfirmAction.DeleteExpense -> {
                repository.deleteExpense(action.id)
                _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
                toast("Transaksi dihapus.")
            }
            is ConfirmAction.DeleteTransfer -> {
                repository.deleteTransfer(action.id)
                _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
                toast("Transfer dan biaya admin dihapus.")
            }
            is ConfirmAction.DeleteBill -> {
                val deleted = repository.deleteBill(action.id)
                _ui.update { it.copy(state = repository.current()) }
                toast(if (deleted) "Tagihan dihapus." else "Penyimpanan gagal. Periksa ruang perangkat.")
            }
            is ConfirmAction.DeleteCategory -> {
                val deleted = repository.deleteCategory(action.type, action.name)
                _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
                if (deleted) toast("Kategori dihapus.") else toast("Kategori Lainnya tidak dapat dihapus.")
            }
            is ConfirmAction.DeletePendingCaptures -> deleteAllPendingCaptures()
            is ConfirmAction.RestoreBackup -> restoreBackup(action.raw)
            is ConfirmAction.ExitApp -> _ui.update { it.copy(exitRequested = true) }
        }
        _ui.update { it.withTopClosed() }
        syncNotifications()
    }

    // -----------------------------------------------------------------------
    // Bills
    // -----------------------------------------------------------------------

    /** Returns an error message, or null when the bill was written. */
    fun saveBill(bill: Bill): String? {
        if (bill.name.isEmpty()) return "Isi nama tagihan."
        if (!Money.isSafe(bill.amount) || bill.amount <= 0) return "Isi nominal tagihan."
        if (!repository.saveBill(bill)) return "Penyimpanan gagal. Periksa ruang perangkat."
        billsChanged("Tagihan tersimpan.")
        return null
    }

    fun markBill(id: String, due: String, paid: Boolean) {
        if (!repository.setBillPaid(id, due, paid)) {
            toast("Penyimpanan gagal. Periksa ruang perangkat.")
            return
        }
        billsChanged(if (paid) "Tagihan ditandai lunas." else "Tanda lunas dibatalkan.")
    }

    private fun billsChanged(message: String) {
        _ui.update { it.copy(state = repository.current()).withTopClosed() }
        syncNotifications()
        toast(message)
    }

    // -----------------------------------------------------------------------
    // Categories
    // -----------------------------------------------------------------------

    fun saveCategory(type: String, editingName: String?, name: String, special: Boolean): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Nama kategori wajib diisi dan tidak boleh sama."
        val existing = _ui.value.state.categories.forType(type)
        if (existing.any { it.equals(trimmed, ignoreCase = true) && it != editingName }) {
            return "Nama kategori wajib diisi dan tidak boleh sama."
        }
        val saved = if (editingName == null) {
            repository.addCategory(type, trimmed, special)
        } else {
            repository.updateCategory(type, editingName, trimmed, special)
        }
        if (!saved) return "Nama kategori wajib diisi dan tidak boleh sama."
        _ui.update { it.copy(state = repository.current()) }
        toast(if (editingName == null) "Kategori ditambahkan." else "Kategori diperbarui.")
        return null
    }

    // -----------------------------------------------------------------------
    // Greeting
    // -----------------------------------------------------------------------

    fun saveGreeting(header: String, footer: String) {
        val trimmedHeader = header.trim()
        val trimmedFooter = footer.trim()
        repository.setGreeting(
            header = if (trimmedHeader == DEFAULT_GREETING_HEADER) "" else trimmedHeader,
            footer = if (trimmedFooter == com.dompetjatah.app.domain.DEFAULT_GREETING_FOOTER) "" else trimmedFooter,
        )
        _ui.update { it.copy(state = repository.current(), sheet = null, sheetVisible = false) }
        toast("Teks sambutan disimpan.")
    }

    fun resetGreeting() {
        repository.setGreeting("", "")
        _ui.update { it.copy(state = repository.current(), sheet = null, sheetVisible = false) }
        toast("Teks sambutan kembali ke default.")
    }

    // -----------------------------------------------------------------------
    // Notifications
    // -----------------------------------------------------------------------

    fun refreshNotificationPermission() {
        val context = getApplication<Application>()
        _ui.update { it.copy(notificationPermission = Reminders.permission(context).notificationsAllowed) }
    }

    /** Requests POST_NOTIFICATIONS on 33+, then the exact-alarm settings if needed. */
    fun requestNotificationPermission(launcher: ((String) -> Unit)? = null) {
        val context = getApplication<Application>()
        if (!Reminders.hasPostNotifications(context)) {
            launcher?.invoke(android.Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        Reminders.openExactAlarmSettings(context)
        val permission = Reminders.permission(context)
        refreshNotificationPermission()
        toast(
            when {
                !permission.notificationsAllowed -> "Aktifkan izin notifikasi di pengaturan sistem."
                !permission.exactAlarmAllowed -> "Notifikasi aktif. Aktifkan alarm tepat pada pengaturan Android."
                else -> "Izin notifikasi dan alarm aktif."
            },
        )
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        val context = getApplication<Application>()
        refreshNotificationPermission()
        if (granted) Reminders.openExactAlarmSettings(context)
        toast(if (granted) "Izin notifikasi aktif." else "Izin notifikasi belum diberikan.")
    }

    fun openSystemNotificationSettings() {
        Reminders.openNotificationSettings(getApplication())
    }

    fun toggleNotifications() {
        val state = _ui.value.state
        val settings = state.notifications.copy(enabled = !state.notifications.enabled)
        repository.setNotifications(settings)
        _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
        syncNotifications()
    }

    fun setNotificationTime(old: String, new: String) {
        val state = _ui.value.state
        val times = state.notifications.times.map { if (it == old) new else it }.distinct().sorted()
        repository.setNotifications(state.notifications.copy(times = times))
        _ui.update { it.copy(state = repository.current()) }
        syncNotifications()
        toast("Jam pengingat diperbarui.")
    }

    fun addNotificationTime(time: String) {
        if (Dates.parseTime(time) == null) {
            toast("Pilih jam pengingat terlebih dahulu.")
            return
        }
        val state = _ui.value.state
        val times = (state.notifications.times + time).distinct().sorted()
        repository.setNotifications(state.notifications.copy(times = times))
        _ui.update { it.copy(state = repository.current()) }
        syncNotifications()
        toast("Pengingat $time ditambahkan.")
    }

    fun removeNotificationTime(time: String) {
        val state = _ui.value.state
        val times = state.notifications.times.filterNot { it == time }
        if (times.isEmpty()) {
            toast("Sisakan minimal satu jam, atau matikan jadwal pengingat.")
            return
        }
        repository.setNotifications(state.notifications.copy(times = times))
        _ui.update { it.copy(state = repository.current()) }
        syncNotifications()
    }

    fun resetNotificationTimes() {
        val state = _ui.value.state
        repository.setNotifications(NotificationSettings(true, DEFAULT_NOTIFICATION_TIMES))
        _ui.update { it.copy(state = repository.current()) }
        syncNotifications()
        toast("Jadwal notifikasi kembali ke default.")
    }

    fun createCalendarReminder() {
        val context = getApplication<Application>()
        val budget = budgetOf(repository.current())
        val start = budget.expectedExhaustionDate.clone() as Calendar
        start.set(Calendar.HOUR_OF_DAY, 20)
        start.set(Calendar.MINUTE, 0)
        start.set(Calendar.SECOND, 0)
        start.set(Calendar.MILLISECOND, 0)
        val reminderDate = Dates.short(start)
        val description = "Saldo saat ini: ${Money.rupiah(budget.totalBalance)}\n" +
            "Jatah harian: ${Money.rupiah(budget.dailyAllowance)}\n" +
            "Perkiraan habis: $reminderDate\n" +
            "Kurangi pengeluaran harian atau tambah pemasukan sebelum tanggal ini."
        when (val result = com.dompetjatah.app.native.CalendarReminder.upsert(context, Dates.key(start), description)) {
            is com.dompetjatah.app.native.CalendarReminder.Result.Updated ->
                toast(if (result.created) "Pengingat kalender dibuat." else "Pengingat kalender diperbarui.")
            com.dompetjatah.app.native.CalendarReminder.Result.PermissionDenied ->
                toast("Izin kalender belum diberikan.")
            com.dompetjatah.app.native.CalendarReminder.Result.Failed ->
                toast("Kalender tidak dapat dibuka.")
        }
    }

    private fun syncNotifications() {
        val context = getApplication<Application>()
        // Every save that changes money ends here, so the widget redraws with it.
        WalletWidget.refresh(context)
        val state = repository.current()
        runCatching { BillReminder.sync(context, state.bills) }
        if (state.wallets.isEmpty()) return
        val budget = budgetOf(state)
        val snapshot = buildNotificationSnapshot(budget.wallets, Dates.key(Dates.now()))
        runCatching {
            Reminders.updateSnapshot(
                context,
                snapshot.wallets,
                snapshot.dateKey,
                state.notifications.times,
                state.notifications.enabled,
            )
        }
    }

    // -----------------------------------------------------------------------
    // Backup
    // -----------------------------------------------------------------------

    fun downloadBackup() {
        val context = getApplication<Application>()
        val state = _ui.value.state
        val json = Backup.serialize(state)
        val file = PdfExporter.writeBackup(context, Backup.filename(), json)
        if (file == null) {
            toast("Backup tidak dapat disimpan.")
            return
        }
        saveToDownloads(file, "application/json", "Backup tidak dapat disimpan. Periksa ruang perangkat.")
    }

    private fun saveToDownloads(file: java.io.File, mime: String, failed: String) {
        val name = Downloads.save(getApplication(), file, mime)
        toast(if (name != null) "Tersimpan di Download/${Downloads.FOLDER}: $name" else failed, long = true)
    }

    fun storageRefused() = toast("Izinkan akses penyimpanan supaya file bisa disimpan.")

    /** Validates the file, then asks for confirmation. Restore only writes on confirm. */
    fun chooseBackup(raw: String) {
        when (val parsed = Backup.parse(raw)) {
            is Backup.ParseResult.Error -> toast(parsed.message)
            is Backup.ParseResult.Ok -> confirm(
                title = "Pulihkan backup?",
                message = "Semua catatan, dompet, dan pengaturan yang ada sekarang akan diganti dengan isi file backup.",
                confirmLabel = "Pulihkan",
                danger = true,
                action = ConfirmAction.RestoreBackup(raw),
            )
        }
    }

    private fun restoreBackup(raw: String) {
        val parsed = Backup.parse(raw) as? Backup.ParseResult.Ok ?: return
        if (!repository.restore(parsed.document)) {
            toast("Backup tidak dapat disimpan. Periksa ruang perangkat.")
            return
        }
        val state = repository.current()
        _ui.update {
            it.copy(
                state = state,
                budget = budgetOf(state),
                selectedDate = state.selectedDate ?: Dates.key(Dates.now()),
                sheet = null,
                sheetVisible = false,
                overSheet = null,
                overVisible = false,
            )
        }
        syncNotifications()
        toast("Backup dipulihkan.")
    }

    fun exportPdf() {
        val context = getApplication<Application>()
        val ui = _ui.value
        val range = reportRangeKeys(ui)
        val walletFilter = ui.state.reportWalletId.takeIf { it != "all" }
        val entries = ui.expenses.filter { entry ->
            entry.date >= range.first && entry.date <= range.second && (
                walletFilter == null ||
                    if (entry.type == TYPE_TRANSFER) {
                        entry.fromWalletId == walletFilter || entry.toWalletId == walletFilter
                    } else {
                        entry.walletId == walletFilter
                    }
                )
        }
        val rows = entries.map { entry ->
            val parsed = Dates.parseKey(entry.date)
            val dateLabel = parsed?.let { Dates.shortTwoDigit(it) } ?: entry.date
            PdfExporter.Row(
                type = when (entry.type) {
                    TYPE_INCOME -> "Pemasukan"
                    TYPE_TRANSFER -> "Transfer"
                    else -> "Pengeluaran"
                },
                date = "$dateLabel ${entry.time ?: ""}".trim(),
                category = if (entry.type == TYPE_TRANSFER) "Transfer" else entry.category.orEmpty(),
                wallet = if (entry.type == TYPE_TRANSFER) {
                    "${ui.wallets.firstOrNull { it.id == entry.fromWalletId }?.name ?: DELETED_WALLET} \u2192 " +
                        (ui.wallets.firstOrNull { it.id == entry.toWalletId }?.name ?: DELETED_WALLET)
                } else {
                    ui.wallets.firstOrNull { it.id == entry.walletId }?.name ?: "Dompet"
                },
                note = entry.note?.takeIf { it.isNotBlank() } ?: "-",
                amount = Money.rupiah(entry.amount),
            )
        }
        val income = entries.filter { it.type == TYPE_INCOME }.sumOf { it.amount }
        val expense = entries.filter { it.type == TYPE_EXPENSE }.sumOf { it.amount }
        val report = PdfExporter.Report(
            rows = rows,
            from = range.first,
            to = range.second,
            walletLabel = ui.wallets.firstOrNull { it.id == ui.state.reportWalletId }?.name ?: "Semua Dompet",
            totalIncome = Money.rupiah(income),
            totalExpense = Money.rupiah(expense),
            difference = Money.rupiah(income - expense),
        )
        val file = PdfExporter.write(context, report)
        if (file == null) {
            toast("Laporan PDF tidak dapat dibuat.")
            return
        }
        saveToDownloads(file, "application/pdf", "Laporan PDF tidak dapat disimpan. Periksa ruang perangkat.")
    }

    fun reportRangeKeys(ui: UiState = _ui.value): Pair<String, String> = when (ui.reportRange) {
        "today" -> Dates.key(Dates.now()) to Dates.key(Dates.now())
        "month" -> "${Dates.key(Dates.now()).take(7)}-01" to Dates.key(Dates.now())
        else -> (ui.reportFrom.ifEmpty { "${Dates.key(Dates.now()).take(7)}-01" }) to
            (ui.reportTo.ifEmpty { Dates.key(Dates.now()) })
    }

    // -----------------------------------------------------------------------
    // Appearance
    // -----------------------------------------------------------------------

    fun setTheme(theme: String) {
        appearance.theme = theme
        _ui.update { it.copy(theme = appearance.theme) }
    }

    /** Shows or hides one wallet on the widget; an empty choice falls back to every wallet. */
    fun toggleWidgetWallet(id: String) {
        val all = _ui.value.wallets.map { it.id }
        val current = widgetPrefs.walletIds?.filter { it in all }?.toSet() ?: all.toSet()
        val next = if (id in current) current - id else current + id
        widgetPrefs.walletIds = if (next.isEmpty() || next.containsAll(all)) null else next
        publishWidget()
    }

    fun setWidgetTotal(show: Boolean) {
        widgetPrefs.showTotal = show
        publishWidget()
    }

    fun setWidgetBackground(mode: String) {
        widgetPrefs.background = mode
        publishWidget()
    }

    val bugReportDevice = BugReport.Device(
        appVersion = BuildConfig.VERSION_NAME,
        android = android.os.Build.VERSION.RELEASE,
        phone = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
    )

    /** Opens the filled-in issue in the browser; without one the report goes to the clipboard. */
    fun sendBugReport(description: String) {
        val app = getApplication<Application>()
        val open = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            Uri.parse(BugReport.url(description, bugReportDevice)),
        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(open)
        } catch (_: android.content.ActivityNotFoundException) {
            val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(
                android.content.ClipData.newPlainText("Laporan bug", BugReport.body(description, bugReportDevice)),
            )
            toast("Tidak ada browser di HP ini. Laporannya sudah disalin.")
        }
        closeSheet()
    }

    fun addWidgetToHome() {
        if (!WalletWidget.requestPin(getApplication())) {
            toast("Tahan layar utama, pilih Widget, lalu cari Dompet DEN.")
        }
    }

    private fun publishWidget() {
        _ui.update {
            it.copy(
                widgetWallets = widgetPrefs.walletIds,
                widgetTotal = widgetPrefs.showTotal,
                widgetBackground = widgetPrefs.background,
            )
        }
        WalletWidget.refresh(getApplication())
    }

    fun setGlass(mode: String) {
        appearance.glass = mode
        _ui.update { it.copy(glass = appearance.glass) }
    }

    fun setFont(font: String) {
        appearance.font = font
        _ui.update { it.copy(font = appearance.font) }
    }

    fun setNavIcon(view: View, source: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { navIcons.save(view.iconKey, source) }
            if (saved) refreshNavIcons()
            toast(if (saved) "Ikon ${view.title} diperbarui." else "Gambar tidak dapat dibaca. Pilih gambar lain.")
        }
    }

    fun resetNavIcon(view: View) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { navIcons.reset(view.iconKey) }
            refreshNavIcons()
        }
    }

    fun setNavIconThemed(view: View, themed: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { appearance.setNavIconThemed(view.iconKey, themed) }
            refreshNavIcons()
        }
    }

    private suspend fun refreshNavIcons() {
        val icons = withContext(Dispatchers.IO) {
            View.entries.mapNotNull { view ->
                val bitmap = navIcons.load(view.iconKey) ?: return@mapNotNull null
                view to CustomNavIcon(bitmap.asImageBitmap(), appearance.navIconThemed(view.iconKey))
            }.toMap()
        }
        _ui.update { it.copy(navIcons = icons) }
    }

    fun currentState(): AppState = repository.current()

    fun stateSnapshot(): AppState = _ui.value.state

    @Suppress("unused")
    private fun categoriesOf(state: AppState): Categories = state.categories

    @Suppress("unused")
    private fun greetingOf(state: AppState): Greeting = state.greeting

    @Suppress("unused")
    private fun walletById(id: String?): Wallet? = _ui.value.wallets.firstOrNull { it.id == id }

    // Placeholders filled in by the auto-capture module.
    internal fun updateAutoCapture(transform: (AutoCaptureUi) -> AutoCaptureUi) {
        _ui.update { it.copy(autoCapture = transform(it.autoCapture)) }
    }

    internal fun publishState() {
        val current = repository.current()
        _ui.update { it.copy(state = current, budget = budgetOf(current)) }
    }

    internal fun context(): Context = getApplication()

    internal fun repository(): DocumentRepository = repository

    internal fun scope() = viewModelScope

    internal fun applyState(transform: (UiState) -> UiState) {
        _ui.update(transform)
    }

    internal fun completeCapture(captureId: String, entry: Entry) {
        AutoCaptureActions.claimAfterSave(this, captureId, entry)
    }

    internal fun deleteAllPendingCaptures() {
        AutoCaptureActions.deleteAll(this)
    }

    internal fun refreshAutoCapture() {
        AutoCaptureActions.load(this, silent = true)
    }

    @Suppress("unused")
    private fun unusedNormalise(state: AppState) = Normalise.normalise(state)

}
