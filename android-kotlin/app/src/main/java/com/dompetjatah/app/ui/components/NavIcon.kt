package com.dompetjatah.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.theme.AppTheme

/**
 * A user-picked navigation icon, already decoded. [themed] follows the bar's ink;
 * otherwise the picture keeps its own colours.
 */
data class CustomNavIcon(val image: ImageBitmap, val themed: Boolean)

/** The one drawing of a page's icon: bottom bar, sidebar and the settings preview. */
@Composable
fun NavIcon(view: View, custom: CustomNavIcon?, active: Boolean, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    if (custom == null) {
        Icon(view.icon, size = size, color = tint, strokeWidth = 1.6f, modifier = modifier)
        return
    }
    Image(
        bitmap = custom.image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = if (custom.themed) ColorFilter.tint(tint) else null,
        modifier = modifier
            .size(size)
            // Original colours cannot carry the active tint, so inactive ones recede.
            .alpha(if (custom.themed || active) 1f else 0.6f)
            .clip(RoundedCornerShape(if (custom.themed) 0.dp else 6.dp)),
    )
}

/** Pending captures on the Konfirmasi icon, capped at 99+. */
@Composable
fun BoxScope.NavBadge(count: Int) {
    if (count <= 0) return
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(x = 8.dp, y = (-4).dp)
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.red)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = AppTheme.typography.min,
            color = AppTheme.colors.actionInk,
            maxLines = 1,
        )
    }
}
