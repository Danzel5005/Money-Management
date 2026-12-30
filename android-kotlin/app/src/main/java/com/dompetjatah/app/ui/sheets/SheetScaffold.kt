package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import com.dompetjatah.app.ui.components.LocalHazeState
import com.dompetjatah.app.ui.components.glassPanelModifier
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.AppLayout
import com.dompetjatah.app.ui.LocalAppLayout
import com.dompetjatah.app.ui.Icon
import androidx.compose.ui.semantics.heading
import com.dompetjatah.app.ui.components.DragHold
import com.dompetjatah.app.ui.components.LocalDragHold
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalColors
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.onGlass
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import com.dompetjatah.app.ui.components.pressClickable

/**
 * How open the sheet is, 0 to 1, owned by the sheet host. One value drives the
 * slide and the scrim, and it survives moving from one sheet to another, so only
 * the first sheet slides up.
 */
val LocalSheetProgress = compositionLocalOf<() -> Float> { { 1f } }

/** Set by the sheet host so one sheet can play its exit animation before leaving the tree. */
val LocalSheetVisible = compositionLocalOf { true }

/** True while rendering inside a sheet, where a nested glass effect would be glass-on-glass. */
val LocalInsideSheet = compositionLocalOf { false }

/** A little below the middle, closer to the thumb. */
private val LOW_CENTER = BiasAlignment(0f, 0.4f)

private val DISMISS_DISTANCE = 120.dp
/** dp/s; converted to px/s so a flick threshold feels the same at any density. */
private val DISMISS_VELOCITY = 800f


/**
 * The one sheet shell every dialog uses, replacing `modalShell()`.
 *
 * Title and close button, then content, with a scroll area for long settings.
 * Tapping the scrim or pressing Back dismisses, which is what `closeModal()` did.
 */
@Composable
fun SheetScaffold(
    title: String,
    onDismiss: () -> Unit,
    /** A card in the middle of the screen instead of a sheet from the bottom. */
    centered: Boolean = false,
    /** Shows a back button before the title; the phone's Back does the same. */
    onBack: (() -> Unit)? = null,
    /** A list that stays on the left of [content], for wide screens. */
    side: (@Composable ColumnScope.() -> Unit)? = null,
    /** Each page scrolls on its own, from the top. */
    page: Any? = null,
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

    BackHandler(enabled = visible) { if (onBack != null) onBack() else onDismiss() }

    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(visible) {
        // The keyboard leaves with the sheet instead of staying over the page.
        if (visible) dragY = 0f else keyboard?.hide()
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
    val progress = LocalSheetProgress.current
    // Landscape phones centre the sheet as a card, like the web's modal there.
    val landscape = LocalAppLayout.current.landscape
    @Suppress("NAME_SHADOWING") val centered = centered || landscape
    val sheetShape = if (centered) RoundedCornerShape(Radius.sheet) else RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    Box(
        Modifier
            .fillMaxSize()
            .semantics { paneTitle = title }
            .pointerInput(visible) {
                if (visible) return@pointerInput
                // On its way out: a second tap on "Simpan" must not save a second time.
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress() }
                .background(colors.overlay)
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                .clearAndSetSemantics { },
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        landscape -> Modifier.windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                        // The app already pads for the keyboard, so only bars and cutouts are left.
                        centered -> Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                            .padding(horizontal = Spacing.s4)
                        else -> Modifier
                    },
                ),
            contentAlignment = when {
                landscape || side != null -> Alignment.Center
                centered -> LOW_CENTER
                else -> Alignment.BottomCenter
            },
        ) {
            val maxSheetHeight = if (centered) maxHeight - Spacing.s4 else maxHeight * 0.92f
            val hostHeight = constraints.maxHeight
            CompositionLocalProvider(LocalColors provides colors.onGlass()) {
                val colors = AppTheme.colors
                Column(
                    modifier = Modifier
                        .then(if (centered) Modifier.widthIn(max = if (side != null) AppLayout.widePanelMaxWidth else AppLayout.sheetMaxWidth) else Modifier)
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight)
                        .graphicsLayer {
                            val shown = progress()
                            if (reduce) {
                                alpha = shown
                                translationY = dragY
                            } else {
                                // Off screen at 0; leaves from wherever the finger let go.
                                val hidden = if (centered) (hostHeight + size.height) / 2f + 48.dp.toPx() else size.height
                                translationY = dragY + (hidden - dragY).coerceAtLeast(0f) * (1f - shown)
                            }
                        }
                        .then(glassPanelModifier(haze = LocalHazeState.current, shape = sheetShape, tint = colors.field, blurRadius = 26))
                        .then(if (centered) Modifier else Modifier.navigationBarsPadding()),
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
                            if (onBack != null) {
                                Box(
                                    modifier = Modifier
                                        // The arrow, not its touch area, lines up with the text below.
                                        .offset(x = (-14).dp)
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(Radius.control))
                                        .clickable(role = Role.Button, onClick = onBack)
                                        .semantics { contentDescription = t("Kembali") },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(AppIcon.Left, size = 20.dp, color = colors.ink)
                                }
                            }
                            Column(Modifier.weight(1f).offset(x = if (onBack != null) (-10).dp else 0.dp)) {
                                Text(
                                    title,
                                    // Lines a one-line title up with the close button.
                                    modifier = Modifier.padding(top = Spacing.s2).semantics { heading() },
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
                                    .semantics { contentDescription = t("Tutup") },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(AppIcon.Close, size = 20.dp, color = colors.text3)
                            }
                        }
                        Spacer(Modifier.height(Spacing.s4))
                    }
                    val scrollState = key(page) { rememberScrollState() }
                    val hold = remember { DragHold() }
                    // With a list beside it the window keeps its height from page to page.
                    Row(Modifier.fillMaxWidth().weight(1f, fill = side != null)) {
                    if (side != null) {
                        Column(
                            Modifier
                                .width(AppLayout.widePanelList)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                                .padding(start = Spacing.s3, bottom = Spacing.s5),
                            content = side,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .pointerInput(scrollState, dismissDistance) {
                                sheetDrag(
                                    canStart = { scrollState.value == 0 && !hold.held },
                                    pass = PointerEventPass.Initial,
                                    onDrag = { delta -> dragY = (dragY + delta).coerceAtLeast(0f) },

                                    onEnd = { velocity -> settle(velocity) },
                                )
                            }
                            .verticalScroll(scrollState, overscrollEffect = null)
                            .padding(horizontal = Spacing.s5)
                            .padding(bottom = Spacing.s5),
                    ) {
                        CompositionLocalProvider(LocalDragHold provides hold) { content() }
                    }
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
        // The sheet moves under the finger, so local positions stand still: the
        // fling speed has to come from the distance travelled.
        var travelled = 0f
        tracker.addPosition(down.uptimeMillis, Offset.Zero)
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
            travelled += delta
            tracker.addPosition(change.uptimeMillis, Offset(0f, travelled))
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

/** Buttons side by side in equal widths, or stacked when large text would break a word in one. */
@Composable
fun SheetActions(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier.fillMaxWidth().padding(top = Spacing.s2)) { buttons, constraints ->
        val gap = Spacing.s2.roundToPx()
        val column = (constraints.maxWidth - gap * (buttons.size - 1)) / buttons.size.coerceAtLeast(1)
        val stacked = buttons.any { it.minIntrinsicWidth(Constraints.Infinity) > column }
        val width = if (stacked) constraints.maxWidth else column
        val placed = buttons.map { it.measure(Constraints.fixedWidth(width)) }
        val height = if (stacked) placed.sumOf { it.height } + gap * (placed.size - 1) else placed.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, height) {
            var offset = 0
            for (button in placed) {
                if (stacked) button.placeRelative(0, offset) else button.placeRelative(offset, 0)
                offset += gap + if (stacked) button.height else width
            }
        }
    }
}

@Composable
fun SheetSection(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // More room between groups than inside one, so Pengaturan reads as sections.
    Column(modifier.fillMaxWidth().padding(bottom = Spacing.s6)) {
        if (title != null) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.ink,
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

/**
 * A "manage row": name, optional detail lines, then trailing actions. The badge
 * moves under the text when the row is too narrow to keep names whole.
 */
@Composable
fun ManageRow(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val colors = AppTheme.colors
    BoxWithConstraints(modifier.fillMaxWidth()) {
    val stacked = maxWidth < 320.dp * LocalDensity.current.fontScale
    Row(
        modifier = Modifier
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
            if (stacked && badge != null) {
                Spacer(Modifier.height(Spacing.s1))
                badge()
            }
        }
        if (!stacked) badge?.invoke()
        actions()
    }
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