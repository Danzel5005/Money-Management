package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

/** The same number of days one period earlier, first and last day included. */
fun comparisonRange(period: String, today: Calendar): Pair<String, String> = when (period) {
    "week" -> Dates.key(Dates.addDays(today, -13)) to Dates.key(Dates.addDays(today, -7))
    "month" -> Dates.key(Dates.addMonthsClamped(today, -1)).let { "${it.take(7)}-01" to it }
    else -> Dates.key(Dates.addMonthsClamped(today, -12)).let { "${it.take(4)}-01-01" to it }
}

fun comparisonText(now: Long, before: Long): String {
    val change = now - before
    val percent = if (before > 0) (abs(change) * 100.0 / before).roundToInt() else 0
    return when {
        before <= 0 -> t("Belum ada data pembanding")
        change == 0L -> t("Sama seperti sebelumnya")
        change > 0 -> t("Naik {0} ({1}%)", Money.rupiah(change), percent)
        else -> t("Turun {0} ({1}%)", Money.rupiah(-change), percent)
    }
}
