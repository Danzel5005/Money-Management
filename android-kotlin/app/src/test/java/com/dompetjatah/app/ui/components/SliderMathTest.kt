package com.dompetjatah.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SliderMathTest {
    @Test
    fun `the middle card is full size and solid`() {
        assertEquals(1f, SliderMath.scale(0f), 0f)
        assertEquals(1f, SliderMath.alpha(0f), 0f)
        assertEquals(0.5f, SliderMath.originX(0f), 0f)
    }

    @Test
    fun `neighbours on both sides look the same, and so do cards further away`() {
        for (distance in listOf(-3f, -1f, 1f, 3f)) {
            assertEquals(SliderMath.SIDE_SCALE, SliderMath.scale(distance), 1e-6f)
            assertEquals(SliderMath.SIDE_ALPHA, SliderMath.alpha(distance), 1e-6f)
        }
    }

    @Test
    fun `a card shrinks steadily while it slides away`() {
        val steps = (0..10).map { SliderMath.scale(it / 10f) }
        assertTrue(steps.zipWithNext().all { (near, far) -> far < near })
        assertEquals((1f + SliderMath.SIDE_SCALE) / 2f, SliderMath.scale(0.5f), 1e-6f)
    }

    @Test
    fun `a side card shrinks towards the middle card`() {
        assertEquals(0f, SliderMath.originX(1f), 0f)
        assertEquals(1f, SliderMath.originX(-1f), 0f)
        assertEquals(0f, SliderMath.originX(2f), 0f)
        assertEquals(1f, SliderMath.originX(-2f), 0f)
    }
}
