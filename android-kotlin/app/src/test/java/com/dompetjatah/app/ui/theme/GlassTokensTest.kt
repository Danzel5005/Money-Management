package com.dompetjatah.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/** Pins the 25% extra transparency and proves the 4.5:1 promise at the extremes. */
class GlassTokensTest {

    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun oneScaleDrivesEveryTint() {
        assertEquals(0.75f, GlassTokens.opacityScale, 0f)
        assertEquals(0xB2, (GlassTokens.tintAlpha(LightColors.navBg.alpha, true) * 255).roundToInt())
        assertEquals(0xAE, (GlassTokens.tintAlpha(DarkColors.navBg.alpha, true) * 255).roundToInt())
        assertEquals(0.66f, GlassTokens.tintAlpha(GlassTokens.sheetAlpha, true), 0.001f)
    }

    @Test fun withoutBlurTheTintNeverDropsBelowTheFloor() {
        for (base in listOf(0.1f, 0.5f, GlassTokens.sheetAlpha, 1f)) {
            assertTrue(GlassTokens.tintAlpha(base, false) >= 0.85f)
        }
    }

    /** Backdrop after the clamp is at worst the floor (light) or the ceiling (dark). */
    @Test fun textOnGlassKeepsContrastOverAnyContent() {
        check(LightColors, GlassTokens.floorLight, blurred = true)
        check(DarkColors, GlassTokens.ceilingDark, blurred = true)
    }

    @Test fun textOnTheFallbackKeepsContrastOverAnyContent() {
        check(LightColors, Color.Black, blurred = false)
        check(DarkColors, Color.White, blurred = false)
    }

    private fun check(theme: AppColors, worst: Color, blurred: Boolean) {
        val inks = theme.onGlass().let {
            mapOf("ink" to it.ink, "text2" to it.text2, "text3" to it.text3, "text4" to it.text4, "muted" to it.muted, "green" to it.green, "red" to it.red, "warn" to it.warnInk)
        }
        val surfaces = mapOf(
            "bar" to theme.navBg.copy(alpha = GlassTokens.tintAlpha(theme.navBg.alpha, blurred)),
            "sheet" to theme.field.copy(alpha = GlassTokens.tintAlpha(GlassTokens.sheetAlpha, blurred)),
        ) + if (!blurred) emptyMap() else mapOf(
            "liquid bar" to theme.navBg.copy(alpha = GlassTokens.liquidAlpha(theme.navBg.alpha)),
            "liquid sheet" to theme.field.copy(alpha = GlassTokens.liquidAlpha(GlassTokens.sheetAlpha)),
        )
        for ((where, tint) in surfaces) for ((name, ink) in inks) {
            val contrast = ratio(ink, tint.compositeOver(worst))
            assertTrue("$name on $where over $worst is $contrast", contrast >= 4.5f)
        }
    }
}
