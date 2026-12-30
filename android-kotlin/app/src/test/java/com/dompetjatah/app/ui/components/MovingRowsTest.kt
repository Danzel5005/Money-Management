package com.dompetjatah.app.ui.components

import com.dompetjatah.app.ui.theme.Motion
import org.junit.Assert.assertEquals
import org.junit.Test

class MovingRowsTest {
    private fun rows(ids: String) = ids.map { MovingRow(it, it.toString()) }

    /** The rows after a change, in lower case where they are only fading out. */
    private fun merge(shown: List<MovingRow<Char>>, next: String): String =
        mergeLeaving(shown, next.toList()) { it.toString() }.joinToString("") { if (it.leaving) it.id.lowercase() else it.id }

    @Test fun aRowThatIsGoneFadesWhereItWas() {
        assertEquals("AbC", merge(rows("ABC"), "AC"))
        assertEquals("aBC", merge(rows("ABC"), "BC"))
        assertEquals("ABc", merge(rows("ABC"), "AB"))
    }

    @Test fun neighboursThatGoTogetherKeepTheirOrder() {
        assertEquals("AbcD", merge(rows("ABCD"), "AD"))
        assertEquals("abcD", merge(rows("ABCD"), "D"))
    }

    @Test fun newRowsTakeTheirPlaceAtOnce() {
        assertEquals("NAbC", merge(rows("ABC"), "NAC"))
        assertEquals("CBA", merge(rows("ABC"), "CBA"))
    }

    @Test fun aRowThatComesBackIsNoLongerLeaving() {
        val leaving = mergeLeaving(rows("ABC"), listOf('A', 'C')) { it.toString() }
        assertEquals("ABC", merge(leaving, "ABC"))
        assertEquals("Abc", merge(leaving, "A"))
    }

    @Test fun rowsComeInOneAfterTheOtherAndTheRestWithTheEighth() {
        assertEquals(1f, Intro(done = true).shown(0), 0f)
        assertEquals(0f, Intro(done = false).shown(0), 0f)
        assertEquals(7 * Motion.stagger, com.dompetjatah.app.ui.theme.staggerDelay(400))
    }
}
