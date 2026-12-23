package com.dompetjatah.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The one place glass opacity is decided.
 *
 * [opacityScale] multiplies every tint (top bar, bottom bar, sheets, pickers), so
 * "25% more transparent" is one number. A thin tint alone cannot keep 4.5:1 over
 * any content, so the blurred backdrop is first clamped: never darker than
 * [floorLight] in the light theme, never lighter than [ceilingDark] in the dark.
 */
object GlassTokens {
    const val opacityScale = 0.75f
    const val sheetAlpha = 0.88f

    /**
     * Without blur (API < 31) sharp content shows through the tint, so it stays
     * nearly solid: 0.94 is the lowest value that keeps secondary text at 4.5:1.
     */
    const val fallbackMinAlpha = 0.94f

    val floorLight = Color(0xFFCCCCCC)
    val ceilingDark = Color(0xFF525252)

    /**
     * Liquid glass is clearer than hyperglass: the lens rim and the backdrop
     * clamp carry the legibility, so the tint is a fifth lighter.
     */
    fun liquidAlpha(base: Float): Float = base * opacityScale * 0.8f

    fun tintAlpha(base: Float, blurred: Boolean): Float =
        if (blurred) base * opacityScale else maxOf(base * opacityScale, fallbackMinAlpha)
}

/**
 * Ink for text that sits directly on glass: the two faintest steps move up to
 * `text2`, because 4.5:1 for them would need a tint too opaque to read as glass.
 */
fun AppColors.onGlass(): AppColors = copy(text3 = text2, text4 = text2, muted = text2)
