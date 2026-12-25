package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComparisonTest {

    @Test
    fun `the same number of days are compared`() {
        val today = date(2026, 12, 26)
        assertEquals("2026-12-13" to "2026-12-19", comparisonRange("week", today))
        assertEquals("2026-11-01" to "2026-11-26", comparisonRange("month", today))
        assertEquals("2025-01-01" to "2025-12-26", comparisonRange("year", today))
    }

    @Test
    fun `a day that does not exist becomes the last of its month`() {
        assertEquals("2026-02-01" to "2026-02-28", comparisonRange("month", date(2026, 3, 31)))
        assertEquals("2025-12-01" to "2025-12-15", comparisonRange("month", date(2026, 1, 15)))
        assertEquals("2027-01-01" to "2027-02-28", comparisonRange("year", date(2028, 2, 29)))
    }

    @Test
    fun `the words say which way it went`() {
        assertEquals("Naik Rp120.000 (15%)", comparisonText(920_000, 800_000))
        assertEquals("Turun Rp800.000 (100%)", comparisonText(0, 800_000))
        assertEquals("Sama seperti sebelumnya", comparisonText(5, 5))
        assertEquals("Belum ada data pembanding", comparisonText(5, 0))
    }
}
