package com.dompetjatah.app.domain

import com.dompetjatah.app.Language
import com.dompetjatah.app.t
import java.util.Calendar
import java.util.Locale

/**
 * Date keys and Indonesian labels.
 *
 * The web app formats with `Intl.DateTimeFormat("id-ID")`; the strings below are
 * exactly what that produced (checked against Node with the same ICU data), so
 * no screen changes wording when it moves to Compose.
 */
object Dates {
    val MONTHS_SHORT get() = arrayOf(t("Jan"), t("Feb"), t("Mar"), t("Apr"), t("Mei"), t("Jun"), t("Jul"), t("Agu"), t("Sep"), t("Okt"), t("Nov"), t("Des"))
    val MONTHS_LONG get() = arrayOf(
        t("Januari"), t("Februari"), t("Maret"), t("April"), t("Mei"), t("Juni"),
        t("Juli"), t("Agustus"), t("September"), t("Oktober"), t("November"), t("Desember"),
    )
    val DAYS_SHORT get() = arrayOf(t("Min"), t("Sen"), t("Sel"), t("Rab"), t("Kam"), t("Jum"), t("Sab"))
    val DAYS_LONG get() = arrayOf(t("Minggu"), t("Senin"), t("Selasa"), t("Rabu"), t("Kamis"), t("Jumat"), t("Sabtu"))

    fun now(): Calendar = Calendar.getInstance()

    fun key(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun key(calendar: Calendar): String = key(
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )

    fun parseKey(value: String?): Calendar? {
        if (value == null || value.length < 10) return null
        val year = value.substring(0, 4).toIntOrNull() ?: return null
        val month = value.substring(5, 7).toIntOrNull() ?: return null
        val day = value.substring(8, 10).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
    }

    fun startOfDay(calendar: Calendar): Calendar = (calendar.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun addDays(calendar: Calendar, days: Int): Calendar = (calendar.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, days)
    }

    /** Month arithmetic clamps the day so 31 Jan + 1 month can never skip a month. */
    fun addMonthsClamped(calendar: Calendar, months: Int): Calendar {
        val clone = calendar.clone() as Calendar
        val day = clone.get(Calendar.DAY_OF_MONTH)
        clone.set(Calendar.DAY_OF_MONTH, 1)
        clone.add(Calendar.MONTH, months)
        clone.set(Calendar.DAY_OF_MONTH, minOf(day, clone.getActualMaximum(Calendar.DAY_OF_MONTH)))
        return clone
    }

    fun daysInMonth(year: Int, month: Int): Int = Calendar.getInstance().apply {
        clear()
        set(year, month, 1)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)

    /** Empty cells before the 1st of a month in a 7-column grid. */
    fun leadingBlanks(year: Int, month: Int, mondayFirst: Boolean): Int {
        val weekday = weekdayIndex(Calendar.getInstance().apply { clear(); set(year, month, 1) })
        return if (mondayFirst) (weekday + 6) % 7 else weekday
    }

    /** Keeps a date key inside an optional range; keys compare in date order. */
    fun clampKey(key: String, min: String?, max: String?): String = when {
        min != null && key < min -> min
        max != null && key > max -> max
        else -> key
    }

    /** 0 = Min … 6 = Sab */
    fun weekdayIndex(calendar: Calendar): Int = calendar.get(Calendar.DAY_OF_WEEK) - 1

    fun short(calendar: Calendar): String =
        "${calendar.get(Calendar.DAY_OF_MONTH)} ${MONTHS_SHORT[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"

    fun shortTwoDigit(calendar: Calendar): String = String.format(
        Locale.US, "%02d %s %d",
        calendar.get(Calendar.DAY_OF_MONTH),
        MONTHS_SHORT[calendar.get(Calendar.MONTH)],
        calendar.get(Calendar.YEAR),
    )

    fun long(calendar: Calendar): String =
        "${calendar.get(Calendar.DAY_OF_MONTH)} ${MONTHS_LONG[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"

    /** "Kamis, 17 Desember": the top bar's date. */
    fun weekdayDayMonth(calendar: Calendar): String =
        "${DAYS_LONG[weekdayIndex(calendar)]}, ${calendar.get(Calendar.DAY_OF_MONTH)} ${MONTHS_LONG[calendar.get(Calendar.MONTH)]}"

    /** "Kamis, 17 Desember 2026": the calendar's selected day. */
    fun full(calendar: Calendar): String =
        "${DAYS_LONG[weekdayIndex(calendar)]}, ${calendar.get(Calendar.DAY_OF_MONTH)} ${MONTHS_LONG[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"

    fun monthLabel(calendar: Calendar): String =
        "${MONTHS_LONG[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"

    fun monthShort(calendar: Calendar): String = MONTHS_SHORT[calendar.get(Calendar.MONTH)]

    fun weekdayShort(calendar: Calendar): String = DAYS_SHORT[weekdayIndex(calendar)]

    /** "12.30" in Indonesian, "12:30" in English. */
    fun timeLabel(hour: Int, minute: Int): String = String.format(Locale.US, if (Language.english) "%02d:%02d" else "%02d.%02d", hour, minute)

    fun timeLabel(value: String): String {
        val (hour, minute) = parseTime(value) ?: return value
        return timeLabel(hour, minute)
    }

    /** Parses "HH:mm"; null for anything that is not a real time. */
    fun parseTime(value: String?): Pair<Int, Int>? {
        if (value == null || value.length != 5 || value[2] != ':') return null
        val hour = value.substring(0, 2).toIntOrNull() ?: return null
        val minute = value.substring(3, 5).toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    /** Replaces only the hour of "HH:mm"; the minute is never touched, and vice versa. */
    fun withHour(time: String, hour: Int): String = timeKey(hour, parseTime(time)?.second ?: 0)

    fun withMinute(time: String, minute: Int): String = timeKey(parseTime(time)?.first ?: 0, minute)

    fun timeKey(hour: Int, minute: Int): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun currentTimeKey(): String {
        val now = now()
        return String.format(Locale.US, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
    }

    fun minuteOfDay(value: String?): Int? {
        val (hour, minute) = parseTime(value) ?: return null
        return hour * 60 + minute
    }

    fun fromMinuteOfDay(total: Int): String =
        String.format(Locale.US, "%02d:%02d", (total / 60) % 24, total % 60)
}
