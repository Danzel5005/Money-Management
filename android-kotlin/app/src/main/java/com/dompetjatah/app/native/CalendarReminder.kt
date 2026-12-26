package com.dompetjatah.app.native

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.dompetjatah.app.data.Profiles
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

/**
 * The device-calendar reminder for the day the money is expected to run out.
 *
 * Same behaviour as `calendar-reminder.js`: one event with a fixed title is
 * reused instead of adding a new one on every tap, and duplicates left by older
 * versions are removed. Uses CalendarContract directly, which is what the
 * Capacitor calendar plugin did underneath.
 */
object CalendarReminder {

    const val TITLE = "Hari terakhir jatah habis"

    private const val PREFS = "dompet-jatah-calendar"
    private const val KEY_EVENT_ID = "event_id"
    private const val KEY_TITLE = "title"

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    sealed class Result {
        data class Updated(val created: Boolean) : Result()
        data object PermissionDenied : Result()
        data object Failed : Result()
    }

    /**
     * Creates or updates the reminder at 20:00 on [dateKey].
     *
     * @param description the same four lines the web app wrote into the event.
     */
    fun upsert(context: Context, dateKey: String, description: String): Result {
        if (!hasPermission(context)) return Result.PermissionDenied
        val start = (com.dompetjatah.app.domain.Dates.parseKey(dateKey) ?: Calendar.getInstance()).apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.MINUTE, 30) }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Each profile has its own event; after a rename the old title still finds it.
        val title = Profiles.slug(context)?.let { Profiles.label(context, TITLE) } ?: TITLE
        val known = prefs.getString(KEY_TITLE, null) ?: title
        return try {
            val resolver = context.contentResolver
            val calendarId = writableCalendarId(context)
            if (calendarId == null) return Result.Failed

            val existing = mutableListOf<Pair<Long, Long>>()
            val from = System.currentTimeMillis()
            val to = from + 10L * 365 * 24 * 60 * 60 * 1000
            resolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID, CalendarContract.Events.CALENDAR_ID),
                "${CalendarContract.Events.TITLE} = ? AND ${CalendarContract.Events.DTSTART} BETWEEN ? AND ?",
                arrayOf(known, from.toString(), to.toString()),
                "${CalendarContract.Events.DTSTART} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    existing.add(cursor.getLong(0) to cursor.getLong(1))
                }
            }

            val values = ContentValues().apply {
                put(CalendarContract.Events.TITLE, title)
                put(CalendarContract.Events.DESCRIPTION, description)
                put(CalendarContract.Events.DTSTART, start.timeInMillis)
                put(CalendarContract.Events.DTEND, end.timeInMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }

            if (existing.isEmpty()) {
                values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
                val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (uri == null) return Result.Failed
                prefs.edit {
                    putString(KEY_EVENT_ID, uri.lastPathSegment ?: "")
                    putString(KEY_TITLE, title)
                }
                Result.Updated(created = true)
            } else {
                val (id, calendar) = existing.first()
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
                values.put(CalendarContract.Events.CALENDAR_ID, calendar)
                resolver.update(uri, values, null, null)
                prefs.edit { putString(KEY_TITLE, title) }
                for ((duplicateId, _) in existing.drop(1)) {
                    resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, duplicateId), null, null)
                }
                Result.Updated(created = false)
            }
        } catch (error: Exception) {
            Result.Failed
        }
    }

    /** First calendar the app may write to; the account picker is out of scope. */
    private fun writableCalendarId(context: Context): Long? {
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL),
            null,
            null,
            "${CalendarContract.Calendars.IS_PRIMARY} DESC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val level = cursor.getInt(1)
                if (level >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) return cursor.getLong(0)
            }
        }
        return null
    }

    fun requestIntent(): Intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, TITLE)
    }

    @Suppress("unused")
    private fun unusedId() = UUID.randomUUID()
}
