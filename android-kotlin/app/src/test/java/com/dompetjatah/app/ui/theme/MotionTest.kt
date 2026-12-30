package com.dompetjatah.app.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun livelierTokens() {
        assertEquals(40, Motion.stagger)
        assertEquals(8, Motion.staggerRows)
        assertEquals(150, Motion.rowOut)
        assertEquals(350, Motion.roll)
        assertEquals(650, Motion.morph)
        assertEquals(0.7f, Motion.bounce.dampingRatio)
        assertEquals(400f, Motion.bounce.stiffness)
    }

    @Test fun aGrowingCardNeverPassesItsPlace() {
        assertEquals(1f, Motion.grow.dampingRatio)
        assertEquals(400f, Motion.grow.stiffness)
    }

    @Test fun onlyLettingGoBounces() {
        assertEquals(Motion.press, (pressSpec(pressed = true, reduce = false) as TweenSpec).durationMillis)
        assertEquals(Motion.bounce, pressSpec(pressed = false, reduce = false))
        assertTrue(pressSpec(pressed = false, reduce = true) is SnapSpec)
        assertTrue(bounceSpec(reduce = true) is SnapSpec)
    }

    @Test fun laterRowsComeWithTheEighth() {
        assertEquals(listOf(0, 40, 280, 280, 280), listOf(0, 1, 7, 8, 200).map(::staggerDelay))
    }
}
