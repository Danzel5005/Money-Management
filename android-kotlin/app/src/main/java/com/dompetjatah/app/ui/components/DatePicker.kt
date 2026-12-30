package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.LocalAppLayout
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalColors
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.UnscaledMotion
import com.dompetjatah.app.ui.theme.onGlass
import java.util.Calendar
import kotlinx.coroutines.withContext

/** The shell's slot above every sheet; a popup drawn here blurs the page, not the sheet. */
val LocalOverlay = compositionLocalOf<MutableState<(@Composable () -> Unit)?>> {
    error("The shell provides the overlay slot")
}

/**
 * A date as a button: shows "17 Desember 2026" and opens the calendar, never the
 * keyboard. [value], [min] and [max] are `YYYY-MM-DD` keys.
 */
@Composable
fun DateField(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    min: String? = null,
    max: String? = null,
) {
    val colors = AppTheme.colors
    val overlay = LocalOverlay.current
    val focus = LocalFocusManager.current
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = Dates.parseKey(value)?.let { Dates.long(it) } ?: t("Pilih tanggal")
    val choose by rememberUpdatedState(onValue)
    if (open) {
        DisposableEffect(value, min, max) {
            overlay.value = {
                DatePickerPopup(label, value, min, max, onCancel = { open = false }) {
                    open = false
                    choose(it)
                }
            }
            onDispose { overlay.value = null }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.row)
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.field)
            .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.control))
            .clickable(role = Role.Button) {
                focus.clearFocus()
                open = true
            }
            .semantics { contentDescription = t("{0}, {1}, ketuk untuk mengubah", label, shown) }
            .padding(horizontal = Spacing.s3, vertical = Spacing.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Icon(AppIcon.Calendar, size = 17.dp, color = colors.text3)
        Text(
            shown,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.body,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(AppIcon.Chevron, size = 16.dp, color = colors.text3)
    }
}

/** Glass popup over a light scrim; scrolls when a short landscape screen needs it. */
@Composable
private fun DatePickerPopup(
    label: String,
    value: String,
    min: String?,
    max: String?,
    onCancel: () -> Unit,
    onPick: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val landscape = LocalAppLayout.current.landscape
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduce) withContext(UnscaledMotion) { shown.animateTo(1f, tween(Motion.reducedFade)) }
        else shown.animateTo(1f, tween(Motion.fast, easing = Motion.sheetEasing))
    }
    BackHandler { onCancel() }
    Box(Modifier.fillMaxSize().semantics { paneTitle = label }, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shown.value }
                .background(colors.overlay)
                .pointerInput(Unit) { detectTapGestures { onCancel() } }
                .clearAndSetSemantics { },
        )
        CompositionLocalProvider(LocalColors provides colors.onGlass()) {
            Box(
                Modifier
                    .safeDrawingPadding()
                    .padding(Spacing.s4)
                    .widthIn(max = if (landscape) 560.dp else 380.dp)
                    .graphicsLayer {
                        alpha = shown.value
                        if (!reduce) translationY = (1f - shown.value) * 24.dp.toPx()
                    }
                    .then(glassPanelModifier(LocalHazeState.current, RoundedCornerShape(Radius.sheet)))
                    // Keeps taps on the panel's own gaps from reaching the scrim.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.s4),
            ) {
                DatePickerPanel(label, value, min, max, landscape, onCancel, onPick)
            }
        }
    }
}

@Composable
private fun DatePickerPanel(
    label: String,
    value: String,
    min: String?,
    max: String?,
    landscape: Boolean,
    onCancel: () -> Unit,
    onPick: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val today = Dates.key(Dates.now())
    val start = Dates.clampKey(if (Dates.parseKey(value) != null) value else today, min, max)
    var picked by rememberSaveable { mutableStateOf(start) }
    // Months counted from year 0, so stepping is plus or minus one.
    var month by rememberSaveable { mutableIntStateOf(monthIndex(start)) }
    val canPrev = min == null || month > monthIndex(min)
    val canNext = max == null || month < monthIndex(max)
    val prev = { if (canPrev) month -= 1 }
    val next = { if (canNext) month += 1 }
    val todayAllowed = Dates.clampKey(today, min, max) == today

    val summary: @Composable () -> Unit = {
        Column {
            Eyebrow(label)
            Spacer(Modifier.height(Spacing.s1))
            Text(
                Dates.parseKey(picked)?.let { Dates.full(it) } ?: picked,
                style = AppTheme.typography.sub,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
        }
    }
    val actions: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            OutlineButton(t("Hari ini"), onClick = {
                if (todayAllowed) {
                    picked = today
                    month = monthIndex(today)
                }
            }, modifier = Modifier.graphicsLayer { alpha = if (todayAllowed) 1f else 0.4f })
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                OutlineButton(t("Batal"), onCancel, Modifier.weight(1f))
                PrimaryButton(t("Pilih"), { onPick(picked) }, Modifier.weight(1f))
            }
        }
    }
    val grid: @Composable () -> Unit = {
        Column(Modifier.monthSwipe(onPrev = prev, onNext = next)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MonthArrow(AppIcon.Left, t("Bulan sebelumnya"), canPrev, prev)
                Text(
                    Dates.monthLabel(Calendar.getInstance().apply { clear(); set(month / 12, month % 12, 1) }),
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                MonthArrow(AppIcon.Right, t("Bulan berikutnya"), canNext, next)
            }
            MonthGrid(
                month = month,
                onMonth = { month = it },
                range = (min?.let(::monthIndex) ?: ALL_MONTHS.first)..(max?.let(::monthIndex) ?: ALL_MONTHS.last),
                mondayFirst = true,
                rowGap = 0.dp,
            ) { day, key, year, shownMonth, cell ->
                PickerDay(
                    day = day,
                    selected = key == picked,
                    today = key == today,
                    enabled = Dates.clampKey(key, min, max) == key,
                    label = "$day ${Dates.MONTHS_LONG[shownMonth]} $year",
                    compact = landscape,
                    modifier = cell,
                ) { picked = key }
            }
        }
    }
    if (landscape) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            Column(Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(Spacing.s5)) {
                summary()
                actions()
            }
            Box(Modifier.weight(1f)) { grid() }
        }
    } else {
        Column {
            summary()
            Spacer(Modifier.height(Spacing.s2))
            grid()
            Spacer(Modifier.height(Spacing.s3))
            actions()
        }
    }
}

private fun monthIndex(key: String): Int = key.substring(0, 4).toInt() * 12 + key.substring(5, 7).toInt() - 1

@Composable
private fun MonthArrow(icon: AppIcon, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick, enabled = enabled)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, size = 18.dp, color = AppTheme.colors.text2.copy(alpha = if (enabled) 1f else 0.35f))
    }
}

@Composable
private fun PickerDay(
    day: Int,
    selected: Boolean,
    today: Boolean,
    enabled: Boolean,
    label: String,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radius.control)
    Box(
        modifier = modifier
            .height(if (compact) 40.dp else 48.dp)
            .padding(2.dp)
            .clip(shape)
            .background(if (selected) colors.green else colors.field.copy(alpha = 0f))
            .then(if (today && !selected) Modifier.border(1.dp, colors.green, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (today) t("{0}, hari ini", label) else label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(),
            style = AppTheme.typography.sub.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected || today) FontWeight.Bold else FontWeight.Normal,
            color = when {
                selected -> colors.actionInk
                !enabled -> colors.text2.copy(alpha = 0.35f)
                today -> colors.green
                else -> colors.ink
            },
            maxLines = 1,
        )
    }
}
