package com.dompetjatah.app.ui.sheets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.border
import com.dompetjatah.app.ui.components.rememberHaptic
import com.dompetjatah.app.ui.components.Haptic
import com.dompetjatah.app.ui.components.pressScale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.domain.DEFAULT_GREETING_FOOTER
import com.dompetjatah.app.domain.DEFAULT_GREETING_HEADER
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.AutoCaptureUi
import com.dompetjatah.app.ui.CAPTURE_PROVIDERS
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.ToggleSwitch
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlinx.coroutines.flow.filter

/**
 * KONFIRMASI: destructive prompts as an iOS-style action sheet.
 * Title, message, a grouped destructive/primary action, then Cancel apart.
 */
@Composable
fun ConfirmationSheet(sheet: Sheet.Confirmation, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = AppTheme.colors
    val haptic = rememberHaptic()
    SheetScaffold(sheet.title, "KONFIRMASI", onDismiss = onDismiss) {
        Text(
            sheet.message,
            modifier = Modifier.fillMaxWidth(),
            style = AppTheme.typography.foot,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s5))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.surface2),
        ) {
            ActionSheetButton(
                label = sheet.confirmLabel,
                ink = if (sheet.danger) colors.red else colors.green,
                bold = true,
            ) {
                haptic.performHapticFeedback(Haptic.confirm)
                onConfirm()
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.surface2),
        ) {
            ActionSheetButton(label = "Batal", ink = colors.ink, bold = false, onClick = {
                haptic.performHapticFeedback(Haptic.tap)
                onDismiss()
            })
        }
        Spacer(Modifier.height(Spacing.s2))
    }
}

@Composable
private fun ActionSheetButton(
    label: String,
    ink: Color,
    bold: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .pressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = ink,
            textAlign = TextAlign.Center,
        )
    }
}

/** Teks sambutan, ported from `renderGreetingModal`. */
@Composable
fun GreetingSheet(
    state: com.dompetjatah.app.domain.AppState,
    onDismiss: () -> Unit,
    onSave: (header: String, footer: String) -> Unit,
    onReset: () -> Unit,
) {
    var header by rememberSaveable { mutableStateOf(state.greeting.header) }
    var footer by rememberSaveable { mutableStateOf(state.greeting.footer) }

    SheetScaffold("Teks sambutan", "BERANDA", onDismiss = onDismiss) {
        FieldLabel("Header")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(header, { header = it }, placeholder = DEFAULT_GREETING_HEADER, maxLength = 60)
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel("Footer")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(footer, { footer = it }, placeholder = DEFAULT_GREETING_FOOTER, maxLength = 120)
        Spacer(Modifier.height(Spacing.s2))
        Text(
            "Kosongkan untuk memakai teks default.",
            style = AppTheme.typography.foot,
            color = AppTheme.colors.text4,
        )
        Spacer(Modifier.height(Spacing.s5))
        SheetActions {
            OutlineButton("Kembalikan ke default", onReset, Modifier.weight(1f))
            PrimaryButton("Simpan", { onSave(header, footer) }, Modifier.weight(1f))
        }
    }
}

/**
 * Backup catatan, ported from `renderBackupModal`.
 *
 * Summary first (counts, range, wallets), then the two actions. Restore reads
 * the file, validates it, and only then asks for confirmation.
 */
@Composable
fun BackupSheet(
    state: com.dompetjatah.app.domain.AppState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onPickFile: () -> Unit,
) {
    val colors = AppTheme.colors
    val summary = Backup.summary(state)
    val total = summary.total
    val range = if (summary.firstDate == summary.lastDate) {
        summary.firstDate
    } else {
        "${summary.firstDate} \u2013 ${summary.lastDate}"
    }

    SheetScaffold("Backup catatan", "BACKUP", onDismiss = onDismiss) {
        SheetSection("Isi backup") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Jumlah catatan", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text3)
                Text(
                    Money.group(total.toLong()),
                    style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                )
            }
            if (total > 0) {
                Spacer(Modifier.height(Spacing.s2))
                val reduce = LocalReduceMotion.current
                var grown by remember { mutableStateOf(false) }
                LaunchedEffect(total) { grown = true }
                Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
                    var index = 0
                    for ((count, tint) in listOf(
                        summary.expense to colors.text3,
                        summary.income to colors.green,
                        summary.transfer to colors.blue,
                    )) {
                        if (count > 0) {
                            val delay = index * 60
                            val fraction by animateFloatAsState(
                                targetValue = if (grown) 1f else 0f,
                                animationSpec = tween(
                                    durationMillis = motionDuration(Motion.base, reduce),
                                    delayMillis = motionDuration(delay, reduce),
                                    easing = Motion.easeOut,
                                ),
                                label = "backupSeg$index",
                            )
                            Box(
                                Modifier
                                    .weight(count.toFloat())
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .graphicsLayer {
                                        scaleX = fraction
                                        alpha = fraction
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .background(tint),
                            )
                            index += 1
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.s2))
            BackupTypeRow("Pengeluaran", summary.expense, colors.text3)
            BackupTypeRow("Pemasukan", summary.income, colors.green)
            BackupTypeRow("Transfer", summary.transfer, colors.blue)
            Spacer(Modifier.height(Spacing.s2))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Rentang tanggal", style = AppTheme.typography.foot, color = colors.text3)
                Spacer(Modifier.weight(1f))
                Text(range, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.text2)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Dompet", style = AppTheme.typography.foot, color = colors.text3)
                Spacer(Modifier.weight(1f))
                Text(
                    summary.walletCount.toString(),
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text2,
                )
            }
        }

        SheetSection("Simpan dan pulihkan") {
            PrimaryButton("Unduh file backup", onDownload)
            Spacer(Modifier.height(Spacing.s2))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(colors.field)
                    .clickable(role = Role.Button, onClick = onPickFile)
                    .padding(Spacing.s3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.greenPale),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcon.Arrow, size = 18.dp, color = colors.green)
                }
                Column(Modifier.weight(1f)) {
                    Text("Pulihkan dari file", style = AppTheme.typography.sub, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        "Pilih file .json hasil backup sebelumnya.",
                        style = AppTheme.typography.foot,
                        color = colors.text3,
                    )
                }
            }
            SheetNote("Memulihkan akan mengganti catatan yang ada sekarang. Simpan file backup di tempat yang aman.")
        }
    }
}

@Composable
private fun BackupTypeRow(label: String, count: Int, tint: Color) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(tint))
        Text(label, modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text3)
        Text(
            count.toString(),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.text2,
        )
    }
}

/**
 * The custom time picker, ported from `renderTimePicker`.
 *
 * Two snapping columns, four presets, and the same "Pakai HH:mm" primary action.
 * Placed inside the Atur sheet, which is where the web app rendered it.
 */
@Composable
fun TimePickerPanel(
    time: String,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = AppTheme.colors
    val (hour, minute) = Dates.parseTime(time) ?: (0 to 0)
    // Seeded once, when the picker opens. Later values only move a wheel when they
    // came from somewhere else, never while a finger is on it.
    val hours = rememberLazyListState(hour)
    val minutes = rememberLazyListState(minute)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(colors.surface2)
            .padding(Spacing.s3),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                time,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Text("WIB", style = AppTheme.typography.foot, color = colors.muted)
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            TimeColumn("Jam", 24, hour, hours, onHour, Modifier.weight(1f))
            TimeColumn("Menit", 60, minute, minutes, onMinute, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
            for (preset in listOf("06:00", "12:00", "18:00", "21:00")) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(Radius.small))
                        .background(colors.field)
                        .clickable {
                            Dates.parseTime(preset)?.let { (presetHour, presetMinute) ->
                                onHour(presetHour)
                                onMinute(presetMinute)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(preset, style = AppTheme.typography.foot, color = colors.text2)
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        SheetActions {
            OutlineButton("Batal", onCancel, Modifier.weight(1f))
            PrimaryButton("Pakai $time", onClick = {
                // A wheel may still be coasting: what is centred is what gets saved.
                if (hours.isScrollInProgress) onHour(hours.centred(24))
                if (minutes.isScrollInProgress) onMinute(minutes.centred(60))
                onConfirm()
            }, modifier = Modifier.weight(1f))
        }
    }
}

/** The row under the marker, also between two snaps. */
private fun LazyListState.centred(count: Int): Int {
    val row = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return firstVisibleItemIndex
    return (firstVisibleItemIndex + if (firstVisibleItemScrollOffset > row / 2) 1 else 0).coerceIn(0, count - 1)
}

/** Keeps a wheel's leftover scroll at 00 or 59 from dragging the sheet behind it. */
private val keepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

@Composable
private fun TimeColumn(
    label: String,
    count: Int,
    index: Int,
    state: LazyListState,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val rowHeight = 48.dp
    val current by rememberUpdatedState(index)
    val pick by rememberUpdatedState(onPick)

    // Which tap or preset is moving the wheel; null while only the finger does.
    val mover = remember { arrayOfNulls<Any>(1) }

    // A tap or a preset moves the wheel; a wheel that is being turned is left alone.
    LaunchedEffect(index) {
        if (state.isScrollInProgress && mover[0] == null) return@LaunchedEffect
        if (state.firstVisibleItemIndex == index && state.firstVisibleItemScrollOffset == 0) return@LaunchedEffect
        val self = Any()
        mover[0] = self
        try {
            if (reduce) state.scrollToItem(index) else state.animateScrollToItem(index)
        } finally {
            if (mover[0] === self) mover[0] = null
        }
    }
    // The snap fling has finished: report the row it stopped on.
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .filter { !it && mover[0] == null }
            .collect {
                val settled = state.centred(count)
                if (settled != current) pick(settled)
            }
    }
    Column(modifier) {
        Text(label, style = AppTheme.typography.foot, color = colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Box(
            Modifier
                .fillMaxWidth()
                .height(rowHeight * 3)
                .clip(RoundedCornerShape(Radius.small))
                .background(colors.field),
        ) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxWidth().height(rowHeight * 3).nestedScroll(keepScroll),
                horizontalAlignment = Alignment.CenterHorizontally,
                flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
                contentPadding = PaddingValues(vertical = rowHeight),
            ) {
                items(count) { value ->
                    val text = String.format(java.util.Locale.US, "%02d", value)
                    val active = value == index
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text,
                            style = AppTheme.typography.body.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) colors.green else colors.text2,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .align(Alignment.Center)
                    .border(0.5.dp, colors.greenLine, RoundedCornerShape(Radius.small)),
            )
        }
    }
}

/**
 * Notifikasi dipantau, ported from `renderAutoCaptureSettings`.
 *
 * Same permission block, same app list, same battery hint, same privacy switch.
 */
@Composable
fun AutoCaptureSettingsSheet(
    auto: AutoCaptureUi,
    onDismiss: () -> Unit,
    onOpenPermission: () -> Unit,
    onToggleApp: (String) -> Unit,
    onToggleRaw: (Boolean) -> Unit,
    onOpenBattery: () -> Unit,
    onOpenInbox: () -> Unit,
    onDeletePending: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AppTheme.colors
    val granted = auto.permissionGranted

    SheetScaffold("Notifikasi dipantau", "PENGATURAN", onDismiss = onDismiss) {
        SheetSection("Akses notifikasi") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Status izin", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                Text(
                    if (granted) "Sudah diizinkan" else "Belum diizinkan",
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) colors.green else colors.warnInk,
                )
            }
            SettingsActionButton(
                if (granted) "Kelola akses notifikasi" else "Aktifkan akses notifikasi",
                onOpenPermission,
                Modifier.fillMaxWidth(),
            )
            SheetNote("${auto.pendingCount} transaksi menunggu konfirmasi.")
            SettingsActionButton("Buka kotak konfirmasi", onOpenInbox, Modifier.fillMaxWidth())
        }

        SheetSection("Aplikasi dipantau") {
            for (app in auto.apps) {
                val provider = CAPTURE_PROVIDERS.firstOrNull { it.packageName == app.packageName }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                ) {
                    Text(
                        provider?.label ?: app.label,
                        modifier = Modifier.weight(1f),
                        style = AppTheme.typography.foot,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                    ToggleSwitch(app.enabled, { onToggleApp(app.packageName) })
                }
            }
        }

        SheetSection("Daya tahan baterai") {
            SheetNote(
                "Beberapa ponsel menghentikan aplikasi di latar belakang. Jika transaksi tidak " +
                    "muncul, izinkan Dompet Jatah berjalan tanpa batas baterai.",
            )
            Spacer(Modifier.height(Spacing.s1))
            SettingsActionButton("Panduan baterai", onOpenBattery, Modifier.fillMaxWidth())
        }

        SheetSection("Privasi") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Simpan teks notifikasi mentah",
                    modifier = Modifier.weight(1f),
                    style = AppTheme.typography.foot,
                    color = colors.text2,
                )
                ToggleSwitch(auto.rawLogging, { onToggleRaw(!auto.rawLogging) })
            }
            SheetNote(
                "Mati secara default. Jika dinyalakan, teks disimpan maksimal 30 hari untuk " +
                    "membantu pemeriksaan.",
            )
        }

        Spacer(Modifier.height(Spacing.s3))
        if (auto.pendingCount > 0) {
            DangerButton(
                "Hapus semua transaksi menunggu",
                onDeletePending,
                Modifier.fillMaxWidth(),
                leading = { Icon(AppIcon.Trash, size = 17.dp, color = colors.red) },
            )
            Spacer(Modifier.height(Spacing.s2))
        }
        OutlineButton("Kembali", onBack, Modifier.fillMaxWidth())
    }
}
