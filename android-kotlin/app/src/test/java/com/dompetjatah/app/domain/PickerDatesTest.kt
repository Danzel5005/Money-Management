package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The date and time pickers' arithmetic. The app is 24-hour throughout. */
class PickerDatesTest {
    @Test fun midnightNoonAndLateEveningSurviveARoundTrip() {
        for (time in listOf("00:00", "00:45", "12:00", "12:30", "23:59")) {
            val (hour, minute) = Dates.parseTime(time)!!
            assertEquals(time, Dates.timeKey(hour, minute))
        }
        assertNull(Dates.parseTime("24:00"))
    }

    @Test fun changingOnlyTheMinuteKeepsTheHour() {
        for (hour in 0..23) {
            val start = Dates.timeKey(hour, 0)
            assertEquals(Dates.timeKey(hour, 37), Dates.withMinute(start, 37))
        }
    }

    /** Both wheels turn at once and settle in either order. */
    @Test fun hourAndMinuteTogetherDoNotUndoEachOther() {
        assertEquals("07:45", Dates.withMinute(Dates.withHour("12:00", 7), 45))
        assertEquals("07:45", Dates.withHour(Dates.withMinute("12:00", 45), 7))
        assertEquals("00:05", Dates.withHour(Dates.withMinute("23:10", 5), 0))
    }

    @Test fun mondayFirstGridStartsInTheRightColumn() {
        // 1 December 2026 is a Tuesday, 1 November 2026 a Sunday.
        assertEquals(1, Dates.leadingBlanks(2026, 11, mondayFirst = true))
        assertEquals(6, Dates.leadingBlanks(2026, 10, mondayFirst = true))
        assertEquals(0, Dates.leadingBlanks(2026, 10, mondayFirst = false))
    }

    @Test fun datesClampToTheAllowedRange() {
        assertEquals("2026-12-05", Dates.clampKey("2026-12-01", "2026-12-05", null))
        assertEquals("2026-12-20", Dates.clampKey("2027-01-01", null, "2026-12-20"))
        assertEquals("2026-12-10", Dates.clampKey("2026-12-10", "2026-12-05", "2026-12-20"))
    }
}
