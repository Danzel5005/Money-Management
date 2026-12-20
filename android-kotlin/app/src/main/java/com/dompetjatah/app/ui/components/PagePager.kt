package com.dompetjatah.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Slower than this (dp/s) a release is judged by distance, not as a fling. */
private val FLING_VELOCITY = 400.dp

/**
 * Where the pages are. Only placement reads [position] and the jump progress, so
 * neither a drag nor a transition recomposes a page.
 */
@Stable
class PagePagerState(initial: Int, private val lastIndex: Int) {
    /** Finger-driven position in pages; 1.5 is halfway between pages 1 and 2. */
    var position by mutableFloatStateOf(initial.toFloat())
        private set

    /** The page the pager is on or heading to. */
    var target by mutableIntStateOf(initial)
        private set

    private data class Jump(val from: Int, val to: Int)

    private var jump by mutableStateOf<Jump?>(null)
    private var jumpProgress by mutableFloatStateOf(0f)
    private var job: Job? = null
    private var raw = 0f
    private var dragStart = initial

    val jumping: Boolean get() = jump != null

    /** Horizontal place of a page in page widths; 0 is on screen. */
    fun offset(page: Int): Float {
        val running = jump ?: return page - position
        val direction = if (running.to > running.from) 1f else -1f
        return when (page) {
            running.to -> direction * (1f - jumpProgress)
            running.from -> -direction * PagerMath.PARALLAX * jumpProgress
            else -> 2f
        }
    }

    /** The incoming page slides over the outgoing one. */
    fun zIndex(page: Int): Float = if (jump?.to == page) 1f else 0f

    fun beginDrag() {
        job?.cancel()
        dragStart = target
        raw = position
    }

    /** [pages] is the finger movement in page widths, positive to the left. */
    fun dragBy(pages: Float) {
        raw += pages
        position = PagerMath.rubberBand(raw, lastIndex)
    }

    /** Settles on the page the release chose and returns it. */
    fun endDrag(scope: CoroutineScope, velocity: Float, flingVelocity: Float, reduce: Boolean): Int {
        val page = PagerMath.settleTarget(dragStart, position, velocity, flingVelocity, lastIndex)
        target = page
        job = scope.launch {
            if (reduce) {
                position = page.toFloat()
            } else {
                animate(position, page.toFloat(), velocity, Motion.pageSettle) { value, _ -> position = value }
            }
        }
        return page
    }

    /** A tapped tab or a deep link: one transition, also when pages lie between. */
    fun goTo(scope: CoroutineScope, page: Int, reduce: Boolean) {
        if (page == target) return
        job?.cancel()
        val from = if (jump != null) target else position.roundToInt().coerceIn(0, lastIndex)
        target = page
        if (reduce || from == page) {
            jump = null
            position = page.toFloat()
            return
        }
        jumpProgress = 0f
        jump = Jump(from, page)
        job = scope.launch {
            try {
                animate(0f, 1f, animationSpec = tween(Motion.page, easing = Motion.easeOut)) { value, _ ->
                    jumpProgress = value
                }
            } finally {
                // A newer jump owns the state by now; only the finished one clears it.
                if (target == page) {
                    position = page.toFloat()
                    jump = null
                }
            }
        }
    }
}

/**
 * The page pager: neighbours are composed ahead of time and follow the finger 1:1,
 * like photos in a gallery.
 *
 * Anything inside a page that scrolls sideways (chart, chips, the calendar card)
 * sees the touch first and keeps it. Touches that start within [edgeGuard] of a
 * screen edge belong to the system back gesture.
 */
@Composable
fun PagePager(
    current: Int,
    count: Int,
    onSettle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    edgeGuardStart: Dp = 24.dp,
    edgeGuardEnd: Dp = 24.dp,
    page: @Composable (Int) -> Unit,
) {
    val state = remember { PagePagerState(current, count - 1) }
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val settle by rememberUpdatedState(onSettle)

    // Taps, back and deep links change `current`; a swipe already moved the target.
    LaunchedEffect(current) { state.goTo(scope, current, reduce) }

    // The first frame only pays for the visible page; the rest follow one by one
    // and then stay composed, so no swipe ever waits for a page to be built.
    val first = remember { current }
    var warmed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (warmed < count - 1) {
            repeat(2) { withFrameNanos { } }
            warmed += 1
        }
    }

    Box(
        modifier
            .clipToBounds()
            .pointerInput(count, reduce, edgeGuardStart, edgeGuardEnd) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val x = down.position.x
                    if (x < edgeGuardStart.toPx() || x > size.width - edgeGuardEnd.toPx()) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val tracker = VelocityTracker().apply { addPointerInputChange(down) }
                    var dx = 0f
                    var dy = 0f
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change: PointerInputChange? = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        tracker.addPointerInputChange(change)
                        val delta = change.positionChange()
                        if (!dragging) {
                            // Consumed: a child (vertical scroll, chips, calendar) owns it.
                            if (change.isConsumed || state.jumping) return@awaitEachGesture
                            dx += delta.x
                            dy += delta.y
                            if (abs(dy) > slop && abs(dy) >= abs(dx)) return@awaitEachGesture
                            if (abs(dx) <= slop || abs(dx) <= abs(dy)) continue
                            dragging = true
                            state.beginDrag()
                            change.consume()
                            continue
                        }
                        change.consume()
                        state.dragBy(-delta.x / size.width)
                    }
                    if (dragging) {
                        val velocity = -tracker.calculateVelocity().x / size.width
                        settle(state.endDrag(scope, velocity, FLING_VELOCITY.toPx() / size.width, reduce))
                    }
                }
            },
    ) {
        for (index in 0 until count) {
            if (abs(index - first) > warmed && index != state.target) continue
            key(index) {
                Box(
                    Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            placeable.placeWithLayer(0, 0, state.zIndex(index)) {
                                translationX = state.offset(index) * size.width
                            }
                        }
                    },
                ) { page(index) }
            }
        }
    }
}
