package com.dompetjatah.app.ui

import com.dompetjatah.app.Language
import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.components.DELETED_WALLET
import com.dompetjatah.app.widget.WalletWidget
import com.dompetjatah.app.widget.WidgetPrefs
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.autocapture.AutoCaptureDb
import com.dompetjatah.app.autocapture.AutoCaptureStore
import com.dompetjatah.app.update.UpdateManifest
import com.dompetjatah.app.update.Updater
import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.native.BugReport
import com.dompetjatah.app.native.Downloads
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.data.DocumentRepository
import com.dompetjatah.app.data.DocumentStore
import com.dompetjatah.app.data.NavIconStore
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Categories
import com.dompetjatah.app.domain.DEFAULT_GREETING_HEADER
import com.dompetjatah.app.domain.DEFAULT_NOTIFICATION_TIMES
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Greeting
import com.dompetjatah.app.domain.ItemRules
import com.dompetjatah.app.domain.PercentReset
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.Normalise
import com.dompetjatah.app.domain.NotificationSettings
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.buildNotificationSnapshot
import com.dompetjatah.app.domain.budget
import com.dompetjatah.app.domain.BalanceChange
import com.dompetjatah.app.domain.Debt
import com.dompetjatah.app.domain.DebtPayment
import com.dompetjatah.app.domain.Goal
import com.dompetjatah.app.domain.KIND_DEBT
import com.dompetjatah.app.domain.debtProblem
import com.dompetjatah.app.domain.dues
import com.dompetjatah.app.domain.indexItems
import com.dompetjatah.app.domain.paymentProblem
import com.dompetjatah.app.domain.removePayment
import com.dompetjatah.app.domain.transactionsCsv
import com.dompetjatah.app.domain.trashDebt
import com.dompetjatah.app.domain.KIND_ADJUSTMENT
import com.dompetjatah.app.domain.goalProblem
import com.dompetjatah.app.domain.KIND_BILL
import com.dompetjatah.app.domain.TRASH_DAYS
import com.dompetjatah.app.domain.adjustment
import com.dompetjatah.app.domain.balanceChanges
import com.dompetjatah.app.domain.restoreEntry
import com.dompetjatah.app.domain.trashEntry
import com.dompetjatah.app.domain.getTransferBalances
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.migration.LegacyLocalStorage
import com.dompetjatah.app.native.PdfExporter
import android.os.SystemClock
import java.security.MessageDigest
import com.dompetjatah.app.backup.AutoBackup
import com.dompetjatah.app.backup.BackupKey
import com.dompetjatah.app.backup.EncryptedBackup
import com.dompetjatah.app.data.BackupPrefs
import com.dompetjatah.app.data.LockPrefs
import com.dompetjatah.app.data.LockRules
import com.dompetjatah.app.native.BillReminder
import com.dompetjatah.app.native.Fingerprint
import com.dompetjatah.app.native.RecordReminder
import com.dompetjatah.app.native.Reminders
import com.dompetjatah.app.ui.components.CustomNavIcon
import com.dompetjatah.app.ui.theme.Motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
class AppViewModel(
    /** The open profile's own storage, see [Profiles]. */
    private val own: Context,
    private val host: ProfileHost,
) : ViewModel() {

    val profileId = Profiles.idOf(own)

    private val store = DocumentStore(own)
    private val repository = DocumentRepository(store)
    private val appearance = AppearancePrefs(own)
    private val navIcons = NavIconStore(own, appearance)
    private val widgetPrefs = WidgetPrefs(own)
    private val lockPrefs = LockPrefs(own)
    private val backupPrefs = BackupPrefs(own)
    private var backingUp = false
    private var hiddenAt: Long? = null

    private val _ui = MutableStateFlow(
        UiState(
            theme = appearance.theme,
            font = appearance.font,
            glass = appearance.glass,
            profileId = profileId,
            profiles = profileRows(),
            pickDate = appearance.pickDate,
            debtInstalments = appearance.debtInstalments,
            widgetWallets = widgetPrefs.walletIds,
            widgetTotal = widgetPrefs.showTotal,
            widgetBackground = widgetPrefs.background,
            todayKey = Dates.key(Dates.now()),
            // From the very first frame, so a restart never shows the app unlocked.
            lock = LockUi(
                enabled = lockPrefs.enabled,
                fingerprint = lockPrefs.fingerprint,
                fingerprintReady = Fingerprint.available(own),
                minutes = lockPrefs.minutes,
                task = if (lockPrefs.enabled) PinTask.Unlock else null,
            ),
        ),
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var toastCounter = 0L
    private var lastDayKey = Dates.key(Dates.now())
    private val hiddenSheets = mutableSetOf<String>()
    private var savedJob: Job? = null
    /** A toast that came while the form still showed "Tercatat", in front of it. */
    private var waitingToast: (() -> Unit)? = null

    init {
        viewModelScope.launch { start() }
        viewModelScope.launch { refreshNavIcons() }
    }

    // Profiles

    private fun profileRows() = Profiles.list(own).map { ProfileRow(it.id, it.name, Profiles.locked(own, it.id)) }

    fun openProfile(id: Int) = host.open(id)

    fun takeIntro(): Boolean = host.takeIntro()

    /** Returns what is wrong, or null when it was saved. A new profile opens at once. */
    fun saveProfile(rename: Boolean, name: String): String? {
        Profiles.problem(Profiles.list(own), name, if (rename) profileId else null)?.let { return it }
        val failed = t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        if (!rename) {
            host.open(Profiles.create(own, name) ?: return failed)
            return null
        }
        if (!Profiles.rename(own, profileId, name)) return failed
        _ui.update { it.copy(profiles = profileRows()).withTopClosed() }
        openSheet(Sheet.Wallets)
        toast(t("Nama profil diperbarui."))
        return null
    }

    fun deleteProfile(): Boolean = host.deleteOpen()

    /** Another profile's records; null when it has a PIN, because nothing may show without it. */
    private fun otherRepository(id: Int): DocumentRepository? {
        if (_ui.value.profiles.none { it.id == id } || Profiles.locked(own, id)) return null
        return DocumentRepository(DocumentStore(Profiles.context(own, id))).takeIf { it.boot() is DocumentRepository.Boot.Ready }
    }

    fun otherState(id: Int): AppState? = otherRepository(id)?.current()

    /** Removes what a capture recorded in another profile. */
    internal fun undoInProfile(id: Int, entryId: String): Boolean {
        val other = otherRepository(id) ?: return false
        return other.deleteExpense(entryId).also { if (it) syncReminders(Profiles.context(own, id), other.current()) }
    }

    // App lock

    private fun setLock(change: (LockUi) -> LockUi) = _ui.update { it.copy(lock = change(it.lock)) }

    fun onHidden() { hiddenAt = SystemClock.elapsedRealtime() }

    fun onShown() {
        val left = hiddenAt
        val locks = lockPrefs.enabled && left != null && LockRules.relocks(left, SystemClock.elapsedRealtime(), lockPrefs.minutes)
        setLock {
            it.copy(
                fingerprintReady = Fingerprint.available(own),
                task = if (locks) PinTask.Unlock else it.task,
                shown = it.shown + 1,
            )
        }
    }

    fun startPin(task: PinTask) = setLock { it.copy(task = task, wrong = false, checking = false) }

    fun cancelPin() = setLock {
        it.copy(task = if ((it.task as? PinTask.Create)?.forgot == true) PinTask.Unlock else null, wrong = false)
    }

    fun unlock() {
        // A fingerprint that arrives late must not answer another question.
        if (_ui.value.lock.task != PinTask.Unlock) return
        lockPrefs.resetFailures()
        setLock { it.copy(task = null, wrong = false) }
    }

    fun pinForgotten() {
        if (_ui.value.lock.task == PinTask.Unlock) startPin(PinTask.Create(forgot = true))
    }

    fun pinWait(): Long = lockPrefs.waitLeft()

    fun checkPin(pin: String) {
        val task = _ui.value.lock.task
        setLock { it.copy(checking = true) }
        viewModelScope.launch {
            val right = withContext(Dispatchers.Default) { lockPrefs.check(pin) }
            setLock { it.copy(checking = false, wrong = !right, attempts = it.attempts + 1) }
            if (!right || _ui.value.lock.task != task) return@launch
            when (task) {
                PinTask.Unlock -> unlock()
                PinTask.Change -> startPin(PinTask.Create(forgot = false))
                PinTask.TurnOff -> {
                    lockPrefs.turnOff()
                    setLock { it.copy(enabled = false, task = null) }
                    _ui.update { it.copy(profiles = profileRows()) }
                    toast(t("Kunci aplikasi dimatikan."))
                }
                else -> Unit
            }
        }
    }

    fun savePin(pin: String) {
        setLock { it.copy(checking = true) }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.Default) { lockPrefs.setPin(pin) }
            setLock { it.copy(enabled = lockPrefs.enabled, checking = false, wrong = false, task = null) }
            _ui.update { it.copy(profiles = profileRows()) }
            toast(if (saved) t("PIN tersimpan.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
        }
    }

    fun toggleFingerprint() {
        lockPrefs.fingerprint = !lockPrefs.fingerprint
        setLock { it.copy(fingerprint = lockPrefs.fingerprint) }
    }

    fun setLockMinutes(minutes: Int) {
        lockPrefs.minutes = minutes
        setLock { it.copy(minutes = minutes) }
    }

    // Startup and migration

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
            val legacy = LegacyLocalStorage.read(own)
            val profile = withContext(Dispatchers.IO) { LegacyLocalStorage.legacyDocumentOnDisk(own) }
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
        repository.dailyUpkeep()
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
        rememberStores()
        autoBackup()
        viewModelScope.launch { refreshNavIcons() }
    }

    private fun budgetOf(state: AppState) = state.budget(Dates.now())

    /** Called from the recovery screen's "Coba lagi". */
    fun retryStartup() {
        viewModelScope.launch {
            _ui.update { it.copy(migrationFailed = null, ready = false) }
            start()
        }
    }

    /** Exports the untouched legacy bytes when they exist, otherwise the current document. */
    fun exportRawLegacy() {
        val context = own
        val raw = store.legacyStateFile.takeIf { it.exists() }?.readText(Charsets.UTF_8)
            ?: store.readRaw()
        val file = raw?.let { PdfExporter.writeBackup(context, "dompet-den-data-mentah.json", it) }
        if (file == null) {
            toast(t("Data mentah tidak dapat disimpan."))
            return
        }
        saveToDownloads(file, "application/json", t("Data mentah tidak dapat disimpan."))
    }

    // Navigation

    fun setView(view: View) {
        if (_ui.value.view == view && _ui.value.openWallet == null) return
        _ui.update { it.copy(view = view, openWallet = null) }
        refreshTodayIfNeeded()
    }

    /** A wallet card on Beranda opens the page of that wallet. */
    fun openWallet(id: String) {
        _ui.update { it.copy(openWallet = id).keepWallet() }
        refreshTodayIfNeeded()
    }

    fun closeWallet() = _ui.update { it.copy(openWallet = null) }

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
        if (_ui.value.ready) autoBackup()
    }

    private fun refreshTodayIfNeeded() {
        val key = Dates.key(Dates.now())
        if (key == lastDayKey && _ui.value.todayKey == key) return
        lastDayKey = key
        repository.dailyUpkeep()
        _ui.update {
            it.copy(
                state = repository.current(),
                todayKey = key,
                budget = budgetOf(repository.current()),
                calendarYear = Dates.now().get(Calendar.YEAR),
                calendarMonth = Dates.now().get(Calendar.MONTH),
            )
        }
        syncNotifications()
    }

    // Sheets

    fun openSheet(sheet: Sheet) {
        hiddenSheets.clear()
        // Inside a stacked modal (an edit card, its delete confirmation) the next one replaces it.
        _ui.update {
            if (it.overSheet != null) it.copy(overSheet = sheet, overVisible = true, saved = false)
            else it.copy(sheet = sheet, sheetVisible = true, saved = false)
        }
        endSaved()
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

    /** From Laporan, with what is chosen there. */
    fun openSearch() = openSheet(Sheet.AllEntries(_ui.value.reportType, _ui.value.state.reportWalletId))

    /** Back on Beranda with nothing open asks before leaving. */
    fun confirmExit() = confirm(
        title = t("Keluar dari aplikasi?"),
        message = t("Semua catatanmu sudah tersimpan otomatis."),
        confirmLabel = t("Ya, keluar"),
        danger = false,
        action = ConfirmAction.ExitApp,
    )

    /** Opens Pengaturan with the time picker already visible, as the web app did. */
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
        endSaved()
    }

    /**
     * Shows the new records at once. A form stays up for "Tercatat" and closes by
     * itself; Back, a swipe or a tap outside close it sooner.
     */
    private fun publishSaved(fromForm: Boolean) {
        _ui.update {
            val next = it.copy(state = repository.current(), budget = budgetOf(repository.current()))
            if (fromForm) next.copy(saved = true) else next.withTopClosed()
        }
        if (!fromForm) return
        savedJob = viewModelScope.launch {
            delay(Motion.morph.toLong())
            closeSheet()
        }
    }

    private fun endSaved() {
        savedJob?.cancel()
        savedJob = null
        waitingToast?.let { show ->
            waitingToast = null
            show()
        }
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
                prefillAmount = row?.amount?.takeIf { it > 0 },
                prefillCategory = row?.suggestedCategory,
                prefillNote = row?.merchant,
                prefillWalletId = _ui.value.openWallet,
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
            prefillWalletId = bill.walletId,
            bill = Sheet.BillDetail(bill.id, due),
        ),
    )

    fun openIncome() = openSheet(Sheet.TransactionEntry(entryType = TYPE_INCOME, prefillWalletId = _ui.value.openWallet))

    /** Every row on every page edits through here; a transfer has its own form. */
    fun openEditEntry(id: String) {
        val entry = _ui.value.expenses.firstOrNull { it.id == id } ?: return
        // A debt's record changes on the debt's page; without that debt it can only go.
        val orphan = entry.kind == KIND_DEBT && _ui.value.state.debts.none { it.id == entry.debtId }
        if (entry.kind == KIND_ADJUSTMENT || orphan) confirmDelete(id) else openOnTop(editSheet(entry))
    }

    fun openTransfer() = openSheet(Sheet.Transfer(fromWalletId = _ui.value.openWallet))

    fun openSettings() {
        _ui.update { it.copy(settingsCategory = null) }
        openSheet(Sheet.Wallets)
        refreshNotificationPermission()
    }

    fun setSettingsCategory(category: SettingsCategory?) =
        _ui.update { it.copy(settingsCategory = category, timePicker = null) }

    fun confirm(
        title: String,
        message: String,
        confirmLabel: String,
        danger: Boolean,
        action: ConfirmAction,
        otherLabel: String? = null,
        otherAction: ConfirmAction? = null,
        onTop: Boolean = false,
    ) {
        val sheet = Sheet.Confirmation(title, message, confirmLabel, danger, action, otherLabel, otherAction)
        if (onTop) openOnTop(sheet) else openSheet(sheet)
    }

    // Deleting, the trash and balance corrections

    /** Shows what both answers do to the balance before anything goes. */
    fun confirmDelete(id: String) {
        val state = _ui.value.state
        val entry = state.expenses.firstOrNull { it.id == id } ?: return
        val after = trashEntry(state, id, keepBalance = false, _ui.value.todayKey) ?: return
        val changes = balanceChanges(state, after)
        val correction = entry.kind == KIND_ADJUSTMENT
        confirm(
            title = when {
                correction -> t("Hapus penyesuaian saldo?")
                entry.isTransfer -> t("Hapus transfer?")
                else -> t("Hapus transaksi?")
            },
            message = listOfNotNull(
                t("Saldo dikembalikan: {0}.", describe(changes)),
                t("Saldo tetap: angkanya tidak berubah, dan ada baris Penyesuaian saldo yang tidak masuk Laporan.").takeUnless { correction },
                minusWarning(changes),
                t("Bisa dipulihkan dari Tempat sampah selama {0} hari.", TRASH_DAYS),
            ).joinToString("\n\n"),
            confirmLabel = t("Hapus, kembalikan saldo"),
            danger = true,
            action = ConfirmAction.DeleteEntry(id, keepBalance = false),
            otherLabel = if (correction) null else t("Hapus, saldo tetap"),
            otherAction = ConfirmAction.DeleteEntry(id, keepBalance = true),
        )
    }

    fun confirmRestore(id: String) {
        val state = _ui.value.state
        val after = restoreEntry(state, id)
        if (after == null) {
            toast(t("Tidak bisa dipulihkan karena dompetnya sudah dihapus."))
            return
        }
        val changes = balanceChanges(state, after)
        confirm(
            title = t("Pulihkan transaksi?"),
            message = listOfNotNull(
                if (changes.isEmpty()) t("Saldo tidak berubah.") else t("Saldo sesudahnya: {0}.", describe(changes)),
                minusWarning(changes),
            ).joinToString("\n\n"),
            confirmLabel = t("Pulihkan"),
            danger = false,
            action = ConfirmAction.RestoreEntry(id),
            onTop = true,
        )
    }

    fun confirmDeleteForever(id: String?) = confirm(
        title = if (id == null) t("Kosongkan tempat sampah?") else t("Hapus permanen?"),
        message = t("Tidak bisa dibatalkan setelah dihapus."),
        confirmLabel = t("Hapus permanen"),
        danger = true,
        action = ConfirmAction.DeleteForever(id),
        onTop = true,
    )

    /** A difference is usually a forgotten record, so that question always comes first. */
    fun confirmAdjust(walletId: String, delta: Long) = confirm(
        title = t("Mungkin ada yang lupa dicatat?"),
        message = t(
            "Selisihnya {0}. Kalau kamu ingat asalnya, catat saja sebagai transaksi supaya Laporan tetap benar. Penyesuaian hanya mengubah saldo.",
            Money.formatRupiah(delta),
        ),
        confirmLabel = t("Catat transaksi"),
        danger = false,
        action = ConfirmAction.RecordMissing(walletId, delta),
        otherLabel = t("Tetap cocokkan"),
        otherAction = ConfirmAction.Adjust(walletId, delta),
    )

    private fun describe(changes: List<BalanceChange>): String =
        changes.joinToString { "${it.wallet} ${Money.rupiah(it.before)} \u2192 ${Money.rupiah(it.after)}" }.ifEmpty { t("tidak ada saldo yang berubah") }

    private fun minusWarning(changes: List<BalanceChange>): String? =
        changes.filter { it.after < 0 }.takeIf { it.isNotEmpty() }?.let { t("Saldo {0} jadi minus.", it.joinToString { change -> change.wallet }) }

    // Toasts

    fun toast(message: String, undo: UndoAction? = null, long: Boolean = undo != null) {
        if (_ui.value.saved) {
            waitingToast = { toast(message, undo, long) }
            return
        }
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
            is UndoAction.Delete -> restoreEntry(action.id)
            is UndoAction.CaptureAccept -> AutoCaptureActions.undoAccept(this, action)
            is UndoAction.CaptureMove -> AutoCaptureActions.undoMove(this, action)
            is UndoAction.CaptureIgnore -> AutoCaptureActions.undoIgnore(this, action)
        }
    }

    fun dismissToast() {
        _ui.update { it.copy(toast = null) }
    }

    // Setup and wallets

    fun createFirstWallet(name: String, amount: Long, dailyAllowance: Long?): Boolean {
        val created = repository.addWallet(name, amount, dailyAllowance)
        if (!created) {
            toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            return false
        }
        publishReady()
        requestNotificationPermission()
        return true
    }

    fun saveWallet(editingId: String?, name: String, amount: Long, dailyAllowance: Long?, edit: (Wallet) -> Wallet): Boolean {
        val saved = if (editingId == null) {
            repository.addWallet(name, amount, dailyAllowance, edit)
        } else {
            repository.updateWallet(editingId, name, amount, dailyAllowance, edit)
        }
        if (!saved) {
            toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            return false
        }
        _ui.update {
            it.copy(state = repository.current(), budget = budgetOf(repository.current())).withTopClosed()
        }
        syncNotifications()
        toast(if (editingId == null) t("Dompet ditambahkan.") else t("Dompet diperbarui."))
        return true
    }

    /** False when the document could not be written; the wallet is then still there. */
    fun deleteWallet(id: String): Boolean {
        val name = _ui.value.wallets.firstOrNull { it.id == id }?.name
        if (!repository.deleteWallet(id)) return false
        resetNavIcon(NavIconStore.walletKey(id))
        widgetPrefs.walletIds = widgetPrefs.walletIds?.minus(id)?.ifEmpty { null }
        _ui.update {
            val state = repository.current()
            it.copy(
                state = state,
                budget = budgetOf(state),
                // After the last one the first-wallet screen takes over; it leads back to Beranda.
                view = if (state.wallets.isEmpty()) View.Home else it.view,
            ).keepWallet().withTopClosed()
        }
        publishWidget()
        syncNotifications()
        toast(t("Dompet {0} dihapus.", name ?: ""))
        return true
    }

    fun answerLeftover(walletId: String, add: Boolean) {
        val saved = repository.answerLeftover(walletId, add)
        publishState()
        syncNotifications()
        toast(
            when {
                !saved -> t("Penyimpanan gagal. Periksa ruang penyimpanan.")
                add -> t("Sisa jatah ditambahkan ke hari ini.")
                else -> t("Sisa jatah tetap di saldo.")
            },
        )
    }

    /** From the page of a wallet to Laporan, already narrowed to that wallet. */
    fun openWalletReport(id: String) {
        setReportWallet(id)
        setView(View.Reports)
    }

    // Transactions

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
        /** Null keeps the record's own day, or today for a new one. */
        val date: String? = null,
        val bill: Sheet.BillDetail? = null,
        /** A capture can be recorded in another profile; null is this one. */
        val profileId: Int? = null,
    )

    /** Returns an error message, or null when the record was written. */
    fun saveExpense(input: ExpenseInput, fromForm: Boolean = false): String? {
        // A second tap on "Simpan" must not record it twice.
        if (fromForm && _ui.value.saved) return null
        val otherId = input.profileId?.takeIf { it != profileId }
        val target = if (otherId == null) repository
        else otherRepository(otherId) ?: return t("Profil itu tidak bisa dibuka.")
        val state = target.current()
        val wallet = state.wallets.firstOrNull { it.id == input.walletId }
            ?: return t("Periksa nominal, dompet, dan kategori transaksi.")
        if (!Money.isSafe(input.amount) || input.amount <= 0) {
            return t("Periksa nominal, dompet, dan kategori transaksi.")
        }
        if (!state.categories.forType(input.entryType).contains(input.category)) {
            return t("Periksa nominal, dompet, dan kategori transaksi.")
        }
        if (input.entryType == TYPE_EXPENSE) {
            val available = getWalletBalance(
                wallet,
                state.expenses.filter { it.id != input.editingId },
            )
            if (input.amount > available) {
                return t("Nominal melebihi saldo tersedia {0} di {1}. ", Money.formatRupiah(available), wallet.name) +
                    t("Kurangi nominal atau pilih dompet lain.")
            }
        }
        val previous = input.editingId?.let { id -> state.expenses.firstOrNull { it.id == id } }
        val recordedAt = Calendar.getInstance()
        val date = input.date ?: previous?.date ?: Dates.key(recordedAt)
        if (date != previous?.date && date > Dates.key(recordedAt)) return t("Tanggalnya belum terjadi.")
        val time = previous?.time ?: input.time ?: String.format(
            java.util.Locale.US, "%02d:%02d",
            recordedAt.get(Calendar.HOUR_OF_DAY), recordedAt.get(Calendar.MINUTE),
        )
        val fresh = Entry(
            id = newId(),
            type = input.entryType,
            walletId = input.walletId,
            amount = input.amount,
            category = input.category,
            note = input.note.trim(),
            date = date,
            time = time,
            timestamp = "${date}T${time}:00",
            kind = if (input.bill != null) KIND_BILL else null,
        )
        // Copied, so whatever else the record carries survives the edit.
        val entry = previous?.copy(
            walletId = fresh.walletId, amount = fresh.amount, category = fresh.category, note = fresh.note,
            date = date, timestamp = if (date == previous.date) previous.timestamp else fresh.timestamp,
        ) ?: fresh
        // The shop a notification named is not something that was bought.
        val store = input.captureId?.takeIf { input.entryType == TYPE_EXPENSE }
            ?.let { id -> _ui.value.autoCapture.transactions.firstOrNull { it.id == id }?.merchant }
        val written = when {
            previous != null -> repository.updateExpense(entry)
            input.bill != null -> repository.setBillPaid(input.bill.id, input.bill.due, true, payment = entry)
            else -> target.addExpense(entry, store)
        }
        if (!written) {
            toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            return t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        }
        publishSaved(fromForm)
        syncNotifications()
        if (otherId != null) syncReminders(Profiles.context(own, otherId), target.current())
        if (input.captureId != null) {
            // Claimed only after the record is on disk, so a cancelled or failed
            // edit never consumes the pending row. The claim path owns the toast so
            // the undo action is only offered once the row really is claimed.
            viewModelScope.launch {
                AutoCaptureActions.claimAfterSave(this@AppViewModel, input.captureId, entry, otherId)
            }
        } else if (input.bill != null) {
            // The button already says a plain record was saved; that the bill is paid it does not.
            toast(t("Tagihan lunas dan pengeluaran tersimpan."))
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
        if (_ui.value.saved) return null
        val state = _ui.value.state
        val validation = com.dompetjatah.app.domain.transferValidation(
            input.fromWalletId, input.toWalletId, input.amount, input.fee,
        )
        if (validation.isNotEmpty()) return validation
        val effectEntries = com.dompetjatah.app.domain.entriesExcludingTransfer(state.expenses, input.editingId)
        val balances = getTransferBalances(
            state.wallets, effectEntries, input.fromWalletId, input.toWalletId, input.amount, input.fee,
        )
        if (!balances.sufficient) return t("Saldo asal atau tujuan tidak boleh minus setelah transfer.")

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
            toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            return t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        }
        publishSaved(fromForm = true)
        syncNotifications()
        // Undo removes the transfer, which is only right for one that was just made.
        if (previous == null) toast(t("Transfer tersimpan"), UndoAction.Transfer(transfer.id))
        return null
    }

    private fun restoreEntry(id: String) {
        val restored = repository.restoreFromTrash(id)
        publishState()
        syncNotifications()
        toast(if (restored) t("Transaksi dikembalikan.") else t("Tidak dapat membatalkan tindakan."))
    }

    fun undoLastTransfer(transferId: String) {
        repository.deleteTransfer(transferId)
        _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
        syncNotifications()
        toast(t("Transfer dibatalkan."))
    }

    fun runConfirmation(action: ConfirmAction) {
        when (action) {
            is ConfirmAction.DeleteEntry -> {
                if (repository.trash(action.id, action.keepBalance)) {
                    toast(t("Transaksi dihapus."), UndoAction.Delete(action.id))
                } else {
                    toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
                }
                publishState()
            }
            is ConfirmAction.RestoreEntry -> restoreEntry(action.id)
            is ConfirmAction.DeleteForever -> {
                val deleted = repository.deleteFromTrash(action.id)
                toast(if (deleted) t("Dihapus permanen.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
                publishState()
            }
            is ConfirmAction.Adjust -> {
                val now = Dates.now()
                val saved = repository.addExpense(
                    adjustment(action.walletId, action.delta, Dates.key(now), Dates.currentTimeKey()),
                )
                toast(if (saved) t("Saldo dicocokkan.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
                publishState()
            }
            is ConfirmAction.RecordMissing -> {
                openSheet(
                    Sheet.TransactionEntry(
                        entryType = if (action.delta > 0) TYPE_INCOME else TYPE_EXPENSE,
                        prefillAmount = kotlin.math.abs(action.delta),
                        prefillWalletId = action.walletId,
                    ),
                )
                return
            }
            is ConfirmAction.DeleteBill -> {
                val deleted = repository.deleteBill(action.id)
                _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
                toast(if (deleted) t("Tagihan dihapus.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            }
            is ConfirmAction.DeleteDebt -> {
                if (repository.trashDebt(action.id)) toast(t("Utang-piutang dihapus."), UndoAction.Delete(action.id))
                else toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
                publishState()
            }
            is ConfirmAction.RemovePayment -> {
                val removed = repository.removePayment(action.debtId, action.paymentId)
                toast(if (removed) t("Pembayaran dihapus.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
                publishState()
            }
            is ConfirmAction.DeleteGoal -> {
                val deleted = repository.deleteGoal(action.id)
                publishState()
                toast(if (deleted) t("Target dihapus.") else t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            }
            is ConfirmAction.DeleteCategory -> {
                val deleted = repository.deleteCategory(action.type, action.name)
                _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())) }
                if (deleted) toast(t("Kategori dihapus.")) else toast(t("Kategori Lainnya tidak dapat dihapus."))
            }
            is ConfirmAction.DeletePendingCaptures -> deleteAllPendingCaptures()
            is ConfirmAction.RestoreBackup -> {
                restoreBackup(action.raw)
                rememberStores()
                viewModelScope.launch { refreshNavIcons() }
            }
            is ConfirmAction.JoinBeta -> Updater.setBeta(own, true)
            is ConfirmAction.ExitApp -> _ui.update { it.copy(exitRequested = true) }
        }
        _ui.update { it.withTopClosed() }
        syncNotifications()
    }

    // Debts

    /** Returns an error message, or null when it was written. */
    fun saveDebt(debt: Debt, walletId: String?): String? {
        debtProblem(repository.current(), debt, walletId)?.let { return it }
        return debtWritten(repository.saveDebt(debt, walletId, Dates.currentTimeKey()))
    }

    fun payDebt(debt: Debt, payment: DebtPayment, walletId: String?): String? {
        paymentProblem(repository.current(), debt, payment, walletId)?.let { return it }
        return debtWritten(repository.payDebt(debt.id, payment, walletId, Dates.currentTimeKey()))
    }

    private fun debtWritten(written: Boolean): String? {
        if (!written) return t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        publishState()
        syncNotifications()
        return null
    }

    fun confirmDeleteDebt(debt: Debt) {
        val state = _ui.value.state
        val changes = balanceChanges(state, trashDebt(state, debt.id, _ui.value.todayKey) ?: return)
        confirm(
            title = t("Hapus utang-piutang dengan {0}?", debt.name),
            message = listOfNotNull(
                if (changes.isEmpty()) t("Saldo tidak berubah.") else t("Saldo sesudahnya: {0}.", describe(changes)),
                minusWarning(changes),
                t("Semua pembayarannya ikut terhapus. Bisa dipulihkan dari Tempat sampah selama {0} hari.", TRASH_DAYS),
            ).joinToString("\n\n"),
            confirmLabel = t("Hapus"),
            danger = true,
            action = ConfirmAction.DeleteDebt(debt.id),
        )
    }

    fun confirmRemovePayment(debt: Debt, payment: DebtPayment) {
        val state = _ui.value.state
        val changes = balanceChanges(state, removePayment(state, debt.id, payment.id))
        confirm(
            title = t("Hapus pembayaran {0}?", Money.rupiah(payment.amount)),
            message = listOfNotNull(
                t("Sisanya menjadi {0}.", Money.rupiah(debt.left + payment.amount)),
                if (changes.isEmpty()) t("Saldo tidak berubah.") else t("Saldo sesudahnya: {0}.", describe(changes)),
                minusWarning(changes),
                t("Tidak bisa dibatalkan setelah dihapus."),
            ).joinToString("\n\n"),
            confirmLabel = t("Hapus"),
            danger = true,
            action = ConfirmAction.RemovePayment(debt.id, payment.id),
        )
    }

    // Savings goals

    /** Returns an error message, or null when it was written. */
    fun saveGoal(goal: Goal): String? {
        goalProblem(repository.current(), goal)?.let { return it }
        if (!repository.saveGoal(goal)) return t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        publishState()
        syncNotifications()
        return null
    }

    fun confirmDeleteGoal(goal: Goal) = confirm(
        title = t("Hapus target {0}?", goal.name),
        message = if (goal.separate) t("Dompet dan saldonya tetap ada.") else t("Uang yang disisihkan kembali bebas dipakai. Saldo dompet tidak berubah."),
        confirmLabel = t("Hapus"),
        danger = true,
        action = ConfirmAction.DeleteGoal(goal.id),
    )

    // Bills

    /** Returns an error message, or null when the bill was written. */
    fun saveBill(bill: Bill): String? {
        if (bill.name.isEmpty()) return t("Isi nama tagihan.")
        if (!Money.isSafe(bill.amount) || bill.amount <= 0) return t("Isi nominal tagihan.")
        if (!repository.saveBill(bill)) return t("Penyimpanan gagal. Periksa ruang penyimpanan.")
        billsChanged(t("Tagihan tersimpan."))
        return null
    }

    fun markBill(id: String, due: String, paid: Boolean) {
        if (!repository.setBillPaid(id, due, paid)) {
            toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
            return
        }
        billsChanged(if (paid) t("Tagihan ditandai lunas.") else t("Tanda lunas dibatalkan."))
    }

    private fun billsChanged(message: String) {
        _ui.update { it.copy(state = repository.current(), budget = budgetOf(repository.current())).withTopClosed() }
        syncNotifications()
        toast(message)
    }

    // Categories

    fun saveCategory(type: String, editingName: String?, name: String, special: Boolean): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return t("Nama kategori wajib diisi dan tidak boleh sama.")
        val existing = _ui.value.state.categories.forType(type)
        if (existing.any { it.equals(trimmed, ignoreCase = true) && it != editingName }) {
            return t("Nama kategori wajib diisi dan tidak boleh sama.")
        }
        val saved = if (editingName == null) {
            repository.addCategory(type, trimmed, special)
        } else {
            repository.updateCategory(type, editingName, trimmed, special)
        }
        if (!saved) return t("Nama kategori wajib diisi dan tidak boleh sama.")
        _ui.update { it.copy(state = repository.current()) }
        toast(if (editingName == null) t("Kategori ditambahkan.") else t("Kategori diperbarui."))
        return null
    }

    // Items

    /** Says that a name is not an item, or takes that back. */
    fun ignoreItem(key: String, on: Boolean) = changeItems { it.ignore(key, on) }

    fun mergeItem(from: String, into: String) = changeItems { it.merge(from, into) }

    fun splitItem(key: String) = changeItems { it.split(key) }

    private fun changeItems(change: (ItemRules) -> ItemRules) {
        if (!repository.setItemRules(change)) toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
        publishState()
    }

    /** Captures accepted before items were tracked, or a restored backup without them. */
    private fun rememberStores() {
        viewModelScope.launch {
            val names = withContext(Dispatchers.IO) {
                runCatching { AutoCaptureStore(AutoCaptureDb(own)).acceptedMerchants() }.getOrDefault(emptyList())
            }
            repository.addStores(names)
            publishState()
            // The first reading of a long history is slow; done here, no screen waits for it.
            val state = repository.current()
            withContext(Dispatchers.Default) { indexItems(state.expenses, state.items) }
        }
    }

    // Beta

    fun chooseBeta(on: Boolean) {
        if (!on) return Updater.setBeta(own, false)
        confirm(
            title = t("Ikut versi beta?"),
            message = t("Kamu mendapat fitur baru lebih dulu, tetapi versinya belum teruji penuh. Simpan cadangan sebelum memasangnya.") + "\n\n" +
                t("Kamu bisa berhenti kapan saja. Android tidak bisa turun versi, jadi versi beta tetap terpasang sampai versi stabil yang lebih baru terbit."),
            confirmLabel = t("Ikut versi beta"),
            danger = false,
            action = ConfirmAction.JoinBeta,
            onTop = true,
        )
    }

    /** For going back to the stable version by hand. */
    fun openReleasePage() {
        val open = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("${UpdateManifest.REPOSITORY}/releases/latest"))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { own.startActivity(open) }.onFailure { toast(t("Tidak ada peramban di HP ini.")) }
    }

    // Greeting

    fun saveGreeting(header: String, footer: String) {
        val trimmedHeader = header.trim()
        val trimmedFooter = footer.trim()
        repository.setGreeting(
            header = if (trimmedHeader == DEFAULT_GREETING_HEADER) "" else trimmedHeader,
            footer = if (trimmedFooter == com.dompetjatah.app.domain.DEFAULT_GREETING_FOOTER) "" else trimmedFooter,
        )
        _ui.update { it.copy(state = repository.current(), sheet = null, sheetVisible = false) }
        toast(t("Teks sambutan disimpan."))
    }

    fun resetGreeting() {
        repository.setGreeting("", "")
        _ui.update { it.copy(state = repository.current(), sheet = null, sheetVisible = false) }
        toast(t("Teks sambutan kembali ke bawaan."))
    }

    fun setPercentReset(reset: PercentReset) {
        if (!repository.setPercentReset(reset)) toast(t("Penyimpanan gagal. Periksa ruang penyimpanan."))
        publishState()
    }

    // Notifications

    fun refreshNotificationPermission() {
        val context = own
        _ui.update { it.copy(notificationPermission = Reminders.permission(context).notificationsAllowed) }
    }

    /** Requests POST_NOTIFICATIONS on 33+, then the exact-alarm settings if needed. */
    fun requestNotificationPermission(launcher: ((String) -> Unit)? = null) {
        val context = own
        if (!Reminders.hasPostNotifications(context)) {
            launcher?.invoke(android.Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        Reminders.openExactAlarmSettings(context)
        val permission = Reminders.permission(context)
        refreshNotificationPermission()
        toast(
            when {
                !permission.notificationsAllowed -> t("Aktifkan izin notifikasi di pengaturan sistem.")
                !permission.exactAlarmAllowed -> t("Notifikasi aktif. Aktifkan alarm tepat pada pengaturan Android.")
                else -> t("Izin notifikasi dan alarm aktif.")
            },
        )
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        val context = own
        refreshNotificationPermission()
        if (granted) Reminders.openExactAlarmSettings(context)
        toast(if (granted) t("Izin notifikasi aktif.") else t("Izin notifikasi belum diberikan."))
    }

    fun openSystemNotificationSettings() {
        Reminders.openNotificationSettings(own)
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
        toast(t("Jam pengingat diperbarui."))
    }

    fun addNotificationTime(time: String) {
        if (Dates.parseTime(time) == null) {
            toast(t("Pilih jam pengingat terlebih dahulu."))
            return
        }
        val state = _ui.value.state
        val times = (state.notifications.times + time).distinct().sorted()
        repository.setNotifications(state.notifications.copy(times = times))
        _ui.update { it.copy(state = repository.current()) }
        syncNotifications()
        toast(t("Pengingat {0} ditambahkan.", time))
    }

    fun removeNotificationTime(time: String) {
        val state = _ui.value.state
        val times = state.notifications.times.filterNot { it == time }
        if (times.isEmpty()) {
            toast(t("Sisakan minimal satu jam, atau matikan jadwal pengingat."))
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
        toast(t("Jadwal notifikasi kembali ke bawaan."))
    }

    fun createCalendarReminder() {
        val context = own
        val budget = budgetOf(repository.current())
        val start = budget.expectedExhaustionDate.clone() as Calendar
        start.set(Calendar.HOUR_OF_DAY, 20)
        start.set(Calendar.MINUTE, 0)
        start.set(Calendar.SECOND, 0)
        start.set(Calendar.MILLISECOND, 0)
        val reminderDate = Dates.short(start)
        val description = t("Saldo saat ini: {0}\n", Money.rupiah(budget.totalBalance)) +
            t("Jatah harian: {0}\n", Money.rupiah(budget.dailyAllowance - budget.wallets.sumOf { it.extraToday })) +
            t("Perkiraan habis: {0}\n", reminderDate) +
            t("Kurangi pengeluaran harian atau tambah pemasukan sebelum tanggal ini.")
        when (val result = com.dompetjatah.app.native.CalendarReminder.upsert(context, Dates.key(start), description)) {
            is com.dompetjatah.app.native.CalendarReminder.Result.Updated ->
                toast(if (result.created) t("Pengingat kalender dibuat.") else t("Pengingat kalender diperbarui."))
            com.dompetjatah.app.native.CalendarReminder.Result.PermissionDenied ->
                toast(t("Izin kalender belum diberikan."))
            com.dompetjatah.app.native.CalendarReminder.Result.Failed ->
                toast(t("Kalender tidak dapat dibuka."))
        }
    }

    private fun syncNotifications() {
        // Every save that changes money ends here, so the widget redraws with it.
        WalletWidget.refresh(own)
        syncReminders(own, repository.current())
    }

    private fun syncReminders(context: Context, state: AppState) {
        runCatching { BillReminder.sync(context, state.dues) }
        runCatching { RecordReminder.sync(context, state) }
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

    // Backup

    fun downloadBackup() {
        val context = own
        val json = backupText(Backup.serialize(_ui.value.state))
        if (json == null) {
            toast(t("Kunci cadangan tidak bisa dibuka lagi. Matikan lalu nyalakan lagi kata sandinya."), long = true)
            return
        }
        val file = PdfExporter.writeBackup(context, Backup.filename(profile = Profiles.slug(own)), json)
        if (file == null) {
            toast(t("Cadangan tidak dapat disimpan."))
            return
        }
        saveToDownloads(file, "application/json", t("Cadangan tidak dapat disimpan. Periksa ruang penyimpanan."))
    }

    /** Locked when a password is set; null when that lock is broken, never a plain file instead. */
    private fun backupText(plain: String): String? =
        if (!backupPrefs.encrypted) plain else backupPrefs.key()?.let { EncryptedBackup.seal(plain, it) }

    private fun publishBackup(failed: Boolean = _ui.value.backup.failed) = _ui.update {
        it.copy(
            backup = BackupUi(
                schedule = backupPrefs.schedule,
                lastDay = backupPrefs.lastDay,
                encrypted = backupPrefs.encrypted,
                failed = failed,
                needsPermission = Downloads.needsPermission(own),
            ),
        )
    }

    /** Runs when the app opens: at most once per day or week, and only when something changed. */
    fun autoBackup() {
        publishBackup()
        val state = repository.current()
        val today = Dates.key(Dates.now())
        // An empty app must not push good backups out of the seven.
        if (backingUp || state.wallets.isEmpty() || _ui.value.backup.needsPermission || !AutoBackup.due(backupPrefs.schedule, backupPrefs.lastDay, today)) return
        backingUp = true
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val content = Backup.create(state).apply { remove("createdAt") }.toString()
                val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
                if (digest == backupPrefs.lastContent) return@withContext true
                val context = own
                val file = backupText(Backup.serialize(state))?.let { PdfExporter.writeBackup(context, AutoBackup.filename(today, Profiles.slug(own)), it) }
                val name = file?.let { Downloads.save(context, it, "application/json") } ?: return@withContext false
                android.util.Log.i("AutoBackup", "Saved $name")
                backupPrefs.done(today, digest)
                // Only after the new one is safe.
                Downloads.pruneBackups(context)
                true
            }
            backingUp = false
            publishBackup(failed = !saved)
        }
    }

    fun setBackupSchedule(schedule: String) {
        backupPrefs.schedule = schedule
        autoBackup()
    }

    fun setBackupPassword(password: String) {
        _ui.update { it.copy(backup = it.backup.copy(working = true)) }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.Default) { backupPrefs.setKey(BackupKey.from(password)) }
            openSheet(Sheet.Backup)
            toast(if (saved) t("Cadangan berikutnya dikunci kata sandi.") else t("Kata sandi tidak bisa disimpan di HP ini."))
            autoBackup()
        }
    }

    fun clearBackupPassword() {
        backupPrefs.clearKey()
        publishBackup()
        toast(t("Cadangan berikutnya tanpa kata sandi."))
    }

    fun openLockedBackup(raw: String, password: String) {
        val file = EncryptedBackup.read(raw) as? EncryptedBackup.File.Locked ?: return
        _ui.update { it.copy(backup = it.backup.copy(working = true)) }
        viewModelScope.launch {
            val plain = withContext(Dispatchers.Default) { EncryptedBackup.open(file, password) }
            publishBackup()
            // Closed while it was working: the answer is not wanted any more.
            if ((_ui.value.sheet as? Sheet.BackupPassword)?.raw != raw) return@launch
            if (plain == null) toast(t("Kata sandi salah atau berkasnya rusak.")) else chooseBackup(plain)
        }
    }

    private fun saveToDownloads(file: java.io.File, mime: String, failed: String) {
        val name = Downloads.save(own, file, mime)
        toast(if (name != null) t("Tersimpan di Download/{0}: {1}", Downloads.FOLDER, name) else failed, long = true)
    }

    fun storageRefused() = toast(t("Izinkan akses penyimpanan supaya berkas bisa disimpan."))

    /** Validates the file, then asks for confirmation. Restore only writes on confirm. */
    fun chooseBackup(raw: String) {
        when (EncryptedBackup.read(raw)) {
            is EncryptedBackup.File.Locked -> return openSheet(Sheet.BackupPassword(raw))
            is EncryptedBackup.File.Damaged -> return toast(t("Berkas cadangan ini rusak."))
            is EncryptedBackup.File.Plain -> Unit
        }
        when (val parsed = Backup.parse(raw)) {
            is Backup.ParseResult.Error -> toast(parsed.message)
            is Backup.ParseResult.Ok -> confirm(
                title = t("Pulihkan cadangan?"),
                message = t("Semua catatan, dompet, dan pengaturan yang ada sekarang akan diganti dengan isi berkas cadangan."),
                confirmLabel = t("Pulihkan"),
                danger = true,
                action = ConfirmAction.RestoreBackup(raw),
            )
        }
    }

    private fun restoreBackup(raw: String) {
        val parsed = Backup.parse(raw) as? Backup.ParseResult.Ok ?: return
        if (!repository.restore(parsed.document)) {
            toast(t("Cadangan tidak dapat disimpan. Periksa ruang penyimpanan."))
            return
        }
        repository.dailyUpkeep()
        val state = repository.current()
        _ui.update {
            it.copy(
                state = state,
                epoch = it.epoch + 1,
                openWallet = null,
                budget = budgetOf(state),
                selectedDate = state.selectedDate ?: Dates.key(Dates.now()),
                sheet = null,
                sheetVisible = false,
                overSheet = null,
                overVisible = false,
            )
        }
        syncNotifications()
        toast(t("Cadangan dipulihkan."))
    }

    fun exportPdf() {
        val context = own
        val ui = _ui.value
        val range = reportRangeKeys(ui)
        val walletFilter = ui.state.reportWalletId.takeIf { it != "all" }
        val entries = ui.expenses.filter { entry ->
            entry.isReported && entry.date >= range.first && entry.date <= range.second && (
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
                    TYPE_INCOME -> t("Pemasukan")
                    TYPE_TRANSFER -> "Transfer"
                    else -> t("Pengeluaran")
                },
                date = "$dateLabel ${entry.time ?: ""}".trim(),
                category = if (entry.type == TYPE_TRANSFER) "Transfer" else categoryLabel(entry.category.orEmpty()),
                wallet = if (entry.type == TYPE_TRANSFER) {
                    "${ui.wallets.firstOrNull { it.id == entry.fromWalletId }?.name ?: DELETED_WALLET} \u2192 " +
                        (ui.wallets.firstOrNull { it.id == entry.toWalletId }?.name ?: DELETED_WALLET)
                } else {
                    ui.wallets.firstOrNull { it.id == entry.walletId }?.name ?: t("Dompet")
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
            walletLabel = ui.wallets.firstOrNull { it.id == ui.state.reportWalletId }?.name ?: t("Semua dompet"),
            totalIncome = Money.rupiah(income),
            totalExpense = Money.rupiah(expense),
            difference = Money.rupiah(income - expense),
        )
        val file = PdfExporter.write(context, report)
        if (file == null) {
            toast(t("Laporan PDF tidak dapat dibuat."))
            return
        }
        saveToDownloads(file, "application/pdf", t("Laporan PDF tidak dapat disimpan. Periksa ruang penyimpanan."))
    }

    fun exportCsv() {
        val context = own
        val file = java.io.File(java.io.File(context.cacheDir, "shared"), "transaksi-${Dates.key(Dates.now())}.csv")
        val written = runCatching {
            file.parentFile?.mkdirs()
            file.writeText(transactionsCsv(_ui.value.state))
        }.isSuccess
        val failed = t("Berkas CSV tidak dapat disimpan. Periksa ruang penyimpanan.")
        if (written) saveToDownloads(file, "text/csv", failed) else toast(failed)
    }

    fun reportRangeKeys(ui: UiState = _ui.value): Pair<String, String> = when (ui.reportRange) {
        "today" -> Dates.key(Dates.now()) to Dates.key(Dates.now())
        "month" -> "${Dates.key(Dates.now()).take(7)}-01" to Dates.key(Dates.now())
        else -> (ui.reportFrom.ifEmpty { "${Dates.key(Dates.now()).take(7)}-01" }) to
            (ui.reportTo.ifEmpty { Dates.key(Dates.now()) })
    }

    // Appearance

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
        val app = own
        val open = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            Uri.parse(BugReport.url(description, bugReportDevice)),
        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(open)
        } catch (_: android.content.ActivityNotFoundException) {
            val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(
                android.content.ClipData.newPlainText(t("Laporan masalah"), BugReport.body(description, bugReportDevice)),
            )
            toast(t("Tidak ada peramban di HP ini. Laporannya sudah disalin."))
        }
        closeSheet()
    }

    fun addWidgetToHome() {
        if (!WalletWidget.requestPin(own)) {
            toast(t("Tahan layar utama, pilih Widget, lalu cari Dompet DEN."))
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
        WalletWidget.refresh(own)
    }

    fun setLanguage(language: String) {
        appearance.language = language
        Language.english = appearance.language == "en"
        publishWidget()
        syncNotifications()
    }

    fun setDebtInstalments(on: Boolean) {
        appearance.debtInstalments = on
        _ui.update { it.copy(debtInstalments = on) }
    }

    fun togglePickDate() {
        appearance.pickDate = !appearance.pickDate
        _ui.update { it.copy(pickDate = appearance.pickDate) }
    }

    fun setGlass(mode: String) {
        appearance.glass = mode
        _ui.update { it.copy(glass = appearance.glass) }
    }

    fun setFont(font: String) {
        appearance.font = font
        _ui.update { it.copy(font = appearance.font) }
    }

    /** [key] is a page's icon key or [NavIconStore.walletKey]. */
    fun setNavIcon(key: String, source: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { navIcons.save(key, source) }
            if (saved) refreshNavIcons()
            toast(if (saved) t("Gambar dipasang.") else t("Gambar tidak dapat dibaca. Pilih gambar lain."))
        }
    }

    fun resetNavIcon(key: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { navIcons.reset(key) }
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
        val wallets = _ui.value.wallets.map { it.id }
        val icons = withContext(Dispatchers.IO) {
            View.entries.mapNotNull { view ->
                val bitmap = navIcons.load(view.iconKey) ?: return@mapNotNull null
                view to CustomNavIcon(bitmap.asImageBitmap(), appearance.navIconThemed(view.iconKey))
            }.toMap()
        }
        val logos = withContext(Dispatchers.IO) {
            wallets.mapNotNull { id -> navIcons.load(NavIconStore.walletKey(id))?.let { id to it.asImageBitmap() } }.toMap()
        }
        _ui.update { it.copy(navIcons = icons, walletLogos = logos) }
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
        _ui.update { it.copy(state = current, budget = budgetOf(current)).keepWallet() }
    }

    internal fun context(): Context = own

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
        AutoCaptureActions.refresh(this)
    }

    @Suppress("unused")
    private fun unusedNormalise(state: AppState) = Normalise.normalise(state)

}
