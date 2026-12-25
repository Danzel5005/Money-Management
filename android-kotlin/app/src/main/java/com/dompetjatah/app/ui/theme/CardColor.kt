package com.dompetjatah.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Dimmed white for labels on a wallet colour. */
val CardLabel = Color(0xFFE8EFEB)

/** Card colours to pick from, stored in the wallet as "#RRGGBB". */
val CARD_COLORS = listOf(
    "#256F4F", "#1D6B6C", "#2A5C94", "#4B468C", "#7A3F8C", "#96396B",
    "#8C444B", "#9A3B26", "#8A6026", "#5E6B1F", "#4F5B66", "#262B2E",
)

/** Null for anything that is not "#RRGGBB", so a damaged file shows the automatic colour. */
fun cardColor(hex: String?): Color? =
    hex?.takeIf { Regex("#[0-9A-Fa-f]{6}").matches(it) }?.let { readableCard(Color(0xFF000000 or it.drop(1).toLong(16))) }

/** Darkened until the labels on it reach 4.5:1. */
fun readableCard(color: Color): Color {
    var result = color
    while ((CardLabel.luminance() + 0.05f) / (result.luminance() + 0.05f) < 4.5f) result = lerp(result, Color.Black, 0.04f)
    return result
}

/** The two ends of a card's gradient. */
fun cardFace(color: Color): Pair<Color, Color> = color to lerp(color, Color.Black, 0.22f)
