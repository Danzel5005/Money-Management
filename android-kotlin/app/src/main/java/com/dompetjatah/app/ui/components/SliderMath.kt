package com.dompetjatah.app.ui.components

import kotlin.math.abs

/**
 * How a card in the wallet slider looks for its place in it. [distance] is in
 * cards: 0 is the one in the middle, -1 the one on its left, 1 on its right.
 */
object SliderMath {
    const val SIDE_SCALE = 0.92f
    const val SIDE_ALPHA = 0.6f

    /** More wallets than this and a row of dots stops being readable. */
    const val MAX_DOTS = 8

    fun scale(distance: Float): Float = mix(SIDE_SCALE, distance)

    fun alpha(distance: Float): Float = mix(SIDE_ALPHA, distance)

    /** A side card shrinks towards the middle one, so the gap between them stays the same. */
    fun originX(distance: Float): Float = when {
        distance >= 1f -> 0f
        distance <= -1f -> 1f
        else -> 0.5f - distance / 2f
    }

    private fun mix(side: Float, distance: Float): Float = 1f - (1f - side) * abs(distance).coerceAtMost(1f)
}
