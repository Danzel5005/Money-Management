package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.motionDuration
import kotlin.math.abs

/** The logo tile and the two-tone name, shared by the top bar and the sidebar. */
@Composable
fun BrandMark(showName: Boolean, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(29.dp).clip(RoundedCornerShape(Radius.small)).background(colors.green),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcon.Wallet, size = 18.dp, color = Color.White)
        }
        if (showName) {
            Spacer(Modifier.width(Spacing.s2))
            for ((part, ink) in listOf("Dompet " to colors.ink, "DEN" to colors.green)) {
                Text(
                    part,
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.ExtraBold,
                    color = ink,
                    letterSpacing = (-0.7).sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Wide-landscape navigation, ported from `.sidebar`: swipe left to keep only the
 * icons, swipe right to bring the names back. Solid on purpose, nothing scrolls
 * underneath it, so glass would have nothing to blur.
 */
@Composable
fun Sidebar(
    current: View,
    pendingCount: Int,
    icons: Map<View, CustomNavIcon>,
    collapsed: Boolean,
    width: Dp,
    onSelect: (View) -> Unit,
    onCollapse: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val isCollapsed by rememberUpdatedState(collapsed)
    val collapse by rememberUpdatedState(onCollapse)
    Box(
        modifier
            .fillMaxHeight()
            .background(colors.surface)
            .drawBehind {
                drawLine(colors.line, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
            }
            .pointerInput(Unit) {
                // Initial pass: the swipe wins over the buttons it starts on.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial)
                            .changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val moved = change.position - down.position
                        if (abs(moved.x) < 56.dp.toPx() || abs(moved.x) < abs(moved.y) * 1.5f) continue
                        change.consume()
                        val next = moved.x < 0f
                        if (next != isCollapsed) collapse(next)
                        break
                    }
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(if (collapsed) t("Perluas menu") else t("Ciutkan menu")) {
                        onCollapse(!collapsed)
                        true
                    },
                )
            }
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
            ),
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = Spacing.s5),
            horizontalAlignment = if (collapsed) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(Spacing.s1),
        ) {
            BrandMark(showName = !collapsed, modifier = Modifier.padding(start = if (collapsed) 0.dp else Spacing.s2))
            Spacer(Modifier.height(Spacing.s4))
            if (!collapsed) Eyebrow("Menu", Modifier.padding(start = Spacing.s3, bottom = Spacing.s1))
            for (view in View.entries) {
                val active = view == current
                val ink by animateColorAsState(
                    if (active) colors.green else colors.text3,
                    tween(motionDuration(Motion.fast, reduce)),
                    label = "sideInk",
                )
                val label = navLabel(view, pendingCount)
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .then(if (collapsed) Modifier.width(48.dp) else Modifier.fillMaxWidth())
                        .height(48.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .background(if (active) colors.greenPale else Color.Transparent)
                        .focusRing(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(view) }
                        .semantics {
                            contentDescription = label
                            selected = active
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        Spacing.s3,
                        if (collapsed) Alignment.CenterHorizontally else Alignment.Start,
                    ),
                ) {
                    if (!collapsed) Spacer(Modifier.width(Spacing.s1))
                    Box {
                        NavIcon(view, icons[view], active, ink, 22.dp)
                        if (view == View.Inbox) NavBadge(pendingCount)
                    }
                    if (!collapsed) {
                        Text(
                            view.title,
                            style = AppTheme.typography.sub,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** What a screen reader says for a tab, badge included. */
fun navLabel(view: View, pendingCount: Int): String =
    if (view == View.Inbox && pendingCount > 0) t("{0}, {1} menunggu", view.title, pendingCount) else view.title
