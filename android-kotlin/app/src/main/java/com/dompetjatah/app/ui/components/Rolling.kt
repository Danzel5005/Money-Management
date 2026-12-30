package com.dompetjatah.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import kotlinx.coroutines.flow.first

/**
 * True while a sheet or the lock is over the page. A changed amount waits for it, so the
 * roll is seen. The state object itself never changes: a page that provides it is not redrawn.
 */
val LocalCovered = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/** Goes up when all data is replaced at once, as by a backup: new amounts then show directly. */
val LocalDataEpoch = compositionLocalOf { 0 }

/** One character of an amount: its place before and after. Null where it has none. */
data class RollCell(val old: Int?, val new: Int?, val rolls: Boolean)

/**
 * Pairs the characters of two amounts from the right, so 99.000 to 100.000 keeps its last
 * digits. "Rp" and the minus are paired apart: they move aside but never roll.
 */
fun rollCells(old: String, new: String): List<RollCell> {
    val oldStart = old.indexOfFirst { it.isDigit() }.coerceAtLeast(0)
    val newStart = new.indexOfFirst { it.isDigit() }.coerceAtLeast(0)
    fun pair(oldRange: IntRange, newRange: IntRange) =
        (maxOf(oldRange.count(), newRange.count()) - 1 downTo 0).map { fromRight ->
            val before = (oldRange.last - fromRight).takeIf { it in oldRange }
            val after = (newRange.last - fromRight).takeIf { it in newRange }
            val a = before?.let(old::get)
            val b = after?.let(new::get)
            RollCell(before, after, rolls = a != b && (a ?: b)!!.isDigit())
        }
    return pair(0 until oldStart, 0 until newStart) + pair(oldStart..old.lastIndex, newStart..new.lastIndex)
}

/** One change of an amount. [started] is false for as long as nobody has seen it move. */
private class Roll(val from: Long, val to: Long) {
    var started = false
    var progress by mutableFloatStateOf(if (from == to) 1f else 0f)
}

private class LastRoll(var roll: Roll? = null)

/**
 * An amount whose changed digits roll to the new value: up when it grew, down when it
 * shrank. The first value shows directly, and readers of the screen only get the new one.
 */
@Composable
fun RollingAmount(
    amount: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    maxLines: Int = 1,
) {
    val reduce = LocalReduceMotion.current
    val covered = LocalCovered.current
    val epoch = LocalDataEpoch.current
    val measurer = rememberTextMeasurer()
    val figures = style.copy(fontFeatureSettings = "tnum")
    val last = remember(epoch) { LastRoll() }
    val roll = remember(amount, epoch, reduce) {
        val before = last.roll
        val from = if (before == null || reduce) amount else if (before.started) before.to else before.from
        Roll(from, amount).also { last.roll = it }
    }
    LaunchedEffect(roll, covered) {
        if (roll.from == roll.to) {
            roll.started = true
            return@LaunchedEffect
        }
        snapshotFlow { covered.value }.first { !it }
        roll.started = true
        animate(0f, 1f, animationSpec = tween(Motion.roll, easing = Motion.sheetEasing)) { value, _ -> roll.progress = value }
    }
    Text(
        text = Money.rupiah(amount),
        modifier = modifier.drawWithContent {
            val progress = roll.progress
            if (progress >= 1f) return@drawWithContent drawContent()
            val old = measurer.measure(Money.rupiah(roll.from), figures, softWrap = false, maxLines = 1)
            val new = measurer.measure(Money.rupiah(roll.to), figures, softWrap = false, maxLines = 1)
            // Shortened or wrapped text has no fixed place for each digit.
            if (new.size.width > size.width || (!alignEnd && old.size.width > size.width)) return@drawWithContent drawContent()
            drawRoll(old, new, color, progress, up = roll.to > roll.from, alignEnd)
        },
        style = figures,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun DrawScope.drawRoll(old: TextLayoutResult, new: TextLayoutResult, color: Color, progress: Float, up: Boolean, alignEnd: Boolean) {
    val oldText = old.layoutInput.text.text
    val newText = new.layoutInput.text.text
    val height = new.size.height.toFloat()
    val oldLeft = if (alignEnd) size.width - old.size.width else 0f
    val newLeft = if (alignEnd) size.width - new.size.width else 0f
    val prefixEnd = minOf(
        oldLeft + old.getBoundingBox(oldText.indexOfFirst { it.isDigit() }).left,
        newLeft + new.getBoundingBox(newText.indexOfFirst { it.isDigit() }).left,
    )

    fun glyph(layout: TextLayoutResult, index: Int, x: Float, y: Float, alpha: Float) {
        val box = layout.getBoundingBox(index)
        clipRect(x, 0f, x + box.width, height) {
            translate(x - box.left, y) { drawText(layout, color = color, alpha = alpha) }
        }
    }

    for (cell in rollCells(oldText, newText)) {
        val oldX = cell.old?.let { oldLeft + old.getBoundingBox(it).left }
        val newX = cell.new?.let { newLeft + new.getBoundingBox(it).left }
        // A digit that comes or goes keeps its distance to the right end, up to "Rp".
        val shift = (newLeft + new.size.width) - (oldLeft + old.size.width)
        val start = oldX ?: (newX!! - shift).coerceAtLeast(prefixEnd)
        val end = newX ?: (oldX!! + shift).coerceAtLeast(prefixEnd)
        val x = lerp(start, end, progress)
        if (cell.rolls) {
            val way = if (up) 1f else -1f
            cell.old?.let { glyph(old, it, x, -way * height * progress, 1f) }
            cell.new?.let { glyph(new, it, x, way * height * (1f - progress), 1f) }
        } else if (cell.new != null) {
            glyph(new, cell.new, x, 0f, if (cell.old == null) progress else 1f)
        } else {
            glyph(old, cell.old!!, x, 0f, 1f - progress)
        }
    }
}
