package com.dompetjatah.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PagerMathTest {
    private fun settle(start: Int, position: Float, velocity: Float = 0f) =
        PagerMath.settleTarget(start, position, velocity, flingVelocity = 1f, lastIndex = 3)

    @Test fun distanceDecidesASlowRelease() {
        assertEquals(1, settle(1, 1.34f))
        assertEquals(2, settle(1, 1.36f))
        assertEquals(0, settle(1, 0.64f))
    }

    @Test fun aFlingNeedsNoDistance() {
        assertEquals(2, settle(1, 1.05f, 2f))
        assertEquals(0, settle(1, 0.95f, -2f))
    }

    @Test fun flingingBackCancelsTheDrag() = assertEquals(1, settle(1, 1.6f, -2f))

    @Test fun staysInsideTheEnds() {
        assertEquals(0, settle(0, -0.3f, -5f))
        assertEquals(3, settle(3, 3.3f, 5f))
    }

    @Test fun theEndsStretchByAThird() {
        assertEquals(-0.175f, PagerMath.rubberBand(-0.5f, 3), 0.0001f)
        assertEquals(3.35f, PagerMath.rubberBand(4f, 3), 0.0001f)
        assertEquals(1.5f, PagerMath.rubberBand(1.5f, 3), 0f)
    }
}
