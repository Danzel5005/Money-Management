package com.dompetjatah.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.compositionLocalOf

/**
 * The single source of timing for the whole app.
 *
 * Values are the web tokens: press 100, fast 200, base 280, slow 350 ms and the
 * same out-curve `cubic-bezier(.22,.61,.36,1)`. `reduceMotion` mirrors
 * `prefers-reduced-motion` and is driven by Android's animator scale.
 */
object Motion {
    const val press = 100
    const val fast = 200
    const val base = 280
    const val slow = 350
    const val page = 260
    const val month = 240
    const val sheetIn = 280
    const val sheetOut = 160

    val easeOut = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

    val sheetSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    val settleSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** True when the system animator scale is 0. */
val LocalReduceMotion = compositionLocalOf { false }

/** Duration that collapses to 0 when reduce motion is on. */
fun motionDuration(ms: Int, reduce: Boolean): Int = if (reduce) 0 else ms

fun tweenOut(ms: Int, delay: Int = 0) =
    tween<Float>(durationMillis = ms, delayMillis = delay, easing = Motion.easeOut)
