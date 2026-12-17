package com.dompetjatah.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.motionDuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlin.math.abs

/**
 * Bottom navigation: four items, badge for pending captures.
 *
 * Same order, labels and icons as the web build. The bar is only shown in
 * portrait/compact widths, which is where the web app showed it too.
 */
@Composable
fun BottomNav(
    current: View,
    pendingCount: Int,
    onSelect: (View) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val haze = LocalHazeState.current
    val bar: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (view in View.entries) {
                val active = view == current
                val tint by animateColorAsState(
                    targetValue = if (active) colors.green else colors.text3,
                    animationSpec = tween(motionDuration(Motion.fast, reduce)),
                    label = "navTint",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .pointerInput(view) { detectTapGestures { onSelect(view) } }
                        .semantics { contentDescription = view.title },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box {
                            Icon(
                                view.icon,
                                size = 25.dp,
                                color = tint,
                                strokeWidth = 1.6f,
                            )
                            if (view == View.Inbox && pendingCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(start = 14.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(colors.red),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (pendingCount > 99) "99+" else pendingCount.toString(),
                                        style = AppTheme.typography.min,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Text(
                            text = view.title,
                            style = AppTheme.typography.min,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
            tint = colors.navBg,
            blurRadius = 28,
            content = { bar() },
        )
    } else {
        Box(modifier.background(colors.navBg)) { bar() }
    }
}

/** The round add button, 51dp with a 17dp radius, sitting above the nav bar. */
@Composable
fun AddFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(com.dompetjatah.app.ui.theme.Motion.press), label = "fab")
    Box(
        modifier = modifier
            .scale(scale)
            .size(52.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(colors.green)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                )
            }
            .semantics { contentDescription = "Catat transaksi" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcon.Plus, size = 24.dp, color = colors.actionInk)
    }
}

/**
 * Swipe left/right to change page, outside the calendar card.
 *
 * The gesture is claimed only after a clearly horizontal move, so vertical
 * scrolling and taps keep working.
 */
fun Modifier.pageSwipe(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    minDistance: Float = 72f,
): Modifier = this.pointerInput(onSwipeLeft, onSwipeRight) {
    var dx = 0f
    var claimed = false
    detectHorizontalDragGestures(
        onDragStart = { dx = 0f; claimed = false },
        onHorizontalDrag = { change, amount ->
            dx += amount
            if (!claimed && abs(dx) > 24f) claimed = true
            if (claimed) change.consume()
        },
        onDragEnd = {
            if (claimed && abs(dx) >= minDistance) {
                if (dx < 0) onSwipeLeft() else onSwipeRight()
            }
            dx = 0f
            claimed = false
        },
        onDragCancel = { dx = 0f; claimed = false },
    )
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
) {
    val colors = AppTheme.colors
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = { if (it.length <= maxLength) onValueChange(it) },
        singleLine = singleLine,
        textStyle = AppTheme.typography.body.copy(color = colors.ink),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.green),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(Radius.small))
            .background(colors.field)
            .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.small))
            .padding(horizontal = Spacing.s3),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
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
) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (large) 64.dp else 48.dp)
            .clip(RoundedCornerShape(Radius.small))
            .background(colors.field)
            .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.small))
            .padding(horizontal = Spacing.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Rp",
            style = if (large) typography.title else typography.body,
            color = colors.text2,
        )
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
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
            modifier = Modifier
                .weight(1f)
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
