package com.dompetjatah.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.theme.AppTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * The one hyperglass surface. Screens never import the glass library: swapping
 * it later means editing this file only.
 *
 * Recipe: blur 24-30dp, theme tint, top-lit gradient hairline, thin specular
 * highlight, ~3% noise. API 31+ uses real blur; on API 24-30 haze falls back to
 * its solid tint, which this file keeps near-opaque so text stays readable.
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
    val nativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = if (nativeBlur) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tint,
                tint = HazeTint(tint),
                blurRadius = blurRadius.dp,
                noiseFactor = 0.03f,
            ),
        )
    } else {
        Modifier.background(tint.copy(alpha = 0.97f))
    }
    Box(
        modifier = modifier
            .then(base)
            .clip(shape)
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
        content = content,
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
    val base = if (haze != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = tint,
                tint = HazeTint(tint.copy(alpha = 0.88f)),
                blurRadius = blurRadius.dp,
                noiseFactor = 0.03f,
            ),
        )
    } else {
        Modifier.background(tint.copy(alpha = 0.97f))
    }
    return base
        .clip(shape)
        .border(
            width = 0.5.dp,
            brush = Brush.verticalGradient(
                listOf(colors.field.copy(alpha = 0.95f), colors.field.copy(alpha = 0.1f)),
            ),
            shape = shape,
        )
}
