package com.dompetjatah.app.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import com.dompetjatah.app.ui.components.LocalHazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.components.Eyebrow
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import com.dompetjatah.app.ui.components.pressClickable

/** Set by the sheet host so one sheet can play its exit animation before leaving the tree. */
val LocalSheetVisible = compositionLocalOf { true }

private val DISMISS_DISTANCE = 120.dp
/** dp/s; converted to px/s so a flick threshold feels the same at any density. */
private val DISMISS_VELOCITY = 800f


/**
 * The one sheet shell every dialog uses, replacing `modalShell()`.
 *
 * Visual contract unchanged: eyebrow, title, close button, then content, with a
 * scroll area for long settings. Tapping the scrim or pressing Back dismisses,
 * which is what `closeModal()` did.
 */
@Composable
fun SheetScaffold(
    title: String,
    eyebrow: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AppTheme.colors
    val visible = LocalSheetVisible.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    var dragY by remember { mutableStateOf(0f) }
    val dismissDistance = with(density) { DISMISS_DISTANCE.toPx() }
    val dismissVelocity = DISMISS_VELOCITY * density.density

    BackHandler(enabled = visible) { onDismiss() }

    LaunchedEffect(visible) {
        if (visible) dragY = 0f
    }

    fun settle(velocityY: Float) {
        val reduceNow = reduce
        if (dragY > dismissDistance || velocityY > dismissVelocity) {
            onDismiss()
            return
        }
        if (dragY <= 0f) return
        val start = dragY
        if (reduceNow) {
            dragY = 0f
            return
        }
        scope.launch {
            Animatable(start).animateTo(0f, Motion.sheetSpring) { dragY = value }
        }
    }
    Box(Modifier.fillMaxSize().semantics { paneTitle = title }) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motionDuration(Motion.fast, reduce))),
            exit = fadeOut(tween(motionDuration(Motion.sheetOut, reduce))),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.overlay)
                    .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                    .clearAndSetSemantics { },
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            enter = slideInVertically(tween(motionDuration(Motion.sheetIn, reduce), easing = Motion.easeOut)) { it } +
                fadeIn(tween(Motion.sheetIn)),
            exit = slideOutVertically(tween(motionDuration(Motion.sheetOut, reduce))) { it } + fadeOut(tween(motionDuration(Motion.sheetOut, reduce))),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val maxSheetHeight = maxHeight * 0.92f
                val haze = LocalHazeState.current
                val sheetShape = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight)
                        .graphicsLayer { translationY = dragY }
                        .then(
                            if (haze != null) {
                                Modifier
                                    .clip(sheetShape)
                                    .hazeEffect(
                                        state = haze,
                                        style = HazeStyle(
                                            backgroundColor = colors.field,
                                            tint = HazeTint(colors.field.copy(alpha = 0.86f)),
                                            blurRadius = 26.dp,
                                            noiseFactor = 0.03f,
                                        ),
                                    )
                                    .border(
                                        0.5.dp,
                                        Brush.verticalGradient(
                                            listOf(colors.field.copy(alpha = 0.95f), colors.field.copy(alpha = 0.1f)),
                                        ),
                                        sheetShape,
                                    )
                            } else {
                                Modifier
                                    .clip(sheetShape)
                                    .background(colors.field)
                            },
                        )
                        .navigationBarsPadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(dismissDistance) {
                                sheetDrag(
                                    onDrag = { delta -> dragY = (dragY + delta).coerceAtLeast(0f) },

                                    onEnd = { velocity -> settle(velocity) },
                                )
                            }
                            .padding(horizontal = Spacing.s5)
                            .padding(top = Spacing.s2),
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = Spacing.s4)
                                .width(36.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(Radius.pill))
                                .background(colors.fieldLine),
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Eyebrow(eyebrow)
                                Spacer(Modifier.height(Spacing.s1))
                                Text(
                                    title,
                                    style = AppTheme.typography.title,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink,
                                    letterSpacing = (-0.5).sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(Radius.control))
                                    .clickable(role = Role.Button, onClick = onDismiss)
                                    .semantics { contentDescription = "Tutup" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(AppIcon.Close, size = 20.dp, color = colors.text3)
                            }
                        }
                        Spacer(Modifier.height(Spacing.s4))
                    }
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .pointerInput(scrollState, dismissDistance) {
                                sheetDrag(
                                    canStart = { scrollState.value == 0 },
                                    pass = PointerEventPass.Initial,
                                    onDrag = { delta -> dragY = (dragY + delta).coerceAtLeast(0f) },

                                    onEnd = { velocity -> settle(velocity) },
                                )
                            }
                            .verticalScroll(scrollState, overscrollEffect = null)
                            .padding(horizontal = Spacing.s5)
                            .padding(bottom = Spacing.s5),
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Vertical drag that only claims downward movement, so a scroll area keeps
 * owning its own gesture until it reaches the top.
 */
private suspend fun PointerInputScope.sheetDrag(
    canStart: () -> Boolean = { true },
    pass: PointerEventPass = PointerEventPass.Main,
    onDrag: (Float) -> Unit,
    onEnd: (Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
        if (!canStart()) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, Offset(0f, down.position.y))
        var dy = 0f
        var dragging = false
        while (true) {
            val event = awaitPointerEvent(pass)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (dragging) onEnd(tracker.calculateVelocity().y)
                break
            }
            val delta = change.positionChange().y
            tracker.addPosition(change.uptimeMillis, Offset(0f, change.position.y))
            if (!dragging) {
                if (!canStart()) break
                dy += delta
                if (dy > viewConfiguration.touchSlop) dragging = true
                else if (dy < -viewConfiguration.touchSlop) break
            }
            if (dragging) {
                change.consume()
                onDrag(delta)
            }
        }
    }
}

@Composable
fun SheetActions(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Spacing.s2),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        content()
    }
}

@Composable
fun SheetSection(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(vertical = Spacing.s2)) {
        if (title != null) {
            Text(
                title.uppercase(),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.text2,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(Spacing.s2))
        }
        content()
    }
}

@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s2), content = content)
}

@Composable
fun SheetNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth(),
        style = AppTheme.typography.foot,
        color = AppTheme.colors.text4,
    )
}

@Composable
fun SettingsRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    value: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        leading?.invoke()
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.foot,
            color = AppTheme.colors.text2,
        )
        value?.invoke()
    }
}

/** A "manage row": name, optional detail lines, then trailing actions. */
@Composable
fun ManageRow(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .padding(vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = AppTheme.typography.body,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
            )
            if (detail != null) {
                Spacer(Modifier.height(Spacing.s1))
                Text(detail, style = AppTheme.typography.foot, color = colors.text3)
            }
        }
        badge?.invoke()
        actions()
    }
}

@Composable
fun RowIconButton(
    icon: AppIcon,
    label: String,
    tint: Color = AppTheme.colors.text3,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, size = 17.dp, color = tint)
    }
}