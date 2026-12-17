package com.dompetjatah.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.STATUS_EMPTY
import com.dompetjatah.app.domain.STATUS_NEAR
import com.dompetjatah.app.domain.STATUS_OVER
import com.dompetjatah.app.domain.STATUS_SAFE
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.motionDuration

/**
 * Shared components.
 *
 * Each one is the Compose equivalent of a CSS class that the web app used on
 * more than one screen, so a screen file only describes layout. Sizes and
 * colours come from the tokens; none of these files names a literal colour.
 */

/** The one card surface: white, hairline border, 20dp radius, very soft shadow. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    background: Color = AppTheme.colors.surface,
    borderColor: Color = AppTheme.colors.line,
    contentPadding: Dp = Spacing.s5,
    radius: Dp = Radius.group,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .shadow(
                elevation = 1.dp,
                shape = RoundedCornerShape(radius),
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.06f),
            )
            .clip(RoundedCornerShape(radius))
            .background(background)
            .border(0.5.dp, borderColor, RoundedCornerShape(radius))
            .padding(contentPadding),
        content = content,
    )
}

/** 100ms press feedback at 0.97, the one gesture every control in the app has. */
@Composable
fun pressableScale(interaction: MutableInteractionSource): Float {
    val pressed = interaction.collectIsPressedAsState().value
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(Motion.press, easing = Motion.easeOut),
        label = "press",
    )
    return scale
}

@Composable
fun rememberPress(): MutableInteractionSource = remember { MutableInteractionSource() }

/** Light tick, the same 12 ms pulse the web app fired with `navigator.vibrate(12)`. */
object Haptic {
    val tap = HapticFeedbackType.TextHandleMove
    val confirm = HapticFeedbackType.LongPress
}

@Composable
fun rememberHaptic(): HapticFeedback {
    return LocalHapticFeedback.current
}

/** Animated press scale for any clickable that replaces the ripple. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier {
    val pressed = interaction.collectIsPressedAsState().value
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) pressedScale else 1f,
        animationSpec = tween(motionDuration(Motion.press, reduce), easing = Motion.easeOut),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Clickable without a Material ripple: press scale 0.97 and a soft highlight,
 * matching the web app's `-webkit-tap-highlight-color: transparent` + `:active`.
 */
@Composable
fun Modifier.pressClickable(
    onClick: () -> Unit,
    role: Role? = Role.Button,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    haptic: Boolean = false,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState().value
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) pressedScale else 1f,
        animationSpec = tween(motionDuration(Motion.press, reduce), easing = Motion.easeOut),
        label = "pressClickable",
    )
    val highlight by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) 0.05f else 0f,
        animationSpec = tween(motionDuration(Motion.press, reduce)),
        label = "pressHighlight",
    )
    val h = rememberHaptic()
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
        ) {
            if (haptic) h.performHapticFeedback(Haptic.tap)
            onClick()
        }
        .background(Color.Black.copy(alpha = highlight))
}

/** Short count from the previous value to a new one, used for saldo. */
@Composable
fun rememberCounted(amount: Long): Long {
    val reduce = LocalReduceMotion.current
    var from by remember { mutableStateOf(amount) }
    var to by remember { mutableStateOf(amount) }
    val progress = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(amount) {
        if (amount != to) {
            from = (from + (to - from) * progress.value).toLong()
            to = amount
            progress.snapTo(0f)
            progress.animateTo(1f, tween(motionDuration(Motion.base, reduce), easing = Motion.easeOut))
            from = amount
        }
    }
    return (from + (to - from) * progress.value).toLong()
}

/** "Aman / Hampir habis / Keluar jatah / Habis" â€” symbol plus word, never colour alone. */
@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val (label, symbol, ink, tint) = when (status) {
        STATUS_OVER -> StatusLook("Keluar jatah", "\u2197", colors.inkOver, colors.tintRed)
        STATUS_EMPTY -> StatusLook("Habis", "\u25C0", colors.inkEmpty, colors.bluePale)
        STATUS_NEAR -> StatusLook("Hampir habis", "!", colors.inkNear, colors.warnPale)
        else -> StatusLook("Aman", "\u2713", colors.inkSafe, colors.greenPale)
    }
    Row(
        modifier = modifier
            .clip(Radius.pill.let { RoundedCornerShape(it) })
            .background(tint)
            .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s1),
    ) {
        Text(
            text = symbol,
            style = typography.foot,
            fontWeight = FontWeight.SemiBold,
            color = ink,
        )
        Text(
            text = label,
            style = typography.foot,
            fontWeight = FontWeight.SemiBold,
            color = ink,
        )
    }
}

private data class StatusLook(val label: String, val symbol: String, val ink: Color, val tint: Color)

/** The small uppercase label above every section heading. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.text3) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = AppTheme.typography.foot,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = color,
    )
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTheme.typography.sub,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.ink,
                letterSpacing = (-0.3).sp,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(Spacing.s1))
                Text(text = subtitle, style = AppTheme.typography.min, color = AppTheme.colors.muted)
            }
        }
        if (trailing != null) trailing()
    }
}

/** Filled green action. Height 48dp so it clears the tap-target rule. */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    val scale = pressableScale(interaction)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(if (enabled) colors.green else colors.green.copy(alpha = 0.5f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = colors.actionInk,
            textAlign = TextAlign.Center,
        )
    }
}

/** Green outline on the field surface: cancel, secondary, "Catat transaksi". */
@Composable
fun OutlineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(pressableScale(interaction))
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(1.dp, colors.greenLine, RoundedCornerShape(Radius.control))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            if (leading != null) leading()
            Text(label, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = colors.green)
        }
    }
}

/** Destructive action: red ink, red hairline. */
@Composable
fun DangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(pressableScale(interaction))
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(1.dp, colors.dangerLine, RoundedCornerShape(Radius.control))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            if (leading != null) leading()
            Text(label, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = colors.red)
        }
    }
}

/** The "Tambah dompet / Atur kategori" style button used across Atur. */
@Composable
fun SettingsActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    Box(
        modifier = modifier
            .scale(pressableScale(interaction))
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.small))
            .background(colors.field)
            .border(1.dp, colors.greenLine, RoundedCornerShape(Radius.small))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.s3, vertical = Spacing.s2),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
            if (leading != null) leading()
            Text(
                text = label,
                style = AppTheme.typography.min,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.green else colors.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 52Ã—32 track, 24dp knob, 20dp travel â€” the web app's switch. */
@Composable
fun ToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val haptic = rememberHaptic()
    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(motionDuration(180, reduce), easing = Motion.easeOut),
        label = "switch",
    )
    val track by androidx.compose.animation.animateColorAsState(
        targetValue = if (checked) colors.green else colors.surface3,
        animationSpec = tween(motionDuration(Motion.fast, reduce)),
        label = "switchTrack",
    )
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (checked) colors.green else colors.fieldLine, CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                haptic.performHapticFeedback(Haptic.tap)
                onCheckedChange(!checked)
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = 22.dp * thumbFraction)
                .size(24.dp)
                .clip(CircleShape)
                .background(colors.field)
                .border(1.dp, colors.fieldLine.copy(alpha = 0.4f), CircleShape),
        )
    }
}

/** Icon tile with an optional caption â€” empty states, category marks. */
@Composable
fun IconTile(
    icon: com.dompetjatah.app.ui.AppIcon,
    tint: Color,
    background: Color,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(Radius.mark))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint) {
            com.dompetjatah.app.ui.Icon(icon, size = size * 0.56f)
        }
    }
}

/** "Belum ada pengeluaran / Catat yang pertamaâ€¦" â€” the shared empty row. */
@Composable
fun EmptyInline(
    icon: com.dompetjatah.app.ui.AppIcon,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 82.dp)
            .padding(vertical = Spacing.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        IconTile(icon, colors.green, colors.tintMint)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Spacer(Modifier.height(Spacing.s1))
            Text(subtitle, style = AppTheme.typography.foot, color = colors.text3)
        }
    }
}

/** Inline error block: red text on the danger tint, hidden entirely when empty. */
@Composable
fun FormError(message: String, modifier: Modifier = Modifier) {
    if (message.isEmpty()) return
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.dangerPale)
            .padding(Spacing.s3),
    ) {
        Text(message, style = AppTheme.typography.min, color = colors.red)
    }
}

/** A one-line "label â€¦â€¦ value" row used across Atur. */
@Composable
fun InlineRow(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = AppTheme.typography.foot, color = AppTheme.colors.text2)
        value()
    }
}

/** Hairline separator that never draws at the top of a list. */
@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = AppTheme.colors.lineSoft) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(color),
    )
}

/** Minimum tap target, so a small label still answers a thumb. */