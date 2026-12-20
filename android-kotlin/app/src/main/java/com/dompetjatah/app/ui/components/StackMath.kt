package com.dompetjatah.app.ui.components

/**
 * Pure geometry of the wallet scroll stack. Every value is in pixels; `top` is a
 * position inside the scrolling content, so it does not change while scrolling.
 *
 * A card in flow scrolls with the page. When it reaches [pin] it stays there and
 * the next card slides over it, pushing it one [peek] UP per layer so its name
 * strip stays readable above the card in front. Once the last card reaches the pin
 * the whole stack is released and scrolls away as one piece.
 */
class StackMath(
    private val stackTop: Float,
    private val stride: Float,
    private val count: Int,
    /** Screen line where the front card rests. */
    private val pin: Float,
    private val peek: Float,
    /** Bottom edge, in content, of the balance card the stack must never cover. */
    private val guardBottom: Float = Float.NEGATIVE_INFINITY,
) {
    private fun top(index: Int) = stackTop + index * stride

    /** Scroll at which the card reaches the pin. */
    private fun pinScroll(index: Int) = top(index) - pin

    /** Layers lying on top of the card: 0 in flow or in front, 1.5 = second card halfway in. */
    fun depth(index: Int, scroll: Float): Float {
        val s = minOf(scroll, pinScroll(count - 1))
        return ((s - pinScroll(index)) / stride).coerceIn(0f, (count - 1 - index).toFloat())
    }

    /** Extra translation on top of the card's natural place. */
    fun translation(index: Int, scroll: Float): Float {
        val s = minOf(scroll, pinScroll(count - 1))
        val stick = (s - pinScroll(index)).coerceAtLeast(0f)
        val shifted = stick - peek * depth(index, scroll).coerceAtMost(MAX_BEHIND)
        return maxOf(shifted, guardBottom - top(index))
    }

    fun scale(index: Int, scroll: Float): Float =
        1f - SCALE_STEP * depth(index, scroll).coerceAtMost(MAX_BEHIND)

    fun dim(index: Int, scroll: Float): Float =
        DIM_STEP * depth(index, scroll).coerceAtMost(MAX_BEHIND)

    /** Two layers stay behind the front card; the one after that fades out. */
    fun alpha(index: Int, scroll: Float): Float =
        (1f + MAX_BEHIND - depth(index, scroll)).coerceIn(0f, 1f)

    companion object {
        const val MAX_BEHIND = 2f
        const val SCALE_STEP = 0.04f
        const val DIM_STEP = 0.1f
    }
}
