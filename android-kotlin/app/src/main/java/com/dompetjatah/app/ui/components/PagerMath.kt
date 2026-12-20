package com.dompetjatah.app.ui.components

import kotlin.math.abs

/** Pure rules of the page pager: positions are in pages, so 1.5 is halfway to page 2. */
object PagerMath {
    const val SETTLE_DISTANCE = 0.35f
    const val RUBBER_BAND = 0.35f
    const val PARALLAX = 0.3f

    /** Past the first or last page the finger only drags a third of the way. */
    fun rubberBand(raw: Float, lastIndex: Int): Float = when {
        raw < 0f -> raw * RUBBER_BAND
        raw > lastIndex -> lastIndex + (raw - lastIndex) * RUBBER_BAND
        else -> raw
    }

    /**
     * Where a release lands. [velocity] is in pages per second, positive towards
     * the next page. A fling wins over distance, also when it goes back; a drag
     * never moves more than one page.
     */
    fun settleTarget(start: Int, position: Float, velocity: Float, flingVelocity: Float, lastIndex: Int): Int {
        val moved = position - start
        val target = when {
            abs(velocity) >= flingVelocity && velocity * moved > 0f -> start + if (velocity > 0f) 1 else -1
            abs(velocity) >= flingVelocity -> start
            abs(moved) > SETTLE_DISTANCE -> start + if (moved > 0f) 1 else -1
            else -> start
        }
        return target.coerceIn(0, lastIndex)
    }
}
