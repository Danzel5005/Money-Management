package com.dompetjatah.app.backup

import com.dompetjatah.app.domain.daysUntil

const val BACKUP_DAILY = "daily"
const val BACKUP_WEEKLY = "weekly"
const val BACKUP_OFF = "off"

object AutoBackup {
    private const val KEEP = 7

    /** [profile] is the profile's file name part, null for the first one. */
    private fun prefix(profile: String?) = "dompet-den-otomatis-" + if (profile == null) "" else "$profile-"

    fun filename(day: String, profile: String? = null) = "${prefix(profile)}$day.json"

    /** A last day in the future means the clock was set back; then it is simply due. */
    fun due(schedule: String, last: String?, today: String): Boolean = when {
        schedule == BACKUP_OFF -> false
        last == null || last > today -> true
        else -> -daysUntil(last, today) >= (if (schedule == BACKUP_WEEKLY) 7 else 1)
    }

    /** What may go: this profile's automatic files beyond its newest seven. Only names that match are ever removed. */
    fun expired(names: List<String>, profile: String? = null): List<String> = names
        .mapNotNull { name ->
            Regex(Regex.escape(prefix(profile)) + """(\d{4}-\d{2}-\d{2})(?: \((\d+)\))?\.json""").matchEntire(name)
                ?.let { Triple(it.groupValues[1], it.groupValues[2].toIntOrNull() ?: 0, name) }
        }
        .sortedWith(compareByDescending<Triple<String, Int, String>> { it.first }.thenByDescending { it.second })
        .drop(KEEP)
        .map { it.third }
}
