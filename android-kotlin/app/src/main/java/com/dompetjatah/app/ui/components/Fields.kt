package com.dompetjatah.app.ui.components

import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.bounceSpec
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.Spacing

/** One option in a custom select. */
data class SelectOption(val value: String, val label: String)

/**
 * The custom select the web app used everywhere instead of a native `<select>`.
 *
 * Rendered as an inline menu under the trigger so it can never be clipped by a
 * scrolling dialog, which is the bug `positionFloatingMenu` existed to fix.
 */
@Composable
fun SelectField(
    value: String,
    options: List<SelectOption>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    ariaLabel: String = "",
) {
    val colors = AppTheme.colors
    var open by remember { mutableStateOf(false) }
    val reduce = LocalReduceMotion.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val current = options.firstOrNull { it.value == value } ?: options.firstOrNull()
    val chevronTurn by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = tween(motionDuration(Motion.fast, reduce), easing = Motion.easeOut),
        label = "chevron",
    )
    // Back closes the menu first, not the sheet or the app around it.
    BackHandler(enabled = open) { open = false }
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.field)
                .border(1.dp, if (open) colors.green else colors.fieldLine, RoundedCornerShape(Radius.control))
                .clickable(role = Role.DropdownList) { open = !open }
                .padding(horizontal = Spacing.s3)
                .semantics {
                    if (ariaLabel.isNotEmpty()) contentDescription = "$ariaLabel, ${current?.label ?: ""}"
                    stateDescription = if (open) t("Terbuka") else t("Tertutup")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = current?.label ?: "",
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                AppIcon.Chevron,
                size = 15.dp,
                color = colors.muted,
                modifier = Modifier
                    .padding(start = Spacing.s2)
                    .graphicsLayer { rotationZ = chevronTurn },
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(motionDuration(Motion.fast, reduce), easing = Motion.easeOut)) +
                slideInVertically(tween(motionDuration(Motion.fast, reduce), easing = Motion.easeOut)) { (-6 * density.density).toInt() },
            exit = fadeOut(tween(motionDuration(Motion.press, reduce))) +
                slideOutVertically(tween(motionDuration(Motion.press, reduce))) { (-6 * density.density).toInt() },
        ) {
            val insideSheet = com.dompetjatah.app.ui.sheets.LocalInsideSheet.current
            // The menu keeps hyperglass's blur only in that mode; liquid has no lens here.
            val haze = if (insideSheet || LocalGlassMode.current != GlassMode.Hyper) null else LocalHazeState.current
            val menuShape = RoundedCornerShape(Radius.control)
            Column(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .heightIn(max = 244.dp)
                    .graphicsLayer {
                        val s = 0.985f + 0.015f * (chevronTurn / 180f)
                        scaleX = s
                        scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    }
                    .clip(menuShape)
                    .then(
                        if (haze != null) {
                            Modifier.hazeEffect(
                                state = haze,
                                style = HazeStyle(
                                    backgroundColor = colors.field,
                                    tint = HazeTint(colors.field.copy(alpha = 0.9f)),
                                    blurRadius = 24.dp,
                                    noiseFactor = 0.03f,
                                ),
                            )
                        } else {
                            Modifier.background(colors.field)
                        },
                    )
                    .border(0.5.dp, colors.fieldLine, menuShape)
                    .keepsVerticalScroll()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null)
                    .padding(5.dp),
            ) {
                for (option in options) {
                    val selected = option.value == value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(Radius.small))
                            .background(if (selected) colors.greenPale else colors.field)
                            .clickable(role = Role.RadioButton) { open = false; onSelect(option.value) }
                            .semantics { this.selected = selected }
                            .padding(horizontal = Spacing.s3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option.label,
                            modifier = Modifier.weight(1f),
                            style = AppTheme.typography.foot,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) colors.green else colors.text2,
                        )
                        if (selected) Icon(AppIcon.Check, size = 15.dp, color = colors.green)
                    }
                }
            }
        }
    }
}

/** The chip group used for transaction categories. */
@Composable
fun CategoryChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        for (option in options) ChoiceChip(categoryLabel(option), option == selected) { onSelect(option) }
    }
}

/** One option out of a row of short ones: categories, wallets, types. [multi] when several can be on. */
@Composable
fun ChoiceChip(label: String, active: Boolean, modifier: Modifier = Modifier, multi: Boolean = false, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radius.pill)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (active) colors.greenPale else colors.field)
            .border(1.dp, if (active) colors.green else colors.fieldLine, shape)
            .then(
                if (multi) Modifier.toggleable(active, role = Role.Checkbox) { onClick() }
                else Modifier.selectable(active, role = Role.RadioButton, onClick = onClick),
            )
            .padding(horizontal = Spacing.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTheme.typography.foot,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) colors.green else colors.text2,
            maxLines = 1,
        )
    }
}

/** Label above a form control, matching `.form-stack > label`. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, optional: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.text2)
        if (optional != null) {
            Text(
                text = " $optional",
                style = AppTheme.typography.foot,
                color = AppTheme.colors.text4,
            )
        }
    }
}

/** Segmented control iOS-style: one sliding thumb under the labels. */
@Composable
fun SegmentedChoice(
    options: List<SelectOption>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val haptic = rememberHaptic()
    val index = options.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val thumb = animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = bounceSpec(reduce),
        label = "segmentThumb",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.surface3)
            .padding(2.dp),
    ) {
        if (options.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth(1f / options.size)
                    .heightIn(min = 44.dp)
                    // The bounce may use the padding, never more.
                    .graphicsLayer {
                        translationX = (thumb.value * size.width)
                            .coerceIn(-1.dp.toPx(), options.lastIndex * size.width + 1.dp.toPx())
                    }
                    .clip(RoundedCornerShape(Radius.small))
                    .background(colors.field)
                    .border(0.5.dp, colors.line, RoundedCornerShape(Radius.small)),
            )
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            for (option in options) {
                val active = option.value == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .focusRing(interaction, Radius.small)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton,
                        ) {
                            if (!active) haptic.performHapticFeedback(Haptic.tap)
                            onSelect(option.value)
                        }
                        .semantics { this.selected = active }
                        .padding(horizontal = Spacing.s2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = AppTheme.typography.foot,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.ink else colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
