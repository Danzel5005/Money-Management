package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import android.os.Build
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.autocapture.ListenerHealth
import com.dompetjatah.app.backup.Backup
import com.dompetjatah.app.domain.DEFAULT_GREETING_FOOTER
import com.dompetjatah.app.domain.DEFAULT_GREETING_HEADER
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.backup.BACKUP_DAILY
import com.dompetjatah.app.backup.BACKUP_OFF
import com.dompetjatah.app.backup.BACKUP_WEEKLY
import com.dompetjatah.app.native.Downloads
import com.dompetjatah.app.ui.BackupUi
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.AutoCaptureUi
import com.dompetjatah.app.ui.CAPTURE_PROVIDERS
import com.dompetjatah.app.ui.CaptureActivityRow
import com.dompetjatah.app.ui.ConfirmAction
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.focusRing
import com.dompetjatah.app.ui.components.keepsVerticalScroll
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
fun ConfirmationSheet(sheet: Sheet.Confirmation, onDismiss: () -> Unit, onConfirm: (ConfirmAction) -> Unit) {
    val colors = AppTheme.colors
    val haptic = rememberHaptic()
    SheetScaffold(sheet.title, onDismiss = onDismiss, centered = true) {
        Text(
            sheet.message,
            modifier = Modifier.fillMaxWidth(),
            style = AppTheme.typography.sub,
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
                onConfirm(sheet.action)
            }
            if (sheet.otherLabel != null && sheet.otherAction != null) {
                Hairline()
                ActionSheetButton(sheet.otherLabel, ink = if (sheet.danger) colors.red else colors.green, bold = false) {
                    haptic.performHapticFeedback(Haptic.confirm)
                    onConfirm(sheet.otherAction)
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.surface2),
        ) {
            ActionSheetButton(label = t("Batal"), ink = colors.ink, bold = false, onClick = {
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
            .focusRing(interaction)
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

    SheetScaffold(t("Teks sambutan"), onDismiss = onDismiss, centered = true) {
        FieldLabel(t("Judul"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(header, { header = it }, placeholder = DEFAULT_GREETING_HEADER, maxLength = 60, label = t("Judul sambutan"))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Kalimat di bawahnya"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(footer, { footer = it }, placeholder = DEFAULT_GREETING_FOOTER, maxLength = 120, label = t("Kalimat di bawah judul"))
        Spacer(Modifier.height(Spacing.s2))
        Text(
            t("Kosongkan untuk memakai teks bawaan."),
            style = AppTheme.typography.foot,
            color = AppTheme.colors.text4,
        )
        Spacer(Modifier.height(Spacing.s5))
        SheetActions {
            OutlineButton(t("Pakai bawaan"), onReset, Modifier.weight(1f))
            PrimaryButton(t("Simpan"), { onSave(header, footer) }, Modifier.weight(1f))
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
    backup: BackupUi,
    onSchedule: (String) -> Unit,
    onPassword: () -> Unit,
) {
    val colors = AppTheme.colors
    val summary = Backup.summary(state)
    val total = summary.total
    val range = if (summary.firstDate == summary.lastDate) {
        summary.firstDate
    } else {
        "${summary.firstDate} \u2013 ${summary.lastDate}"
    }

    SheetScaffold(t("Cadangan catatan"), onDismiss = onDismiss) {
        SheetSection(t("Cadangan otomatis")) {
            SegmentedChoice(
                options = listOf(
                    SelectOption(BACKUP_DAILY, t("Harian")),
                    SelectOption(BACKUP_WEEKLY, t("Mingguan")),
                    SelectOption(BACKUP_OFF, t("Mati")),
                ),
                selected = backup.schedule,
                onSelect = onSchedule,
            )
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(
                when {
                    backup.schedule == BACKUP_OFF -> t("Cadangan hanya dibuat saat kamu menyimpannya sendiri.")
                    backup.needsPermission -> t("Belum berjalan karena izin penyimpanan belum diberikan.")
                    backup.failed -> t("Cadangan otomatis terakhir gagal disimpan. Periksa ruang penyimpanan. Cadangan lama tetap ada.")
                    else -> t("Dibuat saat aplikasi dibuka kalau ada perubahan. 7 berkas terbaru disimpan di Download/{0}.", Downloads.FOLDER)
                },
            )
            Dates.parseKey(backup.lastDay.orEmpty())?.let { SheetNote(t("Terakhir: {0}", Dates.long(it))) }
            if (backup.needsPermission && backup.schedule != BACKUP_OFF) {
                Spacer(Modifier.height(Spacing.s2))
                SettingsActionButton(t("Izinkan penyimpanan"), { onSchedule(backup.schedule) }, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(Spacing.s2))
            SwitchRow(t("Kunci dengan kata sandi"), backup.encrypted, onPassword)
            SheetNote(
                if (backup.encrypted) t("Berlaku untuk cadangan otomatis dan manual. Berkas yang dibuat sebelumnya tidak ikut terkunci.")
                else t("Berkas cadangan bisa dibaca siapa saja yang membukanya. Kata sandi menguncinya."),
            )
        }
        SheetSection(t("Isi cadangan")) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Jumlah catatan"), modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text3)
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
            BackupTypeRow(t("Pengeluaran"), summary.expense, colors.text3)
            BackupTypeRow(t("Pemasukan"), summary.income, colors.green)
            BackupTypeRow("Transfer", summary.transfer, colors.blue)
            Spacer(Modifier.height(Spacing.s2))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Rentang tanggal"), style = AppTheme.typography.foot, color = colors.text3)
                Spacer(Modifier.weight(1f))
                Text(range, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.text2)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Dompet"), style = AppTheme.typography.foot, color = colors.text3)
                Spacer(Modifier.weight(1f))
                Text(
                    summary.walletCount.toString(),
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text2,
                )
            }
        }

        SheetSection(t("Simpan dan pulihkan")) {
            PrimaryButton(t("Simpan berkas cadangan"), onDownload)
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
                    Text(t("Pulihkan dari berkas"), style = AppTheme.typography.sub, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        t("Pilih berkas .json hasil cadangan sebelumnya."),
                        style = AppTheme.typography.foot,
                        color = colors.text3,
                    )
                }
            }
            SheetNote(t("Cadangan tersimpan di folder Download/{0} dan bisa dibuka dari pengelola berkas HP.", com.dompetjatah.app.native.Downloads.FOLDER))
            SheetNote(t("Memulihkan akan mengganti catatan yang ada sekarang."))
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
 * Placed inside the Pengaturan sheet, which is where the web app rendered it.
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
                Dates.timeLabel(time),
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
        }
        Spacer(Modifier.height(Spacing.s2))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            TimeColumn(t("Jam"), 24, hour, hours, onHour, Modifier.weight(1f))
            TimeColumn(t("Menit"), 60, minute, minutes, onMinute, Modifier.weight(1f))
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
                        .clickable(role = Role.Button) {
                            Dates.parseTime(preset)?.let { (presetHour, presetMinute) ->
                                onHour(presetHour)
                                onMinute(presetMinute)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(Dates.timeLabel(preset), style = AppTheme.typography.foot, color = colors.text2)
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        SheetActions {
            OutlineButton(t("Batal"), onCancel, Modifier.weight(1f))
            PrimaryButton(t("Pakai {0}", Dates.timeLabel(time)), onClick = {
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
                modifier = Modifier.fillMaxWidth().height(rowHeight * 3).keepsVerticalScroll(),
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
 * Same app list, same battery hint, same privacy switch. The status on top keeps
 * the granted access and the live connection apart.
 */
@Composable
fun AutoCaptureSettingsSheet(
    auto: AutoCaptureUi,
    onDismiss: () -> Unit,
    onOpened: () -> Unit,
    onReconnect: () -> Unit,
    onOpenPermission: () -> Unit,
    onToggleApp: (String) -> Unit,
    onToggleRaw: (Boolean) -> Unit,
    onOpenBattery: () -> Unit,
    onOpenInbox: () -> Unit,
    onDeletePending: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AppTheme.colors
    val currentOnOpened by rememberUpdatedState(onOpened)
    LaunchedEffect(Unit) { currentOnOpened() }

    SheetScaffold(t("Notifikasi dipantau"), onDismiss = onDismiss) {
        SheetSection(t("Akses notifikasi")) {
            ListenerStatusRow(auto.listener)
            Spacer(Modifier.height(Spacing.s2))
            when (auto.listener) {
                ListenerHealth.Status.NO_PERMISSION -> {
                    SheetNote(t("Dompet DEN perlu izin ini untuk membaca notifikasi transaksi."))
                    Spacer(Modifier.height(Spacing.s2))
                    SettingsActionButton(t("Buka pengaturan izin"), onOpenPermission, Modifier.fillMaxWidth())
                }
                ListenerHealth.Status.DISCONNECTED -> {
                    SheetNote(
                        t("Izin sudah aktif, tetapi Android belum menyambungkannya. Jika tetap terputus, ") +
                            t("matikan lalu aktifkan lagi izinnya."),
                    )
                    Spacer(Modifier.height(Spacing.s2))
                    SettingsActionButton(
                        if (auto.reconnecting) t("Menghubungkan…") else t("Hubungkan ulang"),
                        onReconnect,
                        Modifier.fillMaxWidth(),
                        enabled = !auto.reconnecting,
                    )
                    Spacer(Modifier.height(Spacing.s2))
                    SettingsActionButton(t("Kelola akses notifikasi"), onOpenPermission, Modifier.fillMaxWidth())
                }
                ListenerHealth.Status.CONNECTED ->
                    SettingsActionButton(t("Kelola akses notifikasi"), onOpenPermission, Modifier.fillMaxWidth())
            }
            // Android 12 added the choice of notification types to that screen.
            if (Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(Spacing.s2))
                SheetNote(t("Di layar akses notifikasi Android, aktifkan jenis \"Senyap\" agar notifikasi tanpa suara ikut terbaca."))
            }
            Spacer(Modifier.height(Spacing.s4))
            SheetNote(t("{0} transaksi menunggu konfirmasi.", auto.pendingCount))
            Spacer(Modifier.height(Spacing.s2))
            SettingsActionButton(t("Buka Konfirmasi"), onOpenInbox, Modifier.fillMaxWidth())
        }

        SheetSection(t("Aplikasi dipantau")) {
            for (app in auto.apps) {
                val provider = CAPTURE_PROVIDERS.firstOrNull { it.packageName == app.packageName }
                SwitchRow(provider?.label ?: app.label, app.enabled, { onToggleApp(app.packageName) })
            }
            SheetNote(t("Livin' (Gmail) hanya membaca bukti transaksi dari Livin'. Email lain dilewati. Nominalnya sering terpotong di notifikasi Gmail, jadi kamu isi sendiri saat konfirmasi."))
        }

        SheetSection(t("Aktivitas terakhir")) {
            if (auto.activity.isEmpty()) {
                SheetNote(t("Belum ada notifikasi dari aplikasi yang dipantau."))
            } else {
                val now = System.currentTimeMillis()
                for (row in auto.activity) CaptureActivityLine(row, now)
            }
        }

        SheetSection(t("Daya tahan baterai")) {
            SheetNote(
                t("Beberapa HP menghentikan aplikasi di latar belakang. Jika transaksi tidak ") +
                    t("muncul, izinkan Dompet DEN berjalan tanpa batas baterai."),
            )
            Spacer(Modifier.height(Spacing.s2))
            SettingsActionButton(t("Panduan baterai"), onOpenBattery, Modifier.fillMaxWidth())
        }

        SheetSection(t("Privasi")) {
            SwitchRow(t("Simpan teks notifikasi mentah"), auto.rawLogging, { onToggleRaw(!auto.rawLogging) })
            SheetNote(
                t("Mati sejak awal. Jika dinyalakan, teks disimpan maksimal 30 hari untuk ") +
                    t("membantu pemeriksaan."),
            )
        }

        Spacer(Modifier.height(Spacing.s3))
        if (auto.pendingCount > 0) {
            DangerButton(
                t("Hapus semua yang menunggu"),
                onDeletePending,
                Modifier.fillMaxWidth(),
                leading = { Icon(AppIcon.Trash, size = 17.dp, color = colors.red) },
            )
            Spacer(Modifier.height(Spacing.s2))
        }
        OutlineButton(t("Kembali"), onBack, Modifier.fillMaxWidth())
    }
}

/** The words carry the status; the colour only repeats it. */
@Composable
private fun ListenerStatusRow(status: ListenerHealth.Status) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Status", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
        Text(
            when (status) {
                ListenerHealth.Status.CONNECTED -> t("Terhubung")
                ListenerHealth.Status.NO_PERMISSION -> t("Izin belum diberikan")
                ListenerHealth.Status.DISCONNECTED -> t("Terputus")
            },
            style = AppTheme.typography.foot,
            fontWeight = FontWeight.SemiBold,
            color = if (status == ListenerHealth.Status.CONNECTED) colors.green else colors.warnInk,
        )
    }
}

/** App and time on one line, the outcome below, read by TalkBack as one item. */
@Composable
private fun CaptureActivityLine(row: CaptureActivityRow, now: Long) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.s2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.app,
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Text(row.timeLabel(now), style = AppTheme.typography.foot, color = colors.text4)
        }
        Text(row.outcome, style = AppTheme.typography.foot, color = colors.text2)
    }
}

/** Makes the backup password, or asks for it when the chosen file is locked. */
@Composable
fun BackupPasswordSheet(sheet: Sheet.BackupPassword, working: Boolean, onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    val creating = sheet.raw == null
    // Plain remember: a password must not end up in saved state.
    var password by remember(sheet) { mutableStateOf("") }
    var repeated by remember(sheet) { mutableStateOf("") }
    var error by remember(sheet) { mutableStateOf("") }
    SheetScaffold(if (creating) t("Kata sandi cadangan") else t("Buka cadangan"), onDismiss = onDismiss, centered = true) {
        SheetNote(
            if (creating) t("Kata sandi yang lupa tidak bisa dipulihkan. Tanpa kata sandi ini, berkas cadangan tidak bisa dibuka oleh siapa pun, termasuk kamu. Simpan di tempat aman.")
            else t("Berkas ini dikunci. Masukkan kata sandi yang dipakai saat membuatnya."),
        )
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Kata sandi"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(password, { password = it; error = "" }, maxLength = 128, label = t("Kata sandi"), password = true)
        if (creating) {
            Spacer(Modifier.height(Spacing.s3))
            FieldLabel(t("Ulangi kata sandi"))
            Spacer(Modifier.height(Spacing.s1))
            AppTextField(repeated, { repeated = it; error = "" }, maxLength = 128, label = t("Ulangi kata sandi"), password = true)
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s2))
        SheetActions {
            OutlineButton(t("Batal"), onDismiss, Modifier.weight(1f))
            Spacer(Modifier.size(Spacing.s2))
            PrimaryButton(
                when {
                    working -> t("Sebentar…")
                    creating -> t("Simpan")
                    else -> t("Buka")
                },
                {
                    when {
                        creating && password.length < 8 -> error = t("Kata sandi minimal 8 karakter.")
                        creating && password != repeated -> error = t("Kata sandinya tidak sama.")
                        else -> onSubmit(password)
                    }
                },
                Modifier.weight(1f),
                enabled = !working && password.isNotEmpty(),
            )
        }
    }
}
