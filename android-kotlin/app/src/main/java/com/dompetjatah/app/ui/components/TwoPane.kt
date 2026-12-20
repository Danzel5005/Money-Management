package com.dompetjatah.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import com.dompetjatah.app.ui.LocalAppLayout

/**
 * Two blocks, stacked in portrait and side by side in landscape.
 *
 * A single layout places both ways, so rotating never rebuilds the content and
 * anything remembered inside a pane (chip scroll, open menus) survives.
 */
@Composable
fun TwoPane(
    gap: Dp,
    modifier: Modifier = Modifier,
    /** Share of the width the first pane gets in landscape. */
    firstShare: Float = 0.5f,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
) {
    val sideBySide = LocalAppLayout.current.twoColumns
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Column(Modifier.fillMaxWidth(), content = first)
            Column(Modifier.fillMaxWidth(), content = second)
        },
    ) { measurables, constraints ->
        val space = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        if (sideBySide) {
            val left = ((constraints.maxWidth - space) * firstShare).toInt()
            val a = measurables[0].measure(loose.copy(maxWidth = left))
            val b = measurables[1].measure(loose.copy(maxWidth = constraints.maxWidth - space - left))
            layout(constraints.maxWidth, maxOf(a.height, b.height)) {
                a.place(0, 0)
                b.place(left + space, 0)
            }
        } else {
            val a = measurables[0].measure(loose)
            val b = measurables[1].measure(loose)
            layout(constraints.maxWidth, a.height + space + b.height) {
                // The wallet stack slides past its own pane; it stays above what follows.
                a.place(0, 0, zIndex = 1f)
                b.place(0, a.height + space)
            }
        }
    }
}
