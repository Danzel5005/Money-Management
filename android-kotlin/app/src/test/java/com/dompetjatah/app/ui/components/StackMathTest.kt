package com.dompetjatah.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StackMathTest {
    private val stackTop = 500f
    private val stride = 220f
    private val count = 5
    private val pin = 120f
    private val peek = 16f
    private val balanceBottom = 440f
    private val math = StackMath(stackTop, stride, count, pin, peek, balanceBottom)

    private fun contentY(index: Int, scroll: Float) = stackTop + index * stride + math.translation(index, scroll)
    private fun screenY(index: Int, scroll: Float) = contentY(index, scroll) - scroll
    private fun pinnedAt(index: Int) = stackTop + index * stride - pin

    @Test fun nothingMovesBeforeTheFirstCardReachesThePin() {
        for (i in 0 until count) {
            assertEquals(0f, math.translation(i, 0f), 0f)
            assertEquals(1f, math.scale(i, 0f), 0f)
        }
    }

    @Test fun neverCoversTheBalanceCardAtAnyScroll() {
        // Also where the balance card is so close that the strips would reach it.
        for (guard in listOf(balanceBottom, stackTop - 1f, stackTop)) {
            val tight = StackMath(stackTop, stride, count, pin, peek, guard)
            for (scroll in 0..3000) for (i in 0 until count) {
                val y = stackTop + i * stride + tight.translation(i, scroll.toFloat())
                assertTrue("card $i at scroll $scroll is at $y", y >= guard)
            }
        }
    }

    @Test fun coveredCardsLeaveOneStripEachAboveTheFront() {
        val scroll = pinnedAt(3)
        assertEquals(pin, screenY(3, scroll), 0.01f)
        assertEquals(pin - peek, screenY(2, scroll), 0.01f)
        assertEquals(pin - 2 * peek, screenY(1, scroll), 0.01f)
        assertEquals(0.96f, math.scale(2, scroll), 0.001f)
        assertEquals(0.92f, math.scale(1, scroll), 0.001f)
    }

    @Test fun onlyThreeLayersShow() {
        for (scroll in 0..3000 step 7) {
            val settled = (0 until count).count { math.depth(it, scroll.toFloat()) > 0f && math.alpha(it, scroll.toFloat()) == 1f }
            assertTrue(settled <= 2)
        }
        assertEquals(0f, math.alpha(0, pinnedAt(3)), 0f)
    }

    @Test fun releasesAsOnePieceAfterTheLastCard() {
        val last = pinnedAt(count - 1)
        for (i in 0 until count) {
            assertEquals(math.translation(i, last), math.translation(i, last + 900f), 0f)
        }
        assertEquals(0f, math.translation(count - 1, last + 900f), 0f)
    }

    @Test fun movesWithoutJumps() {
        for (i in 0 until count) {
            var before = math.translation(i, 0f)
            for (scroll in 1..3000) {
                val now = math.translation(i, scroll.toFloat())
                assertTrue(kotlin.math.abs(now - before) <= 1.2f)
                before = now
            }
        }
    }
}
