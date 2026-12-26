package com.dompetjatah.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.GlassTokens
import com.dompetjatah.app.ui.theme.LocalColors
import com.dompetjatah.app.ui.theme.onGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * The one glass surface: liquid glass, hyperglass or solid, as Pengaturan says. Screens never import the glass library: swapping
 * it later means editing this file only.
 *
 * Recipe: blur 24-30dp, a backdrop clamp that guarantees contrast, theme tint at
 * [GlassTokens.opacityScale], top-lit gradient hairline, ~3% noise. API 31+ uses
 * real blur; API 24-30 gets a near-opaque tint so text stays readable.
 * Never use on cards inside a scrolling list, and never stack glass on glass.
 */
@Composable
fun GlassSurface(
    hazeState: HazeState,
    shape: Shape,
    modifier: Modifier = Modifier,
    tint: Color = AppTheme.colors.navBg,
    blurRadius: Int = 26,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .clip(shape)
            .then(glassFill(hazeState, tint, tint.alpha, blurRadius, shape))
            .border(
                width = 0.5.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        colors.field.copy(alpha = 0.9f),
                        colors.field.copy(alpha = 0.08f),
                    ),
                ),
                shape = shape,
            ),
    ) {
        // Text on glass uses the stronger ink steps; see `onGlass`.
        CompositionLocalProvider(LocalColors provides colors.onGlass()) { content() }
    }
}

/**
 * The fill [LocalGlassMode] asks for: solid tint, liquid glass, or hyperglass
 * (blur + clamp + tint, or the near-opaque tint where the platform cannot blur).
 */
@Composable
private fun glassFill(haze: HazeState?, tint: Color, baseAlpha: Float, blurRadius: Int, shape: Shape): Modifier {
    val mode = LocalGlassMode.current
    if (mode == GlassMode.Off) return Modifier.background(tint.copy(alpha = 1f))
    val backdrop = LocalGlassBackdrop.current
    if (mode == GlassMode.Liquid && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val light = tint.copy(alpha = 1f).luminance() > 0.5f
        return Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = tint.copy(alpha = GlassTokens.liquidAlpha(baseAlpha)),
            clamp = if (light) GlassTokens.floorLight else GlassTokens.ceilingDark,
            light = light,
            blurRadius = (blurRadius * 0.6f).dp,
        )
    }
    val blurred = haze != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val fill = tint.copy(alpha = GlassTokens.tintAlpha(baseAlpha, blurred))
    if (haze == null || !blurred) return Modifier.background(fill)
    val light = tint.copy(alpha = 1f).luminance() > 0.5f
    return Modifier.hazeEffect(
        state = haze,
        style = HazeStyle(
            backgroundColor = tint.copy(alpha = 1f),
            tints = listOf(
                if (light) HazeTint(GlassTokens.floorLight, BlendMode.Lighten)
                else HazeTint(GlassTokens.ceilingDark, BlendMode.Darken),
                HazeTint(fill),
            ),
            blurRadius = blurRadius.dp,
            noiseFactor = 0.03f,
        ),
    )
}

/** Marks the content that a GlassSurface blurs. */
fun Modifier.glassSource(state: HazeState): Modifier = this.hazeSource(state)

/** The blur source for the current screen; null means glass draws solid. */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * The same glass recipe as [GlassSurface], as a composable Modifier for panels
 * that keep their own layout (the sheet column).
 */
@Composable
fun glassPanelModifier(
    haze: HazeState?,
    shape: Shape,
    tint: Color = AppTheme.colors.field,
    blurRadius: Int = 26,
): Modifier {
    val colors = AppTheme.colors
    return Modifier
        .clip(shape)
        .then(glassFill(haze, tint, GlassTokens.sheetAlpha, blurRadius, shape))
        .border(
            width = 0.5.dp,
            brush = Brush.verticalGradient(
                listOf(colors.field.copy(alpha = 0.95f), colors.field.copy(alpha = 0.1f)),
            ),
            shape = shape,
        )
}
