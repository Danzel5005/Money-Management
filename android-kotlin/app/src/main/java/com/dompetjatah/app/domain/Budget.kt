package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The budget arithmetic, ported from `src/budget.js` statement for statement.
 *
 * Money is `Long` rupiah and every division floors like JavaScript's
 * `Math.floor`, so the numbers on screen stay byte-identical to the Capacitor
 * build. The `0.8` near-limit threshold is computed in `Double` on purpose:
 * that is what the browser did.
 */

const val STATUS_SAFE = "safe"
const val STATUS_NEAR = "near"
const val STATUS_OVER = "over"
const val STATUS_EMPTY = "empty"

private val STATUS_PRIORITY = listOf(STATUS_OVER, STATUS_EMPTY, STATUS_NEAR, STATUS_SAFE)

fun getPeriodDates(calendar: Calendar): PeriodDates {
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH)
    val days = Dates.daysInMonth(year, month)
    return PeriodDates(year, month, days)
}

data class PeriodDates(val year: Int, val month: Int, val days: Int)

fun getMonthlyAllowance(wallet: Wallet, date: Calendar): Long {
    if (wallet.periods <= 0) return 0L
    val base = floorDiv(wallet.amount, wallet.periods.toLong())
    val remainder = wallet.amount - base * wallet.periods
    val start = Dates.parseKey(wallet.startDate) ?: startOf(calendarOf(date))
    val lastMonth = (start.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, wallet.periods - 1)
    }
    val isLastMonth = date.get(Calendar.YEAR) == lastMonth.get(Calendar.YEAR) &&
        date.get(Calendar.MONTH) == lastMonth.get(Calendar.MONTH)
    return base + if (isLastMonth) remainder else 0L
}

fun getDailyAllowance(wallet: Wallet, date: Calendar): Long {
    if (wallet.mode == "daily") {
        if (wallet.periods <= 0) return 0L
        val base = floorDiv(wallet.amount, wallet.periods.toLong())
        val start = Dates.parseKey(wallet.startDate) ?: startOf(calendarOf(date))
        val lastDay = Dates.addDays(start, wallet.periods - 1)
        val remainder = wallet.amount - base * wallet.periods
        return base + if (Dates.key(date) == Dates.key(lastDay)) remainder else 0L
    }
    val monthlyAllowance = getMonthlyAllowance(wallet, date)
    val days = getPeriodDates(date).days
    if (days <= 0) return 0L
    val base = floorDiv(monthlyAllowance, days.toLong())
    val remainder = monthlyAllowance - base * days
    return base + if (date.get(Calendar.DAY_OF_MONTH) == days) remainder else 0L
}

/** `getWalletDailyAllowance`: an explicit allowance wins, clamped at zero. */
fun getWalletDailyAllowance(wallet: Wallet, date: Calendar): Long =
    wallet.dailyAllowance?.let { max(0L, it) } ?: getDailyAllowance(wallet, date)

fun getExpectedExhaustionDate(wallet: Wallet, remainingPeriods: Int, date: Calendar): Calendar {
    if (wallet.mode == "daily") return Dates.addDays(date, remainingPeriods)
    val expected = calendarOf(date)
    val day = expected.get(Calendar.DAY_OF_MONTH)
    expected.set(Calendar.DAY_OF_MONTH, 1)
    expected.add(Calendar.MONTH, remainingPeriods)
    val days = Dates.daysInMonth(expected.get(Calendar.YEAR), expected.get(Calendar.MONTH))
    expected.set(Calendar.DAY_OF_MONTH, min(day, days))
    return expected
}

fun getStatus(spent: Long, allowance: Long): String {
    if (spent > allowance) return STATUS_OVER
    // Deliberately Double: the web app compared against `Math.ceil(allowance * 0.8)`.
    if (allowance > 0 && spent >= ceil(allowance.toDouble() * 0.8).toLong()) return STATUS_NEAR
    return STATUS_SAFE
}

fun getWalletStatus(balance: Long, remainingToday: Long, spentToday: Long, dailyAllowance: Long): String =
    if (balance < remainingToday) STATUS_EMPTY else getStatus(spentToday, dailyAllowance)

fun getWorstStatus(statuses: List<String>): String =
    STATUS_PRIORITY.firstOrNull { statuses.contains(it) } ?: STATUS_SAFE

/** [reserved] is what is left of today's allowance; money already spent today is not set aside twice. */
fun calculateRemainingDays(balance: Long, dailyAllowance: Long, reserved: Long = dailyAllowance): Int {
    if (dailyAllowance <= 0) return 0
    return floorDiv(max(balance - max(reserved, 0L), 0L), dailyAllowance).toInt()
}

fun getWalletBalance(wallet: Wallet, expenses: List<Entry>): Long =
    expenses.fold(wallet.amount) { sum, entry ->
        when {
            entry.type == TYPE_TRANSFER -> when (wallet.id) {
                entry.fromWalletId -> sum - entry.amount
                entry.toWalletId -> sum + entry.amount
                else -> sum
            }
            entry.walletId != wallet.id -> sum
            entry.type == TYPE_INCOME -> sum + entry.amount
            else -> sum - entry.amount
        }
    }

fun applyTransferEffect(entries: List<Entry>, walletId: String): Long =
    entries.fold(0L) { sum, entry ->
        if (entry.type != TYPE_TRANSFER) sum
        else if (entry.fromWalletId == walletId) sum - entry.amount
        else if (entry.toWalletId == walletId) sum + entry.amount
        else sum
    }

/**
 * Everything except the transfer being edited (and its admin fee). With nothing
 * being edited all entries count: a null id must not match the null
 * [Entry.linkedTransferId] that every ordinary entry has.
 */
fun entriesExcludingTransfer(entries: List<Entry>, transferId: String?): List<Entry> =
    if (transferId == null) entries else entries.filter { it.id != transferId && it.linkedTransferId != transferId }

data class TransferBalances(
    val fromBalance: Long,
    val toBalance: Long,
    val fromAfter: Long,
    val toAfter: Long,
    val sufficient: Boolean,
)

fun getTransferBalances(
    wallets: List<Wallet>,
    expenses: List<Entry>,
    fromWalletId: String?,
    toWalletId: String?,
    amount: Long,
    fee: Long = 0L,
): TransferBalances {
    val from = wallets.firstOrNull { it.id == fromWalletId }
    val to = wallets.firstOrNull { it.id == toWalletId }
    val fromBalance = from?.let { getWalletBalance(it, expenses) } ?: 0L
    val toBalance = to?.let { getWalletBalance(it, expenses) } ?: 0L
    val fromAfter = fromBalance - amount - fee
    val toAfter = toBalance + amount
    val sufficient = from != null && to != null && Money.isSafe(fromAfter) && fromAfter >= 0 && Money.isSafe(toAfter) && toAfter >= 0
    return TransferBalances(fromBalance, toBalance, fromAfter, toAfter, sufficient)
}

fun transferValidation(
    fromWalletId: String?,
    toWalletId: String?,
    amount: Long,
    fee: Long = 0L,
): String {
    if (fromWalletId.isNullOrEmpty() || toWalletId.isNullOrEmpty() || fromWalletId == toWalletId) {
        return t("Pilih dua dompet yang berbeda.")
    }
    if (!Money.isSafe(amount) || amount <= 0) return t("Nominal transfer harus lebih dari Rp0.")
    if (!Money.isSafe(fee) || fee < 0) return t("Biaya admin tidak valid.")
    return ""
}

data class TransferCandidate(val debitId: String, val incomeId: String, val amount: Long)

fun findTransferCandidates(pending: List<PendingCapture>): List<TransferCandidate> {
    val candidates = mutableListOf<TransferCandidate>()
    for (i in pending.indices) {
        for (j in i + 1 until pending.size) {
            val debit = if (pending[i].type == TYPE_EXPENSE) pending[i] else if (pending[j].type == TYPE_EXPENSE) pending[j] else null
            val income = if (pending[i].type == TYPE_INCOME) pending[i] else if (pending[j].type == TYPE_INCOME) pending[j] else null
            if (debit == null || income == null || debit.amount != income.amount) continue
            val delta = abs(debit.postedAt - income.postedAt)
            if (delta <= 5 * 60 * 1000) {
                candidates.add(TransferCandidate(debit.id, income.id, debit.amount))
            }
        }
    }
    return candidates
}

/** Minimal shape [findTransferCandidates] needs; the inbox row satisfies it. */
interface PendingCapture {
    val id: String
    val type: String
    val amount: Long
    val postedAt: Long
}

fun replaceTransferEntries(entries: List<Entry>, transfer: Entry, feeExpense: () -> Entry): List<Entry> {
    val kept = entries.filter { entry ->
        if (entry.type == TYPE_TRANSFER) entry.id != transfer.id else entry.linkedTransferId != transfer.id
    }
    val next = kept.toMutableList()
    next.add(transfer)
    if ((transfer.fee ?: 0L) > 0) next.add(feeExpense())
    return next
}

// ATURAN STATUS: saldo dompet yang lebih kecil dari sisa jatah membatasi tampilan.
data class WalletDisplay(
    val status: String,
    val isBalanceLimited: Boolean,
    val amount: Long,
    val label: String,
)

fun getWalletDisplay(wallet: WalletBudget): WalletDisplay {
    val status = getWalletStatus(wallet.free, wallet.remainingToday, wallet.spentToday, wallet.dailyAllowance)
    val limited = status == STATUS_EMPTY
    return WalletDisplay(
        status = status,
        isBalanceLimited = limited,
        amount = if (limited) wallet.free else wallet.remainingToday,
        label = if (limited) (if (wallet.setAside > 0) t("Saldo bebas") else t("Saldo")) else if (wallet.remainingToday >= 0) t("Sisa") else t("Lebih"),
    )
}

data class WalletBudget(
    val wallet: Wallet,
    val balance: Long,
    /** Today's allowance, [extraToday] included. */
    val dailyAllowance: Long,
    val spentToday: Long,
    val totalSpent: Long,
    val totalIncome: Long,
    val remainingToday: Long,
    val remainingDays: Int,
    val expectedExhaustionDate: Calendar,
    val status: String,
    /** Unspent allowance of earlier days, added to today only. */
    val extraToday: Long = 0L,
    /** Savings inside this wallet: part of [balance], not of the days it lasts. */
    val setAside: Long = 0L,
) {
    val free: Long get() = freeBalance(balance, setAside)
    val id: String get() = wallet.id
    val name: String get() = wallet.name
}

data class WalletsBudget(
    val wallets: List<WalletBudget>,
    val balances: List<Long>,
    val totalBalance: Long,
    val dailyAllowance: Long,
    val spentToday: Long,
    val totalSpent: Long,
    val totalIncome: Long,
    val remainingDays: Int,
    val expectedExhaustionDate: Calendar,
    val remainingToday: Long,
    val status: String,
)

/** Where the current period of "Tersisa" begins: a date key, or a date and time after a manual restart. */
fun PercentReset.start(today: Calendar): String {
    fun on(month: Calendar) = Dates.key(
        month.get(Calendar.YEAR),
        month.get(Calendar.MONTH) + 1,
        minOf(day, month.getActualMaximum(Calendar.DAY_OF_MONTH)),
    )
    val scheduled = on(today).takeIf { it <= Dates.key(today) } ?: on(Dates.addMonthsClamped(today, -1))
    // Pay that came up to a week early replaces the scheduled date instead of resetting twice.
    return restarted?.takeIf { daysUntil(scheduled, it) <= 7 } ?: scheduled
}

/** What is left of the money at [start] plus everything that came in since: balance / (balance + spent since). */
fun AppState.moneyLeft(totalBalance: Long, start: String): Float {
    // shortcut: spending in the same minute as a manual restart counts as before it, until entries keep seconds.
    val spent = expenses
        .filter { it.type == TYPE_EXPENSE && it.isReported && "${it.date}T${it.time ?: "00:00"}" > start }
        .sumOf { it.amount }
    return (totalBalance.toFloat() / maxOf(totalBalance + spent, 1L)).coerceIn(0f, 1f)
}

/** The one budget Beranda, Kalender, Laporan, the widget and the reminders all show. */
fun AppState.budget(date: Calendar): WalletsBudget =
    calculateWalletsBudget(wallets, expenses, date, categories.specialExpense, bills, goals)

fun calculateWalletsBudget(
    wallets: List<Wallet>,
    expenses: List<Entry>,
    date: Calendar,
    specialExpenseCategories: List<String> = emptyList(),
    bills: List<Bill> = emptyList(),
    goals: List<Goal> = emptyList(),
): WalletsBudget {
    val todayKey = Dates.key(date)
    val walletBudgets = wallets.map { wallet ->
        val transactions = expenses.filter { entry ->
            if (entry.type == TYPE_TRANSFER) {
                entry.fromWalletId == wallet.id || entry.toWalletId == wallet.id
            } else {
                entry.walletId == wallet.id
            }
        }
        val incomes = transactions.filter { it.type == TYPE_INCOME }
        val outgoings = transactions.filter { it.type == TYPE_EXPENSE }
        val totalIncome = incomes.filter { it.isReported }.sumOf { it.amount }
        val totalSpent = outgoings.filter { it.isReported }.sumOf { it.amount }
        val balance = getWalletBalance(wallet, expenses)
        val normalAllowance = getWalletDailyAllowance(wallet, date)
        val extraToday = addedAllowance(wallet, expenses, specialExpenseCategories)[todayKey] ?: 0L
        val dailyAllowance = normalAllowance + extraToday
        val spentToday = outgoings
            .filter { it.date == todayKey && it.usesAllowance(specialExpenseCategories) }
            .sumOf { it.amount }
        val remainingToday = dailyAllowance - spentToday
        val owed = bills.filter { it.walletId == wallet.id }.sumOf { it.owedBy(todayKey) }
        val setAside = setAside(goals, wallet.id)
        val free = freeBalance(balance, setAside)
        val remainingDays = calculateRemainingDays(free - owed, normalAllowance, remainingToday)
        val expectedExhaustionDate = Dates.addDays(date, remainingDays)
        WalletBudget(
            wallet = wallet,
            balance = balance,
            dailyAllowance = dailyAllowance,
            spentToday = spentToday,
            totalSpent = totalSpent,
            totalIncome = totalIncome,
            remainingToday = remainingToday,
            remainingDays = remainingDays,
            expectedExhaustionDate = expectedExhaustionDate,
            status = getWalletStatus(free, remainingToday, spentToday, dailyAllowance),
            extraToday = extraToday,
            setAside = setAside,
        )
    }
    val dailyAllowance = walletBudgets.sumOf { it.dailyAllowance }
    val totalBalance = walletBudgets.sumOf { it.balance }
    val spentToday = expenses
        .filter { it.date == todayKey && it.usesAllowance(specialExpenseCategories) }
        .sumOf { it.amount }
    val totalSpent = expenses.filter { it.type == TYPE_EXPENSE && it.isReported }.sumOf { it.amount }
    val totalIncome = expenses.filter { it.type == TYPE_INCOME && it.isReported }.sumOf { it.amount }
    // Gabungan = sisa hari Dompet 1 + Dompet 2 + ... (bukan saldo total dibagi jatah total),
    // supaya angkanya sama dengan yang tampil di kartu tiap dompet.
    val remainingDays = walletBudgets.sumOf { it.remainingDays }
    return WalletsBudget(
        wallets = walletBudgets,
        balances = walletBudgets.map { it.balance },
        totalBalance = totalBalance,
        dailyAllowance = dailyAllowance,
        spentToday = spentToday,
        totalSpent = totalSpent,
        totalIncome = totalIncome,
        remainingDays = remainingDays,
        expectedExhaustionDate = Dates.addDays(date, remainingDays),
        remainingToday = dailyAllowance - spentToday,
        status = getWorstStatus(walletBudgets.map { it.status }),
    )
}

/** Dompet yang terpilih pada pemilih Beranda/Laporan; "all" memakai gabungan. */
fun scopeWalletBudget(budget: WalletsBudget, walletId: String, date: Calendar): WalletsBudget {
    val wallet = if (walletId == "all") null else budget.wallets.firstOrNull { it.id == walletId }
    if (wallet == null) return budget
    return WalletsBudget(
        wallets = listOf(wallet),
        balances = listOf(wallet.balance),
        totalBalance = wallet.balance,
        dailyAllowance = wallet.dailyAllowance,
        spentToday = wallet.spentToday,
        totalSpent = wallet.totalSpent,
        totalIncome = wallet.totalIncome,
        remainingDays = wallet.remainingDays,
        expectedExhaustionDate = Dates.addDays(date, wallet.remainingDays),
        remainingToday = wallet.remainingToday,
        status = wallet.status,
    )
}

data class NotificationWalletSnapshot(
    val name: String,
    val balance: Long,
    val spentToday: Long,
    /** The normal allowance; [extra] is only true on the snapshot's own day. */
    val dailyAllowance: Long,
    val extra: Long = 0L,
)

data class NotificationSnapshot(val dateKey: String, val wallets: List<NotificationWalletSnapshot>)

// Notifikasi memakai angka mentah; baris nama/nilai dihitung saat alarm berbunyi
// supaya tetap akurat walau app tidak dibuka sejak snapshot terakhir.
fun buildNotificationSnapshot(walletBudgets: List<WalletBudget>, dateKey: String): NotificationSnapshot =
    NotificationSnapshot(
        dateKey = dateKey,
        wallets = walletBudgets.map {
            NotificationWalletSnapshot(it.name, it.free, it.spentToday, it.dailyAllowance - it.extraToday, it.extraToday)
        },
    )

/** Single-wallet maths, kept because the ported tests exercise it directly. */
data class Budget(
    val totalSpent: Long,
    val totalIncome: Long,
    val effectiveAmount: Long,
    val remaining: Long,
    val monthlyAllowance: Long,
    val dailyAllowance: Long,
    val spentToday: Long,
    val spentThisMonth: Long,
    val remainingToday: Long,
    val remainingPeriods: Int,
    val dailyStatus: String,
    val monthlyStatus: String,
    val status: String,
)

fun calculateBudget(
    wallet: Wallet,
    expenses: List<Entry>,
    date: Calendar,
    specialExpenseCategories: List<String> = emptyList(),
): Budget {
    val incomes = expenses.filter { it.type == TYPE_INCOME }
    val expenseEntries = expenses.filter { it.type != TYPE_INCOME && it.type != TYPE_TRANSFER }
    val quotaEntries = expenseEntries.filter { !specialExpenseCategories.contains(it.category) }
    val totalSpent = expenseEntries.sumOf { it.amount }
    val totalIncome = incomes.sumOf { it.amount }
    val effectiveAmount = wallet.amount + totalIncome
    val remaining = effectiveAmount - totalSpent
    val monthlyAllowance = getMonthlyAllowance(wallet, date)
    val dailyAllowance = getDailyAllowance(wallet, date)
    val todayKey = Dates.key(date)
    val monthKey = todayKey.substring(0, 7)
    val spentToday = quotaEntries.filter { it.date == todayKey }.sumOf { it.amount }
    val spentThisMonth = expenseEntries.filter { it.date.startsWith(monthKey) }.sumOf { it.amount }
    val dailyStatus = getStatus(spentToday, dailyAllowance)
    val monthlyStatus = getStatus(spentThisMonth, monthlyAllowance)
    val periodAllowance = if (wallet.periods > 0) floorDiv(wallet.amount, wallet.periods.toLong()) else 0L
    val remainingPeriods = if (remaining > 0) {
        if (periodAllowance > 0) ceil(remaining.toDouble() / periodAllowance).toInt() else wallet.periods
    } else {
        0
    }
    return Budget(
        totalSpent = totalSpent,
        totalIncome = totalIncome,
        effectiveAmount = effectiveAmount,
        remaining = remaining,
        monthlyAllowance = monthlyAllowance,
        dailyAllowance = dailyAllowance,
        spentToday = spentToday,
        spentThisMonth = spentThisMonth,
        remainingToday = dailyAllowance - spentToday,
        remainingPeriods = remainingPeriods,
        dailyStatus = dailyStatus,
        monthlyStatus = monthlyStatus,
        status = if (wallet.mode == "daily") dailyStatus else monthlyStatus,
    )
}

// Calendar helpers

internal fun calendarOf(date: Calendar): Calendar = date.clone() as Calendar

internal fun startOf(date: Calendar): Calendar = Dates.startOfDay(date)

internal fun floorDiv(value: Long, divisor: Long): Long = Math.floorDiv(value, divisor)

/** `new Date()`-equivalent used where the web app defaulted to "now". */
fun today(): Calendar = startOf(Dates.now())
