package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.components.Eyebrow
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        var dragY by remember { mutableStateOf(0f) }
        val animatedY by androidx.compose.animation.core.animateFloatAsState(
            dragY,
            androidx.compose.animation.core.tween(160),
            label = "sheet",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .offset { androidx.compose.ui.unit.IntOffset(0, animatedY.roundToInt()) }
                .clip(RoundedCornerShape(Radius.sheet))
                .background(colors.field),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.s5),
            ) {
                // Grabber: drawing it says "this sheet slides", the same affordance
                // the web app had. Dragging it more than 120 dp dismisses.
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = Spacing.s4)
                        .width(36.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(colors.fieldLine)
                        .pointerInput(onDismiss) {
                            var dy = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dy = 0f },
                                onVerticalDrag = { change, amount ->
                                    if (amount > 0) {
                                        dy += amount
                                        dragY = dy
                                        change.consume()
                                    }
                                },
                                onDragEnd = {
                                    if (dy > 120f) onDismiss() else dragY = 0f
                                },
                                onDragCancel = { dragY = 0f },
                            )
                        },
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
                content()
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
            .clickable(role = Role.Button, onClick = onClick),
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
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, size = 17.dp, color = tint)
    }
}
