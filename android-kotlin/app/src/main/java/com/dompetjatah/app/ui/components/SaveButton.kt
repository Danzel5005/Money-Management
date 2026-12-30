package com.dompetjatah.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlin.math.abs

/**
 * "Simpan" that shows the record is on disk: it shrinks to a round check and widens to
 * "Tercatat". [saved] turns true only after the write, and from then on taps do nothing.
 */
@Composable
fun SaveButton(saved: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val interaction = rememberPress()
    val focused by interaction.collectIsFocusedAsState()
    // 0 is "Simpan", 1 the round check, 2 "Tercatat".
    val step = remember { Animatable(if (saved) 2f else 0f) }
    LaunchedEffect(saved) {
        when {
            !saved -> step.snapTo(0f)
            reduce -> step.snapTo(2f)
            else -> {
                step.animateTo(1f, tween(Motion.fast, easing = Motion.easeOut))
                step.animateTo(2f, tween(Motion.fast, easing = Motion.easeOut))
            }
        }
    }
    val active = enabled || saved
    val fill = if (active) colors.green else colors.surface3
    val label = if (saved) t("Tercatat") else t("Simpan")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .heightIn(min = Spacing.row)
            .drawBehind {
                val round = 1f - abs(1f - step.value)
                val width = lerp(size.width, minOf(size.width, size.height), round)
                val corner = lerp(Radius.control.toPx(), size.height / 2f, round)
                drawRoundRect(fill, Offset((size.width - width) / 2f, 0f), Size(width, size.height), CornerRadius(corner))
            }
            .then(if (focused && !saved) Modifier.padding(3.dp).border(2.dp, colors.actionInk, RoundedCornerShape(Radius.small)) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled && !saved, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (active) colors.actionInk else colors.text3
        // Both words are always laid out, so the button never changes its size.
        Box(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Word(t("Simpan"), ink) { 1f - 2f * step.value }
            Word(t("Tercatat"), ink) { 2f * step.value - 3f }
            Icon(
                AppIcon.Check,
                size = 24.dp,
                modifier = Modifier.graphicsLayer {
                    val near = 1f - abs(1f - step.value)
                    alpha = (2f * near - 1f).coerceIn(0f, 1f)
                    scaleX = lerp(0.6f, 1f, near)
                    scaleY = scaleX
                },
                color = ink,
                strokeWidth = 2.4f,
            )
        }
    }
}

@Composable
private fun Word(text: String, color: androidx.compose.ui.graphics.Color, alpha: () -> Float) = Text(
    text = text,
    modifier = Modifier.graphicsLayer { this.alpha = alpha().coerceIn(0f, 1f) },
    style = AppTheme.typography.body,
    fontWeight = FontWeight.SemiBold,
    color = color,
    textAlign = TextAlign.Center,
)
