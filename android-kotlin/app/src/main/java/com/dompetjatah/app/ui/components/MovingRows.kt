@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.dompetjatah.app.ui.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.staggerDelay
import kotlinx.coroutines.flow.first

/** A row of a list that moves. [leaving] ones are gone from the data and only fade out. */
data class MovingRow<T>(val item: T, val id: String, val leaving: Boolean = false)

/** The [next] rows, with those that just went still in the place they had. */
fun <T> mergeLeaving(shown: List<MovingRow<T>>, next: List<T>, id: (T) -> String): List<MovingRow<T>> {
    val result = next.mapTo(ArrayList()) { MovingRow(it, id(it)) }
    val stays = result.mapTo(HashSet()) { it.id }
    var before: String? = null
    for (row in shown) {
        if (row.id !in stays) {
            val at = if (before == null) 0 else result.indexOfFirst { it.id == before } + 1
            result.add(at, row.copy(leaving = true))
        }
        before = row.id
    }
    return result
}

/** Above this a list changes with one fade: moving every row costs more than it explains. */
private const val MOST_MOVING = 60

private class RowsState<T> {
    var rows by mutableStateOf(emptyList<MovingRow<T>>())
    /** Rows there from the start, or part of a whole new list, do not fade in one by one. */
    var settled = emptySet<String>()
    var moving = false
    /** Goes up when the list is replaced as a whole. */
    var swaps = 0

    fun show(next: List<T>, id: (T) -> String, reduce: Boolean) {
        val before = rows.filter { !it.leaving }.map { it.id }
        val now = next.map(id)
        moving = !reduce && now.size <= MOST_MOVING && before.size <= MOST_MOVING
        val same = before.toSet().let { old -> now.any { it in old } }
        if (moving && same) {
            rows = mergeLeaving(rows, next, id)
            return
        }
        settled = now.toSet()
        rows = next.map { MovingRow(it, id(it)) }
        // Loading more only adds at the end, which needs no fade.
        if (before.isNotEmpty() && !reduce && now.take(before.size) != before) swaps += 1
    }
}

/**
 * A column whose rows slide to their new place when the data changes. A row that is
 * gone fades out first, then the others close the gap. Not for lists of [MOST_MOVING]
 * rows or more, and without any movement when animations are off.
 */
@Composable
fun <T> MovingRows(items: List<T>, id: (T) -> String, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val reduce = LocalReduceMotion.current
    val state = remember { RowsState<T>() }
    remember(items, reduce) { state.show(items, id, reduce) }
    val rows = state.rows
    val fade = remember(state.swaps) { Animatable(if (state.swaps == 0) 1f else 0f) }
    LaunchedEffect(fade) { fade.animateTo(1f, tween(Motion.fast, easing = Motion.easeOut)) }
    val faded = modifier.fillMaxWidth().graphicsLayer { alpha = fade.value }
    if (!state.moving) {
        Column(faded) { for (row in rows) key(row.id) { content(row.item) } }
        return
    }
    LookaheadScope {
        val move = remember {
            // A new width is a turned screen, not a change of the list.
            BoundsTransform { from, to -> if (from.width != to.width) snap() else tween(Motion.base, easing = Motion.easeOut) }
        }
        Column(faded) {
            for (row in rows) key(row.id) {
                // Kept at its full height until it is gone, so nothing slides over it.
                val shown = remember { Animatable(if (row.id in state.settled) 1f else 0f) }
                LaunchedEffect(row.leaving) {
                    // A new row waits until the others have mostly moved out of its place.
                    if (row.leaving) shown.animateTo(0f, tween(Motion.rowOut, easing = Motion.easeOut))
                    else shown.animateTo(1f, tween(Motion.base, delayMillis = Motion.press, easing = Motion.easeOut))
                    if (row.leaving) state.rows = state.rows.filterNot { it.leaving && it.id == row.id }
                }
                Box(
                    Modifier
                        .animateBounds(this@LookaheadScope, boundsTransform = move)
                        .graphicsLayer { alpha = shown.value }
                        .then(if (row.leaving) Modifier.inert() else Modifier),
                ) { content(row.item) }
            }
        }
    }
}

/** Not there any more for a finger or a screen reader. */
private fun Modifier.inert() = clearAndSetSemantics { }.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** How far a list has come in, one row after the other. One clock drives all its rows. */
@Stable
class Intro(done: Boolean) {
    private var clock by mutableFloatStateOf(if (done) Float.MAX_VALUE else 0f)

    internal fun shown(index: Int): Float =
        Motion.easeOut.transform(((clock - staggerDelay(index)) / Motion.base).coerceIn(0f, 1f))

    internal suspend fun play() {
        val length = staggerDelay(Int.MAX_VALUE) + Motion.base
        animate(0f, length.toFloat(), animationSpec = tween(length, easing = LinearEasing)) { value, _ -> clock = value }
        clock = Float.MAX_VALUE
    }
}

/** Plays once for [key], also after the screen is turned. [play] false shows the rows at once. */
@Composable
fun rememberIntro(key: Any?, play: Boolean = true, whenUncovered: Boolean = false): Intro {
    val reduce = LocalReduceMotion.current
    val covered = LocalCovered.current
    var played by rememberSaveable(key) { mutableStateOf(!play) }
    val intro = remember(key) { Intro(done = played || reduce) }
    LaunchedEffect(intro) {
        if (played || reduce) return@LaunchedEffect
        if (whenUncovered) snapshotFlow { covered.value }.first { !it }
        played = true
        intro.play()
    }
    return intro
}

/** Row [index] of a list that comes in with [intro]. */
fun Modifier.comesIn(intro: Intro?, index: Int): Modifier = if (intro == null) this else graphicsLayer {
    val shown = intro.shown(index)
    alpha = shown
    translationY = (1f - shown) * 12.dp.toPx()
}

/** A day heading or a record, in the order they are read. */
private sealed class DatedRow {
    /** [type] says what [total] is of, also while the day fades out of a list that shows another type. */
    data class Day(val date: String, val first: Boolean, val total: Long, val type: String) : DatedRow()
    data class Record(val entry: Entry, val first: Boolean) : DatedRow()

    val id: String get() = when (this) {
        is Day -> "day $date"
        is Record -> entry.id
    }
}

/**
 * Records under a heading per day, newest first. [all] also counts what is not loaded
 * yet, so a day shows its whole total; only a list of one [type] has day totals.
 */
@Composable
fun DatedEntries(
    shown: List<Entry>,
    all: List<Entry>,
    type: String,
    wallets: List<Wallet>,
    onEdit: (String) -> Unit,
    intro: Intro? = null,
    /** All records are of one wallet, named above the list. */
    oneWallet: Boolean = false,
) {
    val colors = AppTheme.colors
    val rows = remember(shown, all, type) {
        val totals = all.groupBy { it.date }.mapValues { (_, entries) -> entries.sumOf { it.amount } }
        shown.groupBy { it.date }.entries.flatMapIndexed { day, (date, entries) ->
            listOf(DatedRow.Day(date, first = day == 0, total = totals[date] ?: 0L, type)) +
                entries.mapIndexed { index, entry -> DatedRow.Record(entry, first = index == 0) }
        }
    }
    val places = remember(rows) { rows.withIndex().associate { (index, row) -> row.id to index } }
    MovingRows(rows, DatedRow::id) { row ->
        Column(Modifier.comesIn(intro, places[row.id] ?: 0)) {
            when (row) {
                is DatedRow.Day -> {
                    if (!row.first) Spacer(Modifier.height(Spacing.s3))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.s1)
                            .semantics { heading() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            Dates.parseKey(row.date)?.let { Dates.full(it) } ?: row.date,
                            modifier = Modifier.weight(1f),
                            style = AppTheme.typography.foot,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (row.type == TYPE_INCOME || row.type == TYPE_EXPENSE) {
                            Text(
                                (if (row.type == TYPE_INCOME) "+" else "-") + Money.rupiah(row.total),
                                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.type == TYPE_INCOME) colors.green else colors.text2,
                            )
                        }
                    }
                }
                is DatedRow.Record -> {
                    if (!row.first) Hairline(Modifier.padding(start = 48.dp))
                    ExpenseRow(row.entry, wallets, onEdit, brief = oneWallet)
                }
            }
        }
    }
}
