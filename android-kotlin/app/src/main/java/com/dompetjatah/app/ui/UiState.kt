package com.dompetjatah.app.ui

import com.dompetjatah.app.backup.BACKUP_DAILY
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.t
import com.dompetjatah.app.autocapture.ListenerHealth
import com.dompetjatah.app.autocapture.parsers.GmailLivinParser
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.WalletsBudget
import androidx.compose.ui.graphics.ImageBitmap
import com.dompetjatah.app.ui.components.CustomNavIcon

/** The four pages, in swipe order. */
enum class View(private val label: String, val icon: AppIcon) {
    Home("Beranda", AppIcon.Home),
    Inbox("Konfirmasi", AppIcon.Bell),
    Calendar("Kalender", AppIcon.Calendar),
    Reports("Laporan", AppIcon.Chart),
    ;

    val title: String get() = t(label)

    /** File and preference name of this page's custom icon. */
    val iconKey: String get() = name.lowercase(java.util.Locale.ROOT)
}

/** The form a saved entry is edited in. The expense form has no second wallet or fee, so a transfer never opens there. */
fun editSheet(entry: Entry): Sheet =
    if (entry.debtId != null) Sheet.DebtDetail(entry.debtId)
    else if (entry.type == TYPE_TRANSFER) Sheet.Transfer(editingId = entry.id)
    else Sheet.TransactionEntry(editingId = entry.id, entryType = entry.type)

/** The pages of Pengaturan, everyday things first. */
enum class SettingsCategory(val icon: AppIcon) {
    Profile(AppIcon.Person),
    Wallets(AppIcon.Wallet),
    Recording(AppIcon.Edit),
    Reminders(AppIcon.Bell),
    Appearance(AppIcon.Contrast),
    Widget(AppIcon.Tiles),
    Security(AppIcon.Lock),
    Data(AppIcon.Archive),
    About(AppIcon.Info),
    ;

    val title: String
        get() = when (this) {
            Profile -> t("Profil")
            Wallets -> t("Dompet")
            Recording -> t("Pencatatan")
            Reminders -> t("Pengingat")
            Appearance -> t("Tampilan")
            Widget -> t("Widget layar utama")
            Security -> t("Kunci aplikasi")
            Data -> t("Data")
            About -> t("Pembaruan dan bantuan")
        }
}

/** One profile as the screens show it. */
data class ProfileRow(val id: Int, val name: String, val locked: Boolean)

/** Which sheet is open. Mirrors `ui.modalType` in the web app. */
sealed class Sheet {
    data object TransactionChoice : Sheet()
    data class TransactionEntry(
        val editingId: String? = null,
        val entryType: String = "expense",
        val prefillAmount: Long? = null,
        val prefillCategory: String? = null,
        val prefillNote: String? = null,
        val prefillWalletId: String? = null,
        val captureId: String? = null,
        /** Set when this records the payment of a bill. */
        val bill: BillDetail? = null,
    ) : Sheet()

    /** At most one of the wallets is chosen in advance. */
    data class Transfer(val editingId: String? = null, val toWalletId: String? = null, val fromWalletId: String? = null) : Sheet()
    data object Debts : Sheet()
    data class DebtDetail(val id: String) : Sheet()
    data class DebtForm(val editingId: String? = null) : Sheet()
    data class DebtPay(val id: String) : Sheet()

    /** Everything bought, read from the notes. */
    data object Items : Sheet()
    data class ItemDetail(val key: String) : Sheet()
    data object Goals : Sheet()
    data class GoalDetail(val id: String) : Sheet()
    data class GoalForm(val editingId: String? = null) : Sheet()
    data class BillForm(val editingId: String? = null, val date: String) : Sheet()

    /** One due date of one bill. */
    data class BillDetail(val id: String, val due: String) : Sheet()
    data object Wallets : Sheet()
    data class WalletForm(val editingId: String? = null) : Sheet()

    /** Names a new profile, or renames the open one. */
    data class ProfileForm(val rename: Boolean = false) : Sheet()
    data object DeleteProfile : Sheet()

    /** Deleting a wallet deletes its money, so it asks for the wallet's name. */
    data class DeleteWallet(val id: String) : Sheet()
    data class Categories(val type: String = "expense") : Sheet()
    data class CategoryForm(val type: String = "expense", val editingName: String? = null) : Sheet()
    data object GreetingEdit : Sheet()
    data object Backup : Sheet()
    data object AutoCaptureSettings : Sheet()
    data object ParserTest : Sheet()
    data object BugReport : Sheet()
    data object Trash : Sheet()

    /** Makes the backup password, or asks for the one that opens [raw]. */
    data class BackupPassword(val raw: String? = null) : Sheet()
    data class Reconcile(val walletId: String) : Sheet()
    data class Confirmation(
        val title: String,
        val message: String,
        val confirmLabel: String,
        val danger: Boolean,
        val action: ConfirmAction,
        /** A second way to go ahead, under the first. */
        val otherLabel: String? = null,
        val otherAction: ConfirmAction? = null,
    ) : Sheet()

    /** "Lihat semua" from Beranda: every entry of one type. */
    data class AllEntries(val type: String, val walletId: String = "all") : Sheet()
    data class TimePicker(val target: String, val key: String, val time: String) : Sheet()
}

sealed class ConfirmAction {
    data class DeleteEntry(val id: String, val keepBalance: Boolean) : ConfirmAction()
    data class RestoreEntry(val id: String) : ConfirmAction()

    /** Null empties the trash. */
    data class DeleteForever(val id: String?) : ConfirmAction()
    data class Adjust(val walletId: String, val delta: Long) : ConfirmAction()

    /** The other answer to a difference: record what was forgotten. */
    data class RecordMissing(val walletId: String, val delta: Long) : ConfirmAction()
    data class DeleteBill(val id: String) : ConfirmAction()
    data class DeleteGoal(val id: String) : ConfirmAction()
    data class DeleteDebt(val id: String) : ConfirmAction()
    data class RemovePayment(val debtId: String, val paymentId: String) : ConfirmAction()
    data class DeleteCategory(val type: String, val name: String) : ConfirmAction()
    data object DeletePendingCaptures : ConfirmAction()
    data class RestoreBackup(val raw: String) : ConfirmAction()
    data object JoinBeta : ConfirmAction()
    data object ExitApp : ConfirmAction()
}

/** Everything the screens need that is not persisted. Rebuilt each launch. */
data class UiState(
    val ready: Boolean = false,
    val state: AppState = AppState(),
    /** Goes up when a backup replaced everything, so amounts jump instead of roll. */
    val epoch: Int = 0,
    val budget: WalletsBudget? = null,
    val view: View = View.Home,
    /** The wallet whose own page is open, over the page of [view]. */
    val openWallet: String? = null,
    val sheet: Sheet? = null,
    val sheetVisible: Boolean = false,
    /** The open form has written its record and shows "Tercatat" until it closes. */
    val saved: Boolean = false,
    /** A modal opened from inside [sheet], drawn on top of it; closing it returns to [sheet]. */
    val overSheet: Sheet? = null,
    val overVisible: Boolean = false,
    /** The open page of Pengaturan; null is the list. */
    val settingsCategory: SettingsCategory? = null,
    val profiles: List<ProfileRow> = emptyList(),
    val profileId: Int = Profiles.FIRST,
    val glass: String = "liquid",
    /** Set once the person confirmed leaving; the activity finishes on it. */
    val exitRequested: Boolean = false,
    /** Home screen widget, set in Pengaturan: wallets shown (null = all), total row, background. */
    val widgetWallets: Set<String>? = null,
    val widgetTotal: Boolean = true,
    val widgetBackground: String = "liquid",
    val toast: Toast? = null,
    val todayKey: String = "",
    val calendarYear: Int = 0,
    val calendarMonth: Int = 0,
    val selectedDate: String? = null,
    val reportPeriod: String = "week",
    val reportType: String = "all",
    val reportRange: String = "month",
    val reportFrom: String = "",
    val reportTo: String = "",
    val listLimit: Int = 30,
    val notificationPermission: Boolean = false,
    val autoCapture: AutoCaptureUi = AutoCaptureUi(),
    val saveFailed: Boolean = false,
    val theme: String = "system",
    val font: String = "md",
    val pickDate: Boolean = true,
    val debtInstalments: Boolean = false,
    val addTimeDraft: String = "12:00",
    val timePicker: Sheet.TimePicker? = null,
    val migrationFailed: String? = null,
    /** Decoded custom navigation icons; a page without one uses the built-in icon. */
    val navIcons: Map<View, CustomNavIcon> = emptyMap(),
    /** Gallery pictures on wallet cards, by wallet id. */
    val walletLogos: Map<String, ImageBitmap> = emptyMap(),
    val lock: LockUi = LockUi(),
    val backup: BackupUi = BackupUi(),
) {
    val wallets: List<com.dompetjatah.app.domain.Wallet> get() = state.wallets
    val expenses: List<com.dompetjatah.app.domain.Entry> get() = state.expenses
    val needsSetup: Boolean get() = ready && state.wallets.isEmpty()
    val fontScale: Float
        get() = (com.dompetjatah.app.data.AppearancePrefs.FONT_SCALES[font] ?: 1.0).toFloat()
}

data class BackupUi(
    val schedule: String = BACKUP_DAILY,
    val lastDay: String? = null,
    val encrypted: Boolean = false,
    /** The last automatic backup could not be written. */
    val failed: Boolean = false,
    /** Android 9 and older: nothing is written until the user allows it. */
    val needsPermission: Boolean = false,
    /** Making a key from a password takes a moment. */
    val working: Boolean = false,
)

/** What the PIN screen is up for. */
sealed class PinTask {
    data object Unlock : PinTask()
    data object Change : PinTask()
    data object TurnOff : PinTask()

    /** [forgot] came from the lock, so going back returns to it. */
    data class Create(val forgot: Boolean) : PinTask()
}

data class LockUi(
    val enabled: Boolean = false,
    val fingerprint: Boolean = true,
    /** This phone has a fingerprint enrolled. */
    val fingerprintReady: Boolean = false,
    val minutes: Int = 1,
    /** Null while the app is open. */
    val task: PinTask? = null,
    val checking: Boolean = false,
    val wrong: Boolean = false,
    /** Goes up with every answer, which empties the dots. */
    val attempts: Int = 0,
    /** Goes up every time the app comes back, which asks for the fingerprint again. */
    val shown: Int = 0,
)

/** Closes the modal on top: the stacked one if there is one, else the sheet. */
fun UiState.withTopClosed(): UiState =
    if (overSheet != null) copy(overSheet = null, overVisible = false, saved = false)
    else copy(sheet = null, sheetVisible = false, saved = false)

/** Closes the wallet page once its wallet is gone. */
fun UiState.keepWallet(): UiState =
    if (openWallet == null || state.wallets.any { it.id == openWallet }) this else copy(openWallet = null)

/** Undo target attached to a toast; mirrors the web's `ui.undoAction`. */
sealed class UndoAction {
    data class Transfer(val transferId: String) : UndoAction()
    data class Delete(val id: String) : UndoAction()
    /** [profileId] is set when it was recorded in another profile. */
    data class CaptureAccept(val captureId: String, val expenseId: String, val profileId: Int? = null) : UndoAction()
    data class CaptureMove(val captureId: String, val profileId: Int) : UndoAction()
    data class CaptureIgnore(val captureId: String) : UndoAction()
}

data class Toast(val message: String, val undo: UndoAction? = null, val id: Long = 0)

/** The Konfirmasi page's five states, mirroring `renderAutoCaptureView`. */
data class AutoCaptureUi(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val transactions: List<PendingCaptureRow> = emptyList(),
    val listener: ListenerHealth.Status = ListenerHealth.Status.NO_PERMISSION,
    /** A rebind was requested and its result is not known yet. */
    val reconnecting: Boolean = false,
    val rawLogging: Boolean = false,
    val apps: List<MonitoredAppRow> = emptyList(),
    val activity: List<CaptureActivityRow> = emptyList(),
    val pendingCount: Int = 0,
    val error: String = "",
) {
    val permissionGranted: Boolean get() = listener != ListenerHealth.Status.NO_PERMISSION
    val enabledApps: List<MonitoredAppRow> get() = apps.filter { it.enabled }
}

data class PendingCaptureRow(
    val id: String,
    val sourcePackage: String,
    val amount: Long,
    val type: String,
    val merchant: String?,
    val suggestedCategory: String?,
    val postedAt: Long,
    val confidence: Int,
    val possibleDuplicate: Boolean,
) {
    fun provider(): CaptureProvider =
        CAPTURE_PROVIDERS.firstOrNull { it.packageName == sourcePackage }
            ?: CaptureProvider(sourcePackage, t("Aplikasi"), "?", "lain")

    /** The notification stopped before the amount, so only the form can finish it. */
    val needsAmount: Boolean get() = amount <= 0

    fun confidenceLabel(): String = when {
        confidence >= 80 -> t("Yakin")
        confidence >= 60 -> t("Cukup yakin")
        else -> t("Perlu dicek")
    }

    fun dayKey(): String = com.dompetjatah.app.domain.Dates.key(
        java.util.Calendar.getInstance().apply { timeInMillis = postedAt },
    )
}

data class MonitoredAppRow(val packageName: String, val label: String, val enabled: Boolean)

data class CaptureProvider(
    val packageName: String,
    val label: String,
    val initial: String,
    val tone: String,
)

/** Same providers, same order, same tones as `auto-capture.js`. */
val CAPTURE_PROVIDERS = listOf(
    CaptureProvider("com.gojek.gopay", "GoPay", "G", "gopay"),
    CaptureProvider("ovo.id", "OVO", "O", "ovo"),
    CaptureProvider("id.dana", "DANA", "D", "dana"),
    CaptureProvider("com.shopeepay.id", "ShopeePay", "S", "shopeepay"),
    CaptureProvider("com.bca", "BCA mobile", "B", "bca"),
    CaptureProvider("com.bca.mybca.omni.android", "myBCA", "B", "bca"),
    CaptureProvider("id.bmri.livin", "Livin' by Mandiri", "L", "livin"),
    CaptureProvider(GmailLivinParser.PACKAGE, "Livin' (Gmail)", "L", "livin"),
    CaptureProvider("id.co.bri.brimo", "BRImo", "R", "brimo"),
    CaptureProvider("com.jago.digitalBanking", "Jago", "J", "jago"),
)

/** Inbox grouping and totals, ported from `auto-capture.js`. */
object InboxRules {
    fun dayKey(timestamp: Long): String = com.dompetjatah.app.domain.Dates.key(
        java.util.Calendar.getInstance().apply { timeInMillis = timestamp },
    )

    data class Group(val key: String, val label: String, val items: List<PendingCaptureRow>)

    fun groupByDay(rows: List<PendingCaptureRow>, now: Long): List<Group> {
        val today = dayKey(now)
        val yesterday = dayKey(now - 24 * 60 * 60 * 1000)
        val buckets = LinkedHashMap<String, MutableList<PendingCaptureRow>>()
        for (row in rows) buckets.getOrPut(dayKey(row.postedAt)) { mutableListOf() }.add(row)
        return buckets.keys.sortedDescending().map { key ->
            Group(
                key = key,
                label = when (key) {
                    today -> t("Hari ini")
                    yesterday -> t("Kemarin")
                    else -> com.dompetjatah.app.domain.Dates.run { parseKey(key)?.let(::full) } ?: key
                },
                items = buckets[key]!!.sortedByDescending { it.postedAt },
            )
        }
    }

    fun totals(rows: List<PendingCaptureRow>): Triple<Long, Long, Int> {
        var incoming = 0L
        var outgoing = 0L
        for (row in rows) {
            if (row.type == "income") incoming += row.amount else outgoing += row.amount
        }
        return Triple(incoming, outgoing, rows.size)
    }

    /** Bulk accept excludes suspected duplicates and low-confidence rows. */
    fun eligibleForBulk(rows: List<PendingCaptureRow>, minimumConfidence: Int = 60): List<PendingCaptureRow> =
        rows.filter { !it.needsAmount && !it.possibleDuplicate && it.confidence >= minimumConfidence }

    fun heldBack(rows: List<PendingCaptureRow>, minimumConfidence: Int = 60): List<PendingCaptureRow> =
        rows.filter { it.needsAmount || it.possibleDuplicate || it.confidence < minimumConfidence }

    fun signedAmount(row: PendingCaptureRow): String =
        if (row.needsAmount) t("Isi nominal") else (if (row.type == "income") "+" else "-") + com.dompetjatah.app.domain.Money.formatRupiah(row.amount)
}
