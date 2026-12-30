package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.motionDuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import com.dompetjatah.app.domain.Money
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * Bottom navigation: four items, badge for pending captures.
 *
 * Same order, labels and icons as the web build. In phone landscape ([compact])
 * the bar is lower and puts the label beside the icon.
 */
@Composable
fun BottomNav(
    current: View,
    pendingCount: Int,
    onSelect: (View) -> Unit,
    modifier: Modifier = Modifier,
    icons: Map<View, CustomNavIcon> = emptyMap(),
    height: Dp = 56.dp,
    compact: Boolean = false,
    insets: WindowInsets = WindowInsets(0),
) {
    val reduce = LocalReduceMotion.current
    val haze = LocalHazeState.current
    val bar: @Composable () -> Unit = {
        val colors = AppTheme.colors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(insets)
                .height(height),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (view in View.entries) {
                val active = view == current
                val tint by animateColorAsState(
                    targetValue = if (active) colors.green else colors.text3,
                    animationSpec = tween(motionDuration(Motion.fast, reduce)),
                    label = "navTint",
                )
                val description = navLabel(view, pendingCount)
                val icon: @Composable () -> Unit = {
                    Box {
                        NavIcon(view, icons[view], active, tint, if (compact) 20.dp else 25.dp)
                        if (view == View.Inbox) NavBadge(pendingCount)
                    }
                }
                val label: @Composable () -> Unit = {
                    Text(
                        text = view.title,
                        style = AppTheme.typography.min,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val interaction = rememberPress()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(height)
                        .focusRing(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(view) }
                        .semantics {
                            contentDescription = description
                            selected = active
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (compact) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                        ) {
                            icon()
                            label()
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            icon()
                            label()
                        }
                    }
                }
            }
        }
    }
    if (haze != null) {
        GlassSurface(
            hazeState = haze,
            shape = RoundedCornerShape(topStart = Radius.group, topEnd = Radius.group),
            modifier = modifier.fillMaxWidth(),
            tint = AppTheme.colors.navBg,
            blurRadius = 28,
            content = { bar() },
        )
    } else {
        Box(modifier.background(AppTheme.colors.navBg)) { bar() }
    }
}

/** The round add button, sitting above the nav bar: 52dp, or 46dp in phone landscape. */
@Composable
fun AddFab(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .pressScale(interaction, 0.94f)
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(RoundedCornerShape(size / 3))
            .background(colors.green)
            .then(if (focused) Modifier.border(3.dp, colors.actionInk, RoundedCornerShape(size / 3)) else Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = t("Catat transaksi") },
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcon.Plus, size = 24.dp, color = colors.actionInk)
    }
}

/** A single-line text field styled exactly like `.form-stack input`. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    singleLine: Boolean = true,
    maxLength: Int = Int.MAX_VALUE,
    /** What a screen reader calls the field; the visible label is a separate text above it. */
    label: String = "",
    password: Boolean = false,
) {
    val colors = AppTheme.colors
    val interaction = rememberPress()
    val focused by interaction.collectIsFocusedAsState()
    // As in MoneyField: text set from outside, such as a chosen suggestion, leaves the caret after it.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (field.text == value) field else TextFieldValue(value, TextRange(value.length))
    androidx.compose.foundation.text.BasicTextField(
        value = shown,
        onValueChange = {
            if (it.text.length <= maxLength) {
                field = it
                if (it.text != value) onValueChange(it.text)
            }
        },
        singleLine = singleLine,
        textStyle = AppTheme.typography.body.copy(color = colors.ink),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.green),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password else keyboardType,
        ),
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.green else colors.fieldLine, RoundedCornerShape(Radius.control))
            .semantics { if (label.isNotEmpty()) contentDescription = label }
            .padding(horizontal = Spacing.s3, vertical = Spacing.s2),
        decorationBox = { inner ->
            Box(contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = AppTheme.typography.body, color = colors.text4)
                }
                inner()
            }
        },
    )
}

/** The "Rp" prefixed money field. */
@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    large: Boolean = false,
    /** See [AppTextField]. */
    label: String = t("Nominal rupiah"),
) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val interaction = rememberPress()
    val focused by interaction.collectIsFocusedAsState()
    // Grouping moves the digits, so the caret is kept here and moved with them;
    // a plain String field would leave it before the last digit.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (field.text == value) field else TextFieldValue(value, TextRange(value.length))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (large) 64.dp else 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.green else colors.fieldLine, RoundedCornerShape(Radius.control))
            .padding(horizontal = Spacing.s3, vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Rp",
            style = if (large) typography.title else typography.body,
            color = colors.text2,
        )
        androidx.compose.foundation.text.BasicTextField(
            value = shown,
            onValueChange = { typed ->
                val text = Money.formatInput(typed.text)
                field = TextFieldValue(
                    text,
                    TextRange(
                        Money.caretAfterFormat(typed.text, typed.selection.start, text),
                        Money.caretAfterFormat(typed.text, typed.selection.end, text),
                    ),
                )
                if (text != value) onValueChange(text)
            },
            singleLine = true,
            textStyle = (if (large) typography.large else typography.body).copy(
                color = colors.ink,
                fontWeight = if (large) FontWeight.Bold else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.green),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            ),
            interactionSource = interaction,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label }
                .padding(start = Spacing.s2),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, style = typography.body, color = colors.text4)
                    }
                    inner()
                }
            },
        )
    }
}
