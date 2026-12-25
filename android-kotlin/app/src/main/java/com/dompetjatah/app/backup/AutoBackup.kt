package com.dompetjatah.app.backup

import com.dompetjatah.app.domain.daysUntil

const val BACKUP_DAILY = "daily"
const val BACKUP_WEEKLY = "weekly"
const val BACKUP_OFF = "off"

object AutoBackup {
    private const val KEEP = 7

    /** A name of its own: only files that match are ever removed. */
    private val NAME = Regex("""dompet-den-otomatis-(\d{4}-\d{2}-\d{2})(?: \((\d+)\))?\.json""")

    fun filename(day: String) = "dompet-den-otomatis-$day.json"

    /** A last day in the future means the clock was set back; then it is simply due. */
    fun due(schedule: String, last: String?, today: String): Boolean = when {
        schedule == BACKUP_OFF -> false
        last == null || last > today -> true
        else -> -daysUntil(last, today) >= (if (schedule == BACKUP_WEEKLY) 7 else 1)
    }

    /** What may go: the automatic files beyond the newest seven. */
    fun expired(names: List<String>): List<String> = names
        .mapNotNull { name -> NAME.matchEntire(name)?.let { Triple(it.groupValues[1], it.groupValues[2].toIntOrNull() ?: 0, name) } }
        .sortedWith(compareByDescending<Triple<String, Int, String>> { it.first }.thenByDescending { it.second })
        .drop(KEEP)
        .map { it.third }
}
