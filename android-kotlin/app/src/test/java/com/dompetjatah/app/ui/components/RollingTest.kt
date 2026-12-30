package com.dompetjatah.app.ui.components

import com.dompetjatah.app.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollingTest {
    private fun cells(from: Long, to: Long) = rollCells(Money.rupiah(from), Money.rupiah(to))

    /** What each rolling cell shows: before to after, "_" where there is no digit. */
    private fun rolls(from: Long, to: Long): List<String> {
        val old = Money.rupiah(from)
        val new = Money.rupiah(to)
        return cells(from, to).filter { it.rolls }.map { "${it.old?.let(old::get) ?: '_'}${it.new?.let(new::get) ?: '_'}" }
    }

    /** Every character of both amounts has exactly one cell, in reading order. */
    private fun assertComplete(from: Long, to: Long) {
        assertEquals(Money.rupiah(from).indices.toList(), cells(from, to).mapNotNull { it.old })
        assertEquals(Money.rupiah(to).indices.toList(), cells(from, to).mapNotNull { it.new })
    }

    @Test fun growingByOneDigitRollsOnlyWhatChanged() {
        assertEquals(listOf("_1", "90", "90"), rolls(99_000, 100_000))
        assertComplete(99_000, 100_000)
    }

    @Test fun shrinkingByOneDigitIsTheReverse() {
        assertEquals(listOf("1_", "09", "09"), rolls(100_000, 99_000))
        assertComplete(100_000, 99_000)
    }

    @Test fun toZeroKeepsTheLastDigit() {
        assertEquals(listOf("2_", "5_", "0_", "0_"), rolls(25_000, 0))
        assertComplete(25_000, 0)
    }

    @Test fun theMinusComesWithoutRolling() {
        val made = cells(5_000, -5_000)
        assertTrue(made.none { it.rolls })
        assertEquals(RollCell(null, 0, false), made.first())
        assertComplete(5_000, -5_000)
        assertEquals(listOf("53"), rolls(-5_000, -3_000))
    }

    @Test fun theSameAmountStandsStill() {
        assertFalse(cells(1_250_000, 1_250_000).any { it.rolls || it.old != it.new })
    }

    @Test fun rpAndDotsNeverRoll() {
        for ((from, to) in listOf(0L to 1_234_567L, 999L to 1_000L, 1_000_000L to -7L)) {
            assertComplete(from, to)
            val old = Money.rupiah(from)
            val new = Money.rupiah(to)
            cells(from, to).filter { it.rolls }.forEach { cell ->
                assertTrue(listOfNotNull(cell.old?.let(old::get), cell.new?.let(new::get)).all(Char::isDigit))
            }
        }
    }
}
