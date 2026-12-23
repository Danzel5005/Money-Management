package com.dompetjatah.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor

/**
 * The app's icon set, drawn from the same path data as `src/ui.js`.
 *
 * Reusing the SVG strings means every glyph has the same silhouette as the
 * shipped app — no icon gets "redesigned" by a port. Circles and rectangles from
 * the source are expressed as equivalent path data because that is what the
 * stroke renderer needs.
 */
enum class AppIcon(val paths: List<String>) {
    Home(listOf("m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")),
    Calendar(
        listOf(
            // <rect x=3 y=5 w=18 h=16 rx=2/> plus the two ticks and the header rule
            "M5 5 H19 A2 2 0 0 1 21 7 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V7 A2 2 0 0 1 5 5 Z",
            "M16 3v4M8 3v4M3 11h18",
        ),
    ),
    Chart(listOf("M4 19V5M4 19h17M8 15l4-4 3 2 5-7")),
    Settings(
        listOf(
            // <circle cx=12 cy=12 r=3/> plus the gear outline
            "M9 12 A3 3 0 1 1 15 12 A3 3 0 1 1 9 12 Z",
            "m19.4 15 .1.1 1.4 1.1-1.4 2.4-1.7-.7a7.6 7.6 0 0 1-1.5.9l-.3 1.8h-2.8l-.3-1.8a7.6 7.6 0 0 1-1.5-.9l-1.7.7-1.4-2.4 1.4-1.1a7.8 7.8 0 0 1 0-1.8l-1.4-1.1 1.4-2.4 1.7.7a7.6 7.6 0 0 1 1.5-.9l.3-1.8h2.8l.3 1.8a7.6 7.6 0 0 1 1.5.9l1.7-.7 1.4 2.4-1.4 1.1a7.8 7.8 0 0 1 0 1.8Z",
        ),
    ),
    Plus(listOf("M12 5v14M5 12h14")),
    Arrow(listOf("m9 18 6-6-6-6")),
    Left(listOf("m15 18-6-6 6-6")),
    Right(listOf("m9 18 6-6-6-6")),
    Close(listOf("m18 6-12 12M6 6l12 12")),
    Wallet(
        listOf(
            // <rect x=3 y=5 w=18 h=15 rx=2/>
            "M5 5 H19 A2 2 0 0 1 21 7 V18 A2 2 0 0 1 19 20 H5 A2 2 0 0 1 3 18 V7 A2 2 0 0 1 5 5 Z",
            "M3 9h18m-5 5h.01",
        ),
    ),
    Trash(listOf("M3 6h18m-2 0-.9 14H5.9L5 6m4 0V4h6v2m-5 4v6m4-6v6")),
    Edit(listOf("m15 5 4 4M4 20l4-.8L19 8a2.1 2.1 0 0 0-3-3L5 16z")),
    Chevron(listOf("m6 9 6 6 6-6")),
    Check(listOf("m4 12 5 5L20 6")),
    Clock(listOf("M3 12 A9 9 0 1 1 21 12 A9 9 0 1 1 3 12 Z", "M12 7v5l3 2")),
    Bell(listOf("M18 8a6 6 0 1 0-12 0c0 6-2 7-2 7h16s-2-1-2-7", "M13.7 20a2 2 0 0 1-3.4 0")),
    Swap(listOf("m7 7-4 4 4 4M3 11h14M17 17l4-4-4-4m4 4H7")),
    /** Money leaving a wallet, and money coming in. */
    Out(listOf("M7 17 17 7M9 7h8v8")),
    In(listOf("M17 7 7 17M15 17H7V9")),
}

/**
 * Draws an icon at stroke width 1.8 on the same 24×24 grid the SVG used, scaled
 * to [size]. Colour comes from the surrounding content colour.
 */
@Composable
fun Icon(
    icon: AppIcon,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = LocalContentColor.current,
    strokeWidth: Float = 1.8f,
) {
    val paths = icon.paths
    Canvas(modifier = modifier.size(size)) {
        val scale = this.size.minDimension / 24f
        val stroke = Stroke(
            width = strokeWidth * scale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        for (data in paths) {
            val path = PathParser().parsePathString(data).toPath()
            // The SVG drew on a 24-unit grid; Compose needs the same scale.
            path.transform(androidx.compose.ui.graphics.Matrix().apply { scale(scale, scale) })
            drawPath(path, color = color, style = stroke)
        }
    }
}
