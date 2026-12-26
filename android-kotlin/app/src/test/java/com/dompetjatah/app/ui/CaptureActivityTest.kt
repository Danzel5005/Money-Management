package com.dompetjatah.app.ui

import com.dompetjatah.app.autocapture.CaptureReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Calendar

class CaptureActivityTest {

    private fun at(day: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute)
    }.timeInMillis

    private fun row(reason: String, postedAt: Long = 0) = CaptureActivityRow(1, "DANA", postedAt, reason)

    @Test
    fun everyReasonHasItsOwnWording() {
        val labels = CaptureReason.entries.filter { it != CaptureReason.ERROR && it != CaptureReason.UNRELATED }.map { row(it.name).outcome }
        assertEquals(labels.size, labels.toSet().size)
        assertFalse("a reason fell through to the error label", "Gagal dibaca" in labels)
        assertEquals("Dilewati: tidak ada nominal", row("NO_AMOUNT").outcome)
        assertEquals("Gagal dibaca", row("ERROR").outcome)
    }

    @Test
    fun timeNamesTheDay() {
        val now = at(24, 15, 0)
        assertEquals("Hari ini 14.05", row("OTP", at(24, 14, 5)).timeLabel(now))
        assertEquals("Kemarin 23.59", row("OTP", at(23, 23, 59)).timeLabel(now))
        assertEquals("3 Des 2026 09.30", row("OTP", at(3, 9, 30)).timeLabel(now))
    }
}
