package com.dompetjatah.app.ui.components

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.floor

/** Months counted from year 0: every month the app can show. */
val ALL_MONTHS = 0..9999 * 12 + 11

/**
 * The month grid behind both the Kalender page and the date picker: a weekday row
 * and one cell per day. A swipe drags the month along, as the four pages do.
 * [month] and [range] count months from year 0; [onMonth] reports a swipe.
 *
 * Kalender keeps the web app's Sunday-first week; the picker starts on Monday.
 */
@Composable
fun MonthGrid(
    month: Int,
    onMonth: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = ALL_MONTHS,
    mondayFirst: Boolean = false,
    rowGap: Dp = 4.dp,
    cell: @Composable (day: Int, key: String, year: Int, month: Int, modifier: Modifier) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val pager = rememberPagerState(month - range.first) { range.last - range.first + 1 }
    val report by rememberUpdatedState(onMonth)
    // Only a finger may report a month; an arrow's own slide passes other months on its way.
    var byFinger by remember { mutableStateOf(false) }
    LaunchedEffect(month) {
        val page = month - range.first
        if (page == pager.currentPage) return@LaunchedEffect
        byFinger = false
        if (reduce) pager.scrollToPage(page)
        else pager.animateScrollToPage(page, animationSpec = tween(Motion.month, easing = Motion.easeOut))
    }
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) byFinger = true }
    }
    LaunchedEffect(pager) {
        snapshotFlow { if (byFinger) pager.currentPage else null }.collect { if (it != null) report(range.first + it) }
    }

    // Months have four to six weeks, so the height follows the swipe too.
    val heights = remember { mutableMapOf<Int, Int>() }
    HorizontalPager(
        state = pager,
        modifier = modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val position = pager.currentPage + pager.currentPageOffsetFraction
            val from = floor(position).toInt()
            val start = heights[from] ?: placeable.height
            val height = lerp(start, heights[from + 1] ?: start, position - from)
            layout(placeable.width, height) { placeable.place(0, 0) }
        },
        // Ready before the first swipe, so dragging never waits for a month to be built.
        beyondViewportPageCount = 1,
        pageSpacing = Spacing.s4,
        verticalAlignment = Alignment.Top,
        flingBehavior = PagerDefaults.flingBehavior(
            state = pager,
            snapAnimationSpec = if (reduce) snap() else Motion.pageSettle,
            snapPositionalThreshold = PagerMath.SETTLE_DISTANCE,
        ),
    ) { page ->
        val year = (range.first + page) / 12
        val shownMonth = (range.first + page) % 12
        val lead = Dates.leadingBlanks(year, shownMonth, mondayFirst)
        val total = lead + Dates.daysInMonth(year, shownMonth)
        Column(
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                heights[page] = placeable.height
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
        ) {
            WeekdayNames(mondayFirst)
            for (start in 0 until total step 7) {
                Row(Modifier.fillMaxWidth()) {
                    for (slot in start until start + 7) {
                        val day = slot - lead + 1
                        if (slot < lead || slot >= total) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            cell(day, Dates.key(year, shownMonth + 1, day), year, shownMonth, Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(rowGap))
            }
        }
    }
}

@Composable
private fun WeekdayNames(mondayFirst: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = Spacing.s1)) {
        val style = AppTheme.typography.foot
        // Three letters are about 2.2 em wide, so large text stops growing where names would touch.
        val size = with(LocalDensity.current) { minOf(style.fontSize.toPx(), maxWidth.toPx() / 7 / 2.4f).toSp() }
        Row {
            for (index in 0 until 7) {
                Text(
                    Dates.DAYS_SHORT[if (mondayFirst) (index + 1) % 7 else index],
                    modifier = Modifier.weight(1f),
                    style = style,
                    fontSize = size,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.text4,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

/**
 * For the parts around the grid: a sideways swipe there changes the month too, left
 * for next. It is claimed only once the finger has clearly gone sideways.
 */
fun Modifier.monthSwipe(onPrev: () -> Unit, onNext: () -> Unit): Modifier = composed {
    val prev by rememberUpdatedState(onPrev)
    val next by rememberUpdatedState(onNext)
    pointerInput(Unit) {
        var delta = 0f
        detectHorizontalDragGestures(
            onDragStart = { delta = 0f },
            onHorizontalDrag = { change, amount ->
                delta += amount
                change.consume()
            },
            onDragEnd = { if (abs(delta) >= 40.dp.toPx()) if (delta < 0) next() else prev() },
        )
    }
}
