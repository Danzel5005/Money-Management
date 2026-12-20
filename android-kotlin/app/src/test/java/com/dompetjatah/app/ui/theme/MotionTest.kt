package com.dompetjatah.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pins the shared motion tokens and the reduce-motion collapse. */
class MotionTest {
    @Test fun tokensMatchTheWebScale() {
        assertEquals(100, Motion.press)
        assertEquals(200, Motion.fast)
        assertEquals(280, Motion.base)
        assertEquals(350, Motion.slow)
        assertEquals(200, Motion.page)
        assertEquals(240, Motion.month)
        assertEquals(300, Motion.sheetIn)
        assertEquals(220, Motion.sheetOut)
    }

    @Test fun reduceMotionCollapsesEveryDuration() {
        assertEquals(0, motionDuration(Motion.sheetIn, true))
        assertEquals(Motion.sheetIn, motionDuration(Motion.sheetIn, false))
    }
}
