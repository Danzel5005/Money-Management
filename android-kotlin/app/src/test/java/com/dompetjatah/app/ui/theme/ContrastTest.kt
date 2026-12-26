package com.dompetjatah.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every text colour stays at least 4.5:1 on the surfaces it is used on, in both themes. */
class ContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val light = maxOf(a.luminance(), b.luminance()) + 0.05
        val dark = minOf(a.luminance(), b.luminance()) + 0.05
        return light / dark
    }

    private fun pairs(c: AppColors): Map<String, Pair<Color, Color>> {
        val inks = mapOf(
            "ink" to c.ink, "text2" to c.text2, "text3" to c.text3, "text4" to c.text4,
            "muted" to c.muted, "green" to c.green, "red" to c.red,
        )
        val surfaces = mapOf("surface" to c.surface, "body" to c.body, "field" to c.field)
        val plain = inks.flatMap { (ink, a) -> surfaces.map { (name, b) -> "$ink on $name" to (a to b) } }
        return plain.toMap() + mapOf(
            "primary button" to (c.actionInk to c.green),
            "delete button" to (c.surface to c.red),
            "disabled button" to (c.text3 to c.surface3),
            "error block" to (c.red to c.dangerPale),
            "chosen chip" to (c.green to c.greenPale),
            "safe badge" to (c.inkSafe to c.greenPale),
            "near badge" to (c.inkNear to c.warnPale),
            "over badge" to (c.inkOver to c.tintRed),
            "empty badge" to (c.inkEmpty to c.bluePale),
        )
    }

    private fun check(theme: String, colors: AppColors) {
        val low = pairs(colors).mapValues { (_, pair) -> ratio(pair.first, pair.second) }.filterValues { it < 4.5 }
        assertTrue("$theme below 4.5:1: $low", low.isEmpty())
    }

    @Test
    fun `light theme`() = check("light", LightColors)

    @Test
    fun `dark theme`() = check("dark", DarkColors)

    /** WCAG 1.4.11: the edge that shows where a field, chip or button is. */
    @Test
    fun `control edges reach 3 to 1`() {
        for (c in listOf(LightColors, DarkColors)) for (edge in listOf(c.fieldLine, c.greenLine)) for (on in listOf(c.field, c.surface, c.body)) {
            assertTrue("$edge on $on", ratio(edge, on) >= 3.0)
        }
    }

    @Test
    fun `labels on every wallet colour`() {
        for (face in LightColors.walletFaces.flatMap { it.toList() }) {
            assertTrue("white on $face", ratio(Color.White, face) >= 4.5)
            assertTrue("label on $face", ratio(Color(0xFFE8EFEB), face) >= 4.5)
        }
    }
}
