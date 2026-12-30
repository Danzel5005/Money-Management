package com.dompetjatah.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.motionDuration
import kotlin.math.abs

/**
 * The month grid behind both the Kalender page and the date picker: a weekday row
 * and one cell per day, sliding sideways when the month changes. [month] is 0-11.
 *
 * Kalender keeps the web app's Sunday-first week; the picker starts on Monday.
 */
@Composable
fun MonthGrid(
    year: Int,
    month: Int,
    modifier: Modifier = Modifier,
    mondayFirst: Boolean = false,
    rowGap: Dp = 4.dp,
    cell: @Composable (day: Int, key: String, year: Int, month: Int, modifier: Modifier) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val slide = with(LocalDensity.current) { 28.dp.roundToPx() }
    Column(modifier.fillMaxWidth()) {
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
        AnimatedContent(
            targetState = year * 12 + month,
            transitionSpec = {
                val offset = if (reduce) 0 else if (targetState > initialState) slide else -slide
                val time = motionDuration(Motion.month, reduce)
                (
                    slideInHorizontally(tween(time, easing = Motion.easeOut)) { offset } +
                        fadeIn(tween(time, easing = Motion.easeOut), initialAlpha = if (reduce) 1f else 0.3f)
                    ).togetherWith(fadeOut(tween(time, easing = Motion.easeOut)))
            },
            label = "month",
        ) { shown ->
            val shownYear = shown / 12
            val shownMonth = shown % 12
            val lead = Dates.leadingBlanks(shownYear, shownMonth, mondayFirst)
            val total = lead + Dates.daysInMonth(shownYear, shownMonth)
            Column {
                for (start in 0 until total step 7) {
                    Row(Modifier.fillMaxWidth()) {
                        for (slot in start until start + 7) {
                            val day = slot - lead + 1
                            if (slot < lead || slot >= total) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                cell(day, Dates.key(shownYear, shownMonth + 1, day), shownYear, shownMonth, Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(rowGap))
                }
            }
        }
    }
}

/**
 * A sideways swipe changes the month, left for next. It is claimed only once the
 * finger has clearly gone sideways, so tapping a day always works.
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
