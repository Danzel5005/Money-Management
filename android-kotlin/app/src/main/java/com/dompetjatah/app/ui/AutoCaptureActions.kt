package com.dompetjatah.app.ui

import com.dompetjatah.app.t
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.dompetjatah.app.autocapture.AutoCaptureDb
import com.dompetjatah.app.autocapture.AutoCapturePrefs
import com.dompetjatah.app.autocapture.AutoCaptureStore
import com.dompetjatah.app.autocapture.ListenerHealth
import com.dompetjatah.app.autocapture.PendingTransaction
import com.dompetjatah.app.autocapture.TransactionNotificationListener
import com.dompetjatah.app.autocapture.parsers.ParserRegistry
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Konfirmasi page's behaviour.
 *
 * The pending store is the same `auto_capture.db` the Capacitor build wrote: it
 * is read and written through the existing Java classes, so an update keeps the
 * queue that is already on the device. Accepting a row claims it exactly once,
 * then records the transaction through the normal validated path, a second tap
 * cannot create a second record.
 */
object AutoCaptureActions {

    private val accepting = mutableSetOf<String>()

    /** How many notes "Aktivitas terakhir" shows. */
    private const val ACTIVITY_ROWS = 10

    private data class Loaded(
        val rows: List<PendingCaptureRow>,
        val apps: List<MonitoredAppRow>,
        val pendingCount: Int,
        val activity: List<CaptureActivityRow>,
    )

    private fun store(context: Context) = AutoCaptureStore(AutoCaptureDb(context))

    /** Long enough for Android to answer a rebind request before the status is read again. */
    private const val REBIND_WAIT_MS = 2000L

    /**
     * Reads the inbox when the app comes to the front. A lost listener is asked back
     * and read again shortly after, because the connection arrives asynchronously.
     */
    fun refresh(viewModel: AppViewModel) {
        load(viewModel, silent = true)
        if (TransactionNotificationListener.status(viewModel.context()) == ListenerHealth.Status.DISCONNECTED) {
            reconnect(viewModel)
        }
    }

    fun reconnect(viewModel: AppViewModel) {
        if (viewModel.ui.value.autoCapture.reconnecting) return
        viewModel.updateAutoCapture { it.copy(reconnecting = true) }
        viewModel.scope().launch {
            TransactionNotificationListener.requestRebindIfNeeded(viewModel.context())
            delay(REBIND_WAIT_MS)
            viewModel.updateAutoCapture { it.copy(reconnecting = false) }
            load(viewModel, silent = true)
        }
    }

    fun load(viewModel: AppViewModel, silent: Boolean = false) {
        viewModel.scope().launch {
            if (!silent) viewModel.updateAutoCapture { it.copy(loading = true) }
            val context = viewModel.context()
            try {
                val result = withContext(Dispatchers.IO) {
                    val helper = AutoCaptureDb(context)
                    val captureStore = AutoCaptureStore(helper)
                    val rows = captureStore.pending().map { it.toRow() }
                    val apps = helper.monitoredApps().map { MonitoredAppRow(it.packageName, it.label, it.enabled) }
                    // Diagnostics are extra: failing to read them must not hide the inbox.
                    val activity = runCatching { captureStore.recentLog(ACTIVITY_ROWS) }.getOrDefault(emptyList())
                        .map { CaptureActivityRow(it.id, ParserRegistry.labelFor(it.sourcePackage), it.postedAt, it.reason) }
                    Loaded(rows, apps, captureStore.pendingCount(), activity)
                }
                val (rows, apps, count, activity) = result
                viewModel.updateAutoCapture {
                    it.copy(
                        loading = false,
                        loaded = true,
                        transactions = rows,
                        apps = apps,
                        activity = activity,
                        pendingCount = count,
                        listener = TransactionNotificationListener.status(context),
                        rawLogging = AutoCapturePrefs.rawLoggingEnabled(context),
                        error = "",
                    )
                }
            } catch (error: Exception) {
                viewModel.updateAutoCapture {
                    it.copy(loading = false, error = t("Data auto-catat tidak dapat dibaca dari HP ini."))
                }
            }
        }
    }

    private fun PendingTransaction.toRow(): PendingCaptureRow = PendingCaptureRow(
        id = id,
        sourcePackage = sourcePackage,
        amount = amount,
        type = type,
        merchant = merchant,
        suggestedCategory = suggestedCategory,
        postedAt = postedAt,
        confidence = confidence,
        possibleDuplicate = possibleDuplicate,
    )

    /** Category for a capture: parser suggestion, else Lainnya, else the first valid one. */
    private fun resolveCategory(viewModel: AppViewModel, type: String, suggested: String?): String? {
        val list = viewModel.stateSnapshot().categories.forType(type)
        if (list.isEmpty()) return null
        if (suggested != null && list.contains(suggested)) return suggested
        return if (list.contains("Lainnya")) "Lainnya" else list.first()
    }

    /**
     * Claims the row after the record is already on disk, learns the merchant rule,
     * and reloads the inbox. Claiming after the save is what makes a double tap
     * harmless and a failed write keep the capture.
     */
    fun claimAfterSave(viewModel: AppViewModel, captureId: String, entry: Entry, otherProfile: Int? = null) {
        viewModel.scope().launch {
            val context = viewModel.context()
            val captureStore = store(context)
            try {
                val claimed = withContext(Dispatchers.IO) { captureStore.claimForAccept(captureId) }
                if (claimed == null) {
                    // Already handled by another path; the record stands.
                    load(viewModel, silent = true)
                    viewModel.toast(t("Transaksi tersimpan."))
                    return@launch
                }
                // Another profile's categories mean nothing here.
                if (otherProfile == null && claimed.type != TYPE_INCOME && !entry.note.isNullOrBlank() && !entry.category.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            AutoCaptureDb(context).learnMerchant(
                                AutoCaptureStore.normalizeMerchant(entry.note),
                                entry.category,
                            )
                        }
                    }
                }
                load(viewModel, silent = true)
                viewModel.toast(
                    when {
                        otherProfile != null -> t("Tersimpan di profil {0}.", profileName(viewModel, otherProfile))
                        entry.type == TYPE_INCOME -> t("Pemasukan tersimpan.")
                        else -> t("Pengeluaran tersimpan.")
                    },
                    UndoAction.CaptureAccept(captureId, entry.id, otherProfile),
                )
            } catch (error: Exception) {
                // The transaction is already saved. Reverting would risk recording it
                // twice, so the row stays claimed and the inbox is simply refreshed.
                runCatching { load(viewModel, silent = true) }
                viewModel.toast(t("Transaksi tersimpan."))
            } finally {
                accepting.remove(captureId)
            }
        }
    }

    fun undoAccept(viewModel: AppViewModel, action: UndoAction.CaptureAccept) {
        viewModel.scope().launch {
            val context = viewModel.context()
            val removed = if (action.profileId != null) viewModel.undoInProfile(action.profileId, action.expenseId)
            else viewModel.repository().deleteExpense(action.expenseId)
            if (!removed) {
                viewModel.toast(t("Tidak dapat membatalkan tindakan."))
                return@launch
            }
            val restored = withContext(Dispatchers.IO) { runCatching { store(context).restore(action.captureId) }.getOrDefault(false) }
            viewModel.publishState()
            load(viewModel, silent = true)
            viewModel.toast(if (restored) t("Konfirmasi dibatalkan.") else t("Tidak dapat membatalkan tindakan."))
        }
    }

    private fun profileName(viewModel: AppViewModel, id: Int) =
        viewModel.ui.value.profiles.firstOrNull { it.id == id }?.name.orEmpty()

    /** Hands a capture to another profile's Konfirmasi, without showing anything of that profile. */
    fun move(viewModel: AppViewModel, captureId: String, profileId: Int) {
        if (!accepting.add(captureId)) return
        viewModel.scope().launch {
            val context = viewModel.context()
            try {
                val moved = withContext(Dispatchers.IO) {
                    runCatching {
                        val target = store(Profiles.context(context, profileId))
                        // Copied first: a failure in between leaves it in both, never in neither.
                        store(context).copyTo(target, captureId) && store(context).claimForAccept(captureId) != null
                    }.getOrDefault(false)
                }
                load(viewModel, silent = true)
                if (moved) {
                    viewModel.toast(
                        t("Dipindahkan ke Konfirmasi profil {0}.", profileName(viewModel, profileId)),
                        UndoAction.CaptureMove(captureId, profileId),
                    )
                } else {
                    viewModel.toast(t("Transaksi gagal dipindahkan."))
                }
            } finally {
                accepting.remove(captureId)
            }
        }
    }

    fun undoMove(viewModel: AppViewModel, action: UndoAction.CaptureMove) {
        viewModel.scope().launch {
            val context = viewModel.context()
            val restored = withContext(Dispatchers.IO) {
                runCatching {
                    store(Profiles.context(context, action.profileId)).removePending(action.captureId) &&
                        store(context).restore(action.captureId)
                }.getOrDefault(false)
            }
            load(viewModel, silent = true)
            viewModel.toast(if (restored) t("Transaksi dikembalikan.") else t("Tidak dapat membatalkan tindakan."))
        }
    }

    fun undoIgnore(viewModel: AppViewModel, action: UndoAction.CaptureIgnore) {
        viewModel.scope().launch {
            val context = viewModel.context()
            val restored = withContext(Dispatchers.IO) { runCatching { store(context).restore(action.captureId) }.getOrDefault(false) }
            load(viewModel, silent = true)
            viewModel.toast(if (restored) t("Transaksi dikembalikan.") else t("Tidak dapat membatalkan tindakan."))
        }
    }

    /**
     * Accepts a capture directly from its card, using the same validation as the
     * form. The claim happens inside [AppViewModel.saveExpense] once the record is
     * on disk, so a failure never consumes the pending row.
     */
    fun acceptDirect(viewModel: AppViewModel, row: PendingCaptureRow) {
        if (row.needsAmount) return viewModel.openExpense(row = row)
        // One action per capture until the claim finishes; a double tap or a
        // swipe followed by a tap must never write two records.
        if (!accepting.add(row.id)) return
        val state = viewModel.stateSnapshot()
        val walletId = state.wallets.firstOrNull()?.id
        if (walletId == null) {
            accepting.remove(row.id)
            viewModel.toast(t("Buat dompet terlebih dahulu."))
            return
        }
        val category = resolveCategory(viewModel, row.type, row.suggestedCategory)
        if (category == null) {
            accepting.remove(row.id)
            viewModel.toast(t("Kategori transaksi tidak tersedia."))
            return
        }
        if (row.type != TYPE_INCOME && !claimingAmountAllowed(viewModel, row, walletId)) {
            accepting.remove(row.id)
            return
        }
        val posted = java.util.Calendar.getInstance().apply { timeInMillis = row.postedAt }
        val failure = viewModel.saveExpense(
            AppViewModel.ExpenseInput(
                amount = row.amount,
                walletId = walletId,
                category = category,
                note = (row.merchant ?: "").trim(),
                entryType = row.type,
                captureId = row.id,
                // The record is booked on the confirm day but keeps the clock of the
                // notification, exactly like `toExpenseEntry` did.
                time = String.format(
                    java.util.Locale.US, "%02d:%02d",
                    posted.get(java.util.Calendar.HOUR_OF_DAY), posted.get(java.util.Calendar.MINUTE),
                ),
            ),
        )
        if (failure != null) {
            accepting.remove(row.id)
            viewModel.toast(t("Transaksi gagal disimpan."))
        }
    }

    private fun claimingAmountAllowed(viewModel: AppViewModel, row: PendingCaptureRow, walletId: String): Boolean {
        val state = viewModel.stateSnapshot()
        val wallet = state.wallets.firstOrNull { it.id == walletId } ?: return false
        val available = com.dompetjatah.app.domain.getWalletBalance(wallet, state.expenses)
        if (row.amount <= available) return true
        viewModel.toast(
            t("Nominal melebihi saldo {0} di ", com.dompetjatah.app.domain.Money.formatRupiah(available)) +
                t("{0}. Ubah dulu nominalnya.", wallet.name),
        )
        return false
    }

    fun ignore(viewModel: AppViewModel, captureId: String) {
        viewModel.scope().launch {
            val context = viewModel.context()
            try {
                withContext(Dispatchers.IO) { store(context).ignore(captureId) }
                load(viewModel, silent = true)
                viewModel.toast(t("Transaksi diabaikan."), UndoAction.CaptureIgnore(captureId))
            } catch (error: Exception) {
                viewModel.toast(t("Gagal mengabaikan transaksi."))
            }
        }
    }

    fun restore(viewModel: AppViewModel, captureId: String) {
        viewModel.scope().launch {
            val context = viewModel.context()
            withContext(Dispatchers.IO) { runCatching { store(context).restore(captureId) } }
            load(viewModel, silent = true)
        }
    }

    fun acceptAll(viewModel: AppViewModel) {
        val eligible = InboxRules.eligibleForBulk(viewModel.ui.value.autoCapture.transactions)
        if (eligible.isEmpty()) {
            viewModel.toast(t("Tidak ada transaksi yang aman diterima sekaligus."))
            return
        }
        for (row in eligible) acceptDirect(viewModel, row)
    }

    fun toggleApp(viewModel: AppViewModel, packageName: String) {
        val context = viewModel.context()
        val current = viewModel.ui.value.autoCapture.apps.firstOrNull { it.packageName == packageName } ?: return
        viewModel.scope().launch {
            withContext(Dispatchers.IO) { AutoCaptureDb(context).setMonitoredApp(packageName, !current.enabled) }
            load(viewModel, silent = true)
            if (!current.enabled && viewModel.ui.value.autoCapture.transactions.isEmpty()) {
                load(viewModel, silent = true)
            }
        }
    }

    fun setRawLogging(viewModel: AppViewModel, enabled: Boolean) {
        val context = viewModel.context()
        viewModel.scope().launch {
            withContext(Dispatchers.IO) {
                AutoCapturePrefs.setRawLoggingEnabled(context, enabled)
                if (!enabled) store(context).purgeRawTextOlderThan(Long.MAX_VALUE)
            }
            load(viewModel, silent = true)
        }
    }

    fun deleteAll(viewModel: AppViewModel) {
        viewModel.scope().launch {
            val context = viewModel.context()
            val deleted = withContext(Dispatchers.IO) {
                AutoCapturePrefs.markPendingCleared(context)
                store(context).deleteAllPending()
            }
            load(viewModel, silent = true)
            viewModel.toast(t("{0} transaksi menunggu dihapus.", deleted))
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            }
        }
    }

    fun openBatterySettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }
}
