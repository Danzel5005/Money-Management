package com.dompetjatah.app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

/** True while a finger is on a list inside a sheet, so the sheet must not follow it. */
class DragHold {
    var held = false
}

/** Set by the sheet; null on a page, where nothing can be dragged away. */
val LocalDragHold = compositionLocalOf<DragHold?> { null }

/** Whatever the list could not use stops here instead of moving the page behind it. */
private val StopLeftovers = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/**
 * For a list that scrolls inside something that scrolls too (dropdown menus, time
 * wheels): the page or sheet behind it stays put, also at the list's first and last
 * row and when the list is too short to scroll. Goes before the list's own scroll
 * modifier.
 */
@Composable
fun Modifier.keepsVerticalScroll(): Modifier {
    val hold = LocalDragHold.current
    return this
        .pointerInput(hold) {
            if (hold == null) return@pointerInput
            // The sheet looks at a drag before its content does, so it is told on touch down.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                hold.held = true
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    hold.held = false
                }
            }
        }
        .pointerInput(Unit) { keepDrags { moved -> abs(moved.y) > abs(moved.x) } }
        .nestedScroll(StopLeftovers)
}

/**
 * For a slider inside the page pager: a sideways swipe that starts here never turns
 * the page, not even at the first or last card. Goes around the slider.
 */
fun Modifier.keepsSidewaysSwipe(): Modifier =
    pointerInput(Unit) { keepDrags { moved -> abs(moved.x) > abs(moved.y) } }

/**
 * When the screen stalls (mostly right after launch), a whole swipe can arrive as
 * one touch down and one touch up far away. Buttons take that for a tap, so an up
 * that jumped is dropped before they see it. Goes around a page.
 */
fun Modifier.ignoresJumpedTaps(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val next = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        if (next != null && !next.pressed) {
            val jump = (next.position - down.position).getDistance()
            if (jump > viewConfiguration.touchSlop) next.consume()
        }
    }
}

/** Consumes drags in the direction [owns] after the content has had them, before any parent does. */
private suspend fun PointerInputScope.keepDrags(owns: (Offset) -> Boolean) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var kept = false
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        val moved = change.position - down.position
        if (!kept && maxOf(abs(moved.x), abs(moved.y)) > viewConfiguration.touchSlop) {
            if (!owns(moved)) break
            kept = true
        }
        if (kept) change.consume()
    }
}
