package com.dompetjatah.app.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext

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
    /** Tapping a tab; swiping follows the finger and settles on [pageSettle]. */
    const val page = 200
    const val month = 240
    const val sheetIn = 300
    const val sheetOut = 220
    /** What every sheet does instead of sliding when reduce motion is on. */
    const val reducedFade = 100

    val easeOut = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

    val sheetEasing = FastOutSlowInEasing

    val pageSettle = spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)

    val sheetSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
}

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    var reduce by remember { mutableStateOf(animatorDurationScale(context) == 0f) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduce = animatorDurationScale(context) == 0f
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduce
}

private fun animatorDurationScale(context: Context): Float =
    runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)

/** True when the system animator scale is 0. */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Runs the reduce-motion fade at real speed: with the system animator scale at 0
 * Compose would otherwise finish every animation in a single frame.
 */
object UnscaledMotion : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

/** Duration that collapses to 0 when reduce motion is on. */
fun motionDuration(ms: Int, reduce: Boolean): Int = if (reduce) 0 else ms
