package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.STATUS_EMPTY
import com.dompetjatah.app.domain.STATUS_NEAR
import com.dompetjatah.app.domain.STATUS_OVER
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.bounceSpec
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.pressSpec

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

/** 100ms press feedback at 0.97 that springs back, the one gesture every control in the app has. */
@Composable
fun pressableScale(interaction: MutableInteractionSource): Float {
    val pressed = interaction.collectIsPressedAsState().value
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.97f else 1f,
        animationSpec = pressSpec(pressed, reduce),
        label = "press",
    )
    return scale
}

/**
 * Green outline on the control a keyboard or remote is on. These controls draw no
 * ripple, so without it there is nothing to see. Touch never focuses them.
 */
@Composable
fun Modifier.focusRing(interaction: InteractionSource, radius: Dp = Radius.control): Modifier {
    val focused by interaction.collectIsFocusedAsState()
    return if (focused) border(2.dp, AppTheme.colors.green, RoundedCornerShape(radius)) else this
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
        animationSpec = pressSpec(pressed, reduce),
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
    radius: Dp = Radius.control,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState().value
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) pressedScale else 1f,
        animationSpec = pressSpec(pressed, reduce),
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
        .focusRing(interaction, radius)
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

/** The mark that goes with a status, so it never depends on colour alone. */
fun statusSymbol(status: String): String = when (status) {
    STATUS_OVER -> "\u2197"
    STATUS_EMPTY -> "\u25C0"
    STATUS_NEAR -> "!"
    else -> "\u2713"
}

/** "Aman / Hampir habis / Keluar jatah / Habis": symbol plus word, never colour alone. */
@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val (label, ink, tint) = when (status) {
        STATUS_OVER -> StatusLook(t("Keluar jatah"), colors.inkOver, colors.tintRed)
        STATUS_EMPTY -> StatusLook(t("Habis"), colors.inkEmpty, colors.bluePale)
        STATUS_NEAR -> StatusLook(t("Hampir habis"), colors.inkNear, colors.warnPale)
        else -> StatusLook(t("Aman"), colors.inkSafe, colors.greenPale)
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
            text = statusSymbol(status),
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

private data class StatusLook(val label: String, val ink: Color, val tint: Color)

/** The small label of a group or figure, where it says something the title does not. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.text3) {
    Text(
        text = text,
        modifier = modifier,
        style = AppTheme.typography.foot,
        fontWeight = FontWeight.SemiBold,
        color = color,
    )
}

/** The top of a page: its name, one line about it, and at most one control beside the name. */
@Composable
fun PageHeading(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.s4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = AppTheme.typography.large,
                color = AppTheme.colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(Spacing.s1))
        Text(
            text = subtitle,
            style = AppTheme.typography.sub,
            color = AppTheme.colors.text3,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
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
                Text(text = subtitle, style = AppTheme.typography.foot, color = AppTheme.colors.text3)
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
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(if (enabled) colors.green else colors.surface3)
            // Inside the green, so the ring needs the button's own ink to show.
            .then(if (focused) Modifier.padding(3.dp).border(2.dp, colors.actionInk, RoundedCornerShape(Radius.small)) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) colors.actionInk else colors.text3,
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
    enabled: Boolean = true,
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
            .border(1.dp, if (enabled) colors.greenLine else colors.line, RoundedCornerShape(Radius.control))
            .focusRing(interaction)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            if (leading != null) leading()
            Text(label, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = if (enabled) colors.green else colors.text3)
        }
    }
}

/**
 * Destructive action: red ink and hairline where it leads to a warning, [filled]
 * where it is the step that actually deletes.
 */
@Composable
fun DangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    val ink = when {
        !enabled -> colors.text3
        // The red is light in dark mode, so its label takes the page colour there.
        filled -> colors.surface
        else -> colors.red
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(pressableScale(interaction))
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(if (!filled) colors.field else if (enabled) colors.red else colors.surface3)
            .border(1.dp, if (filled) Color.Transparent else colors.dangerLine, RoundedCornerShape(Radius.control))
            .focusRing(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.s3),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            if (leading != null) leading()
            Text(label, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold, color = ink)
        }
    }
}

/** The "Tambah dompet / Pengaturan kategori" style button used across Atur. */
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
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(1.dp, if (enabled) colors.greenLine else colors.line, RoundedCornerShape(Radius.control))
            .focusRing(interaction)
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
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.green else colors.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 52x32 track, 24dp knob, 20dp travel, the web app's switch. */
@Composable
private fun SwitchTrack(checked: Boolean) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val thumb = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = bounceSpec(reduce),
        label = "switch",
    )
    val track by androidx.compose.animation.animateColorAsState(
        targetValue = if (checked) colors.green else colors.surface3,
        animationSpec = tween(motionDuration(Motion.fast, reduce)),
        label = "switchTrack",
    )
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (checked) colors.green else colors.muted, CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                // The bounce may use the padding, never more.
                .graphicsLayer { translationX = (22.dp * thumb.value).coerceIn((-2).dp, 24.dp).toPx() }
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) colors.field else colors.muted),
        )
    }
}

/** A setting that is on or off. The whole row is the switch, so the label can be tapped too. */
@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val interaction = rememberPress()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .focusRing(interaction)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
            ) {
                haptic.performHapticFeedback(Haptic.tap)
                onToggle()
            }
            .padding(vertical = Spacing.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (leading != null) leading()
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.sub,
            color = AppTheme.colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        SwitchTrack(checked)
    }
}

/** Icon tile with an optional caption, empty states, category marks. */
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

/** "Belum ada pengeluaran / Catat yang pertama…": the shared empty row. */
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
            // Read out on its own: it usually shows up below where the thumb is.
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(Spacing.s3),
    ) {
        Text(message, style = AppTheme.typography.foot, color = colors.red)
    }
}

/** A one-line "label …… value" row used across Pengaturan. */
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