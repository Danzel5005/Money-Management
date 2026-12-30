package com.dompetjatah.app.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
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
    /** One row after another when a list first appears; later rows come with the last of [staggerRows]. */
    const val stagger = 40
    const val staggerRows = 8
    /** A row whose record is gone fades out, then the others close the gap in [base]. */
    const val rowOut = 150
    /** A balance rolling to its new value. */
    const val roll = 350
    /** "Simpan" becoming "Tercatat", until the sheet starts to close. */
    const val morph = 650

    val easeOut = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

    val sheetEasing = FastOutSlowInEasing

    val pageSettle = spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)

    /** For small things only: a switch thumb, a chosen segment, a button let go. */
    val bounce = spring<Float>(dampingRatio = 0.7f, stiffness = 400f)

    /** A wallet card growing into the head of its page: about [slow], and never past its place. */
    val grow = spring<Rect>(dampingRatio = 1f, stiffness = 400f)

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

/** Pressing down is immediate; letting go springs back. */
fun pressSpec(pressed: Boolean, reduce: Boolean): AnimationSpec<Float> = when {
    reduce -> snap()
    pressed -> tween(Motion.press, easing = Motion.easeOut)
    else -> Motion.bounce
}

fun bounceSpec(reduce: Boolean): AnimationSpec<Float> = if (reduce) snap() else Motion.bounce

/** How long row [index] waits when its list first appears. */
fun staggerDelay(index: Int): Int = index.coerceIn(0, Motion.staggerRows - 1) * Motion.stagger
