package com.dompetjatah.app

import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.date
import com.dompetjatah.app.native.RecordReminder
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderTextTest {

    private fun text(json: String, sameDay: Boolean = true) =
        DailyAlarmReceiver.content(JSONArray(json), sameDay).let { listOf(it.title, it.summary, it.details) }

    @Test
    fun `the words follow the worst wallet and the numbers match the app`() {
        val good = """{"name":"GoPay","balance":900000,"dailyAllowance":12000,"spentToday":0}"""
        assertEquals(
            listOf("Dompetmu masih senyum", "Sisa jatah Rp52.000", "BCA Rp40.000 · GoPay Rp12.000"),
            text("""[{"name":"BCA","balance":900000,"dailyAllowance":30000,"extra":20000,"spentToday":10000},$good]"""),
        )
        val over = """[{"name":"BCA","balance":900000,"dailyAllowance":50000,"spentToday":65000}]"""
        assertEquals(listOf("Dompetmu minta istirahat", "Keluar jatah Rp15.000 hari ini", "BCA lewat Rp15.000"), text(over))
        // The next morning nothing is spent yet.
        assertEquals(listOf("Dompetmu masih senyum", "Sisa jatah Rp50.000", "BCA Rp50.000"), text(over, sameDay = false))
        assertEquals("BCA Rp5.000 (Habis)", text("""[{"name":"BCA","balance":5000,"dailyAllowance":50000}]""")[2])
        assertEquals("Belum ada dompet", text("[]")[1])
    }

    @Test
    fun `the record reminder comes once in each half of the day and does not move`() {
        var now = Dates.startOfDay(date(2026, 12, 26))
        repeat(60) { index ->
            val next = RecordReminder.nextAt(now)
            assertEquals(next.timeInMillis, RecordReminder.nextAt((next.clone() as Calendar).apply { add(Calendar.SECOND, -1) }).timeInMillis)
            val minute = next.get(Calendar.HOUR_OF_DAY) * 60 + next.get(Calendar.MINUTE)
            assertTrue(minute in if (index % 2 == 0) 600..929 else 930..1259)
            now = next
        }
    }
}
