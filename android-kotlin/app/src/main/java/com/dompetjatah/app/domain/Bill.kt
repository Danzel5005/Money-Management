package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** A bill or an installment, due once or on the same day of every month. */
data class Bill(
    val id: String,
    val name: String,
    val amount: Long,
    /** First due date, "YYYY-MM-DD". */
    val dueDate: String,
    val monthly: Boolean,
    /** How many months it runs; 0 has no end. Unused when it is due once. */
    val times: Int = 0,
    /** Months paid, "YYYY-MM", so moving the due day keeps the history. */
    val paid: List<String> = emptyList(),
    /** The wallet it is paid from. Without one it is only a reminder. */
    val walletId: String? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    /** 0 when there is no end. */
    private val total: Int get() = if (monthly) times else 1

    private fun due(index: Int): String? {
        if (index < 0 || (total > 0 && index >= total)) return null
        return Dates.parseKey(dueDate)?.let { Dates.key(Dates.addMonthsClamped(it, index)) }
    }

    private fun indexOf(due: String): Int {
        val first = Dates.parseKey(dueDate) ?: return -1
        val day = Dates.parseKey(due) ?: return -1
        return (day.get(Calendar.YEAR) - first.get(Calendar.YEAR)) * 12 + day.get(Calendar.MONTH) - first.get(Calendar.MONTH)
    }

    fun isDueOn(day: String): Boolean = due(indexOf(day)) == day

    /** [month] is "YYYY-MM". */
    fun isDueIn(month: String): Boolean = due(indexOf("$month-01")) != null

    fun isPaid(due: String): Boolean = due.take(7) in paid

    /** The oldest unpaid due date, or null once everything is paid. */
    fun nextDue(): String? =
        // One more month than there are payments always holds an unpaid one.
        (0..paid.size).firstNotNullOfOrNull { index -> due(index)?.takeUnless(::isPaid) }

    /** What still has to be paid for this month and any month before it. */
    fun owedBy(today: String): Long =
        generateSequence(0) { it + 1 }.map(::due).takeWhile { it != null && it.take(7) <= today.take(7) }
            .count { !isPaid(it!!) } * amount

    /** The due date to show for this bill: the next one, or the last once it is finished. */
    fun shownDue(): String = nextDue() ?: due(total - 1) ?: dueDate

    /** "Cicilan 3 dari 12"; null when there is nothing to count. */
    fun progress(due: String): String? = if (total > 1) t("Cicilan {0} dari {1}", indexOf(due) + 1, total) else null

    fun withPaid(due: String, isPaid: Boolean): Bill {
        val month = due.take(7)
        return copy(paid = if (isPaid) (paid + month).distinct().sorted() else paid - month)
    }

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("name", name)
        json.put("amount", amount)
        json.put("dueDate", dueDate)
        json.put("monthly", monthly)
        json.put("times", times)
        json.put("paid", JSONArray(paid))
        if (walletId != null) json.put("walletId", walletId)
        return json
    }

    companion object {
        private val KNOWN = setOf("id", "name", "amount", "dueDate", "monthly", "times", "paid", "walletId")

        /** A bill without a readable date has no place on the calendar and is left out. */
        fun listFrom(json: JSONObject): List<Bill> = json.optJSONArray("bills").toObjectList().mapNotNull { raw ->
            val date = Dates.parseKey(raw.optString("dueDate")) ?: return@mapNotNull null
            Bill(
                id = raw.optString("id").ifEmpty { newId() },
                name = raw.optString("name", "Tagihan"),
                amount = raw.optLong("amount", 0L).coerceAtLeast(0L),
                dueDate = Dates.key(date),
                monthly = raw.optBoolean("monthly", false),
                times = raw.optInt("times", 0).coerceAtLeast(0),
                paid = raw.optJSONArray("paid").toStringList(),
                walletId = raw.optStringOrNull("walletId"),
                extra = extras(raw, KNOWN),
            )
        }
    }
}

/** Whole days from [today] to [due]; negative once it has passed. */
fun daysUntil(due: String, today: String): Int {
    val from = Dates.parseKey(today) ?: return 0
    val to = Dates.parseKey(due) ?: return 0
    // Rounded, because a day with a clock change is not 24 hours long.
    return Math.round((to.timeInMillis - from.timeInMillis) / 86_400_000.0).toInt()
}

fun dueLabel(due: String, today: String): String = when (val days = daysUntil(due, today)) {
    0 -> t("jatuh tempo hari ini")
    1 -> t("jatuh tempo besok")
    else -> if (days < 0) t("lewat {0} hari", -days) else t("{0} hari lagi", days)
}

data class BillNotice(val title: String, val text: String)

/** What to notify on [today]: unpaid bills due tomorrow, today or yesterday. */
fun billNotice(bills: List<Bill>, today: String): BillNotice? {
    val now = Dates.parseKey(today) ?: return null
    val due = (-1..1).map { Dates.key(Dates.addDays(now, it)) }
        .flatMap { day -> bills.filter { it.isDueOn(day) && !it.isPaid(day) }.map { it to day } }
    if (due.isEmpty()) return null
    if (due.size == 1) {
        val (bill, day) = due.first()
        return BillNotice("${bill.name}: ${dueLabel(day, today)}", listOfNotNull(Money.rupiah(bill.amount), bill.progress(day)).joinToString(" \u00B7 "))
    }
    return BillNotice(
        t("{0} tagihan belum dibayar", due.size),
        due.joinToString("\n") { (bill, day) -> "${bill.name} ${Money.rupiah(bill.amount)}, ${dueLabel(day, today)}" },
    )
}
