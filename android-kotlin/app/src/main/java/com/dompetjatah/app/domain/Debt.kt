package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import org.json.JSONArray
import org.json.JSONObject

data class DebtPayment(val id: String, val amount: Long, val date: String)

/**
 * Money borrowed ([owed]) or lent. What is left comes from here alone. A record
 * with the debt's or the payment's id moves the wallet's balance; without a
 * wallet, or after that wallet is deleted, there is no such record.
 */
data class Debt(
    val id: String,
    /** Who it is with. */
    val name: String,
    val owed: Boolean,
    val amount: Long,
    val date: String,
    val dueDate: String? = null,
    /** Monthly instalments from [dueDate] on; 0 is paid back freely. */
    val times: Int = 0,
    val payments: List<DebtPayment> = emptyList(),
    val extra: Map<String, Any?> = emptyMap(),
) {
    val paid: Long get() = payments.sumOf { it.amount }
    val left: Long get() = amount - paid

    /** What is paid in total once [count] instalments are done; the last one takes the rounding. */
    private fun paidAfter(count: Int): Long = if (count >= times) amount else amount / times * count

    /** Instalments that are fully paid. */
    private val done: Int get() = (1..times).count { paidAfter(it) <= paid }

    /** What to pay next. */
    val nextAmount: Long get() = if (times > 0 && left > 0) paidAfter(done + 1) - paid else left

    /** The same thing as a bill, for the calendar and the reminders; null without a due date. */
    fun asBill(): Bill? {
        val due = Dates.parseKey(dueDate ?: return null) ?: return null
        val months = (0 until maxOf(times, 1)).map { Dates.key(Dates.addMonthsClamped(due, it)).take(7) }
        return Bill(
            id = id,
            name = if (owed) t("Utang ke {0}", name) else t("Piutang {0}", name),
            // shortcut: every month shows the usual instalment, though the last or a part-paid one can differ; the debt's page has the exact amount.
            amount = if (times > 0) amount / times else maxOf(left, 0L),
            dueDate = Dates.key(due),
            monthly = times > 0,
            times = times,
            paid = if (left <= 0) months else months.take(done),
        )
    }

    /** The record that puts this in, or takes it out of, a wallet. */
    fun opening(walletId: String?, time: String?): Entry = record(id, amount, date, walletId, time, income = owed)

    fun record(payment: DebtPayment, walletId: String?, time: String?): Entry =
        record(payment.id, payment.amount, payment.date, walletId, time, income = !owed)

    private fun record(id: String, amount: Long, date: String, walletId: String?, time: String?, income: Boolean) = Entry(
        id = id,
        type = if (income) TYPE_INCOME else TYPE_EXPENSE,
        walletId = walletId,
        amount = amount,
        category = "Lainnya",
        note = name,
        date = date,
        time = time,
        timestamp = "${date}T${time ?: "00:00"}:00",
        kind = KIND_DEBT,
        debtId = this.id,
    )

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("name", name)
        json.put("owed", owed)
        json.put("amount", amount)
        json.put("date", date)
        if (dueDate != null) json.put("dueDate", dueDate)
        json.put("times", times)
        json.put("payments", JSONArray(payments.map { JSONObject().put("id", it.id).put("amount", it.amount).put("date", it.date) }))
        return json
    }

    companion object {
        private val KNOWN = setOf("id", "name", "owed", "amount", "date", "dueDate", "times", "payments")

        fun listFrom(json: JSONObject): List<Debt> = json.optJSONArray("debts").toObjectList().map(::fromJson)

        fun fromJson(raw: JSONObject): Debt {
            val due = raw.optStringOrNull("dueDate")?.takeIf { Dates.parseKey(it) != null }
            return Debt(
                id = raw.optString("id").ifEmpty { newId() },
                name = raw.optString("name"),
                owed = raw.optBoolean("owed", true),
                amount = raw.optLong("amount", 0L).coerceAtLeast(0L),
                date = raw.optString("date"),
                dueDate = due,
                // Instalments count from the first due date.
                times = if (due == null) 0 else raw.optInt("times", 0).coerceIn(0, MAX_INSTALMENTS),
                payments = raw.optJSONArray("payments").toObjectList().map {
                    DebtPayment(it.optString("id").ifEmpty { newId() }, it.optLong("amount", 0L).coerceAtLeast(0L), it.optString("date"))
                },
                extra = extras(raw, KNOWN),
            )
        }
    }
}

const val MAX_INSTALMENTS = 360

/** Everything with a due date: bills, and debts that have one. */
val AppState.dues: List<Bill> get() = bills + debts.mapNotNull { it.asBill() }

/** Bills and instalments of [month], "YYYY-MM", paid or not. Money others owe the user is not one of them. */
fun AppState.dueIn(month: String): Long =
    (bills + debts.filter { it.owed }.mapNotNull { it.asBill() }).filter { it.isDueIn(month) }.sumOf { it.amount }

/** A record needs the money to be there, as any expense does. */
private fun shortOf(state: AppState, record: Entry): String? {
    val wallet = state.wallets.firstOrNull { it.id == record.walletId } ?: return null
    val balance = getWalletBalance(wallet, state.expenses.filter { it.id != record.id })
    return if (record.type == TYPE_EXPENSE && record.amount > balance) {
        t("Saldo {0} hanya {1}.", wallet.name, Money.rupiah(balance))
    } else null
}

fun debtProblem(state: AppState, debt: Debt, walletId: String?): String? = when {
    debt.name.isBlank() -> t("Isi nama orangnya.")
    !Money.isSafe(debt.amount) || debt.amount <= 0 -> t("Isi nominalnya.")
    debt.amount < debt.paid -> t("Nominalnya lebih kecil dari yang sudah dibayar.")
    debt.times < 0 || debt.times > MAX_INSTALMENTS || debt.times > debt.amount -> t("Jumlah cicilan tidak valid.")
    debt.times > 0 && debt.dueDate == null -> t("Isi tanggal cicilan pertama.")
    debt.dueDate != null && debt.dueDate < debt.date -> t("Jatuh tempo tidak bisa sebelum tanggal utangnya.")
    else -> shortOf(state, debt.opening(walletId, null))
}

/** Writes a new or changed debt together with its record; no wallet means no record. */
fun saveDebt(state: AppState, debt: Debt, walletId: String?, time: String?): AppState {
    val before = state.expenses.firstOrNull { it.id == debt.id }
    val known = state.debts.any { it.id == debt.id }
    return state.copy(
        debts = if (known) state.debts.map { if (it.id == debt.id) debt else it } else state.debts + debt,
        expenses = state.expenses.filterNot { it.id == debt.id }
            // Payments carry the name too.
            .map { if (it.debtId == debt.id) it.copy(note = debt.name) else it } +
            listOfNotNull(if (walletId == null) null else debt.opening(walletId, before?.time ?: time)),
    )
}

fun paymentProblem(state: AppState, debt: Debt, payment: DebtPayment, walletId: String?): String? = when {
    !Money.isSafe(payment.amount) || payment.amount <= 0 -> t("Isi nominalnya.")
    payment.amount > debt.left -> t("Sisanya hanya {0}.", Money.rupiah(debt.left))
    else -> shortOf(state, debt.record(payment, walletId, null))
}

fun payDebt(state: AppState, debtId: String, payment: DebtPayment, walletId: String?, time: String?): AppState? {
    val debt = state.debts.firstOrNull { it.id == debtId } ?: return null
    return state.copy(
        debts = state.debts.map { if (it.id == debtId) it.copy(payments = it.payments + payment) else it },
        expenses = state.expenses + listOfNotNull(if (walletId == null) null else debt.record(payment, walletId, time)),
    )
}

fun removePayment(state: AppState, debtId: String, paymentId: String): AppState = state.copy(
    debts = state.debts.map { debt -> if (debt.id == debtId) debt.copy(payments = debt.payments.filterNot { it.id == paymentId }) else debt },
    expenses = state.expenses.filterNot { it.id == paymentId },
)

/** The debt and all its records go to the trash as one. */
fun trashDebt(state: AppState, id: String, today: String): AppState? {
    val debt = state.debts.firstOrNull { it.id == id } ?: return null
    val (gone, left) = state.expenses.partition { it.debtId == id }
    return state.copy(
        debts = state.debts - debt,
        expenses = left,
        trash = state.trash.filterNot { it.id == id } + TrashItem(id, today, gone.sortedByDescending { it.id == id }, debt = debt),
    )
}
