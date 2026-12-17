package com.dompetjatah.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.R

/**
 * Theme: colours, the type scale, the 4dp grid, radii and motion durations.
 *
 * Everything here is copied from the web app's tokens. `--text-*` steps became
 * [AppTypography] with the same base sizes, and the user's text-size choice
 * multiplies the whole scale through [fontScale], exactly like `--font-scale`.
 */

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    resId = R.font.inter_latin,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
    inter(FontWeight.ExtraBold),
)

/**
 * Four steps of spacing on the 4dp grid: 4, 8, 12, 16, 20, 24, 32, 40.
 * Named `s1..s8` to match the CSS, so a ported layout can be read side by side.
 */
object Spacing {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s7 = 32.dp
    val s8 = 40.dp
    val margin = 16.dp
    val row = 48.dp
}

object Radius {
    val control = 12.dp
    val group = 20.dp
    val sheet = 28.dp
    val pill = 999.dp
    val card = 16.dp
    val mark = 12.dp
    val small = 9.dp
}

data class AppTypography(
    val large: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val sub: TextStyle,
    val foot: TextStyle,
    val min: TextStyle,
) {
    /** Money is always tabular so thousands stay in a column while a number changes. */
    fun money(style: TextStyle): TextStyle = style.copy(fontFeatureSettings = "tnum")
}

private fun scale(base: Int, factor: Float, weight: FontWeight, tracking: Float = 0f, lineHeight: Float = 1.35f) =
    TextStyle(
        fontFamily = Inter,
        fontSize = (base * factor).sp,
        fontWeight = weight,
        letterSpacing = tracking.sp,
        lineHeight = (base * factor * lineHeight).sp,
    )

fun typographyFor(fontScale: Float): AppTypography = AppTypography(
    large = scale(34, fontScale, FontWeight.Bold, tracking = -1f, lineHeight = 1.15f),
    title = scale(22, fontScale, FontWeight.Bold, tracking = -0.9f, lineHeight = 1.2f),
    body = scale(17, fontScale, FontWeight.Normal),
    sub = scale(15, fontScale, FontWeight.Normal, tracking = -0.2f),
    foot = scale(13, fontScale, FontWeight.Normal),
    min = scale(11, fontScale, FontWeight.Normal),
)

val LocalColors = staticCompositionLocalOf { LightColors }
val LocalTypography = staticCompositionLocalOf { typographyFor(1f) }

object AppTheme {
    val colors: AppColors
        @Composable get() = LocalColors.current

    val typography: AppTypography
        @Composable get() = LocalTypography.current
}

@Composable
fun DompetJatahTheme(
    dark: Boolean,
    fontScale: Float,
    content: @Composable () -> Unit,
) {
    val colors = if (dark) DarkColors else LightColors
    val typography = typographyFor(fontScale)
    // Material keeps the platform's own type for text fields, so its scheme is
    // aligned to these tokens rather than the default purple.
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.green,
            onPrimary = colors.actionInk,
            background = colors.body,
            onBackground = colors.ink,
            surface = colors.field,
            onSurface = colors.ink,
            surfaceVariant = colors.surface3,
            onSurfaceVariant = colors.text2,
            outline = colors.fieldLine,
            error = colors.red,
        )
    } else {
        lightColorScheme(
            primary = colors.green,
            onPrimary = colors.actionInk,
            background = colors.body,
            onBackground = colors.ink,
            surface = colors.field,
            onSurface = colors.ink,
            surfaceVariant = colors.surface3,
            onSurfaceVariant = colors.text2,
            outline = colors.fieldLine,
            error = colors.red,
        )
    }
    CompositionLocalProvider(LocalColors provides colors, LocalTypography provides typography) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
            content()
        }
    }
}

/** Neutral used where Material demands a colour we do not theme. */
val Transparent = Color.Transparent
