package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.Language
import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.compose.foundation.selection.toggleable
import com.dompetjatah.app.ui.components.GlassMode
import com.dompetjatah.app.ui.components.liquidSupported
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.domain.LEFTOVER_OFF
import com.dompetjatah.app.domain.LEFTOVER_SHOW
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.PercentReset
import com.dompetjatah.app.domain.start
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.LocalAppLayout
import com.dompetjatah.app.ui.PinTask
import com.dompetjatah.app.ui.SettingsCategory
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.components.CardLookFields
import com.dompetjatah.app.ui.components.CustomNavIcon
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.NavIcon
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.sheets.RowIconButton
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.AppTextField
import androidx.compose.ui.semantics.selected
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.update.versionLabel

/**
 * Pengaturan: a list of categories, then the settings of one.
 */
@Composable
fun SettingsSheet(
    ui: UiState,
    category: SettingsCategory?,
    onCategory: (SettingsCategory?) -> Unit,
    onDismiss: () -> Unit,
    onOpenProfile: (Int) -> Unit,
    onEditProfile: (Int?) -> Unit,
    onDeleteProfile: () -> Unit,
    onEditWallet: (String?) -> Unit,
    onDeleteWallet: (String) -> Unit,
    onManageCategories: () -> Unit,
    onPercentReset: (PercentReset) -> Unit,
    onToggleNotifications: () -> Unit,
    onAddTime: () -> Unit,
    onRemoveTime: (String) -> Unit,
    onOpenTimePicker: (String, String) -> Unit,
    onResetTimes: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenTrash: () -> Unit,
    onReportBug: () -> Unit,
    onBeta: (Boolean) -> Unit,
    onReleasePage: () -> Unit,
    onCalendarReminder: () -> Unit,
    onOpenAutoCaptureSettings: () -> Unit,
    onTheme: (String) -> Unit,
    onFont: (String) -> Unit,
    onLanguage: (String) -> Unit,
    onGlass: (String) -> Unit = {},
    onPickDate: () -> Unit = {},
    onDebtInstalments: (Boolean) -> Unit = {},
    onPin: (PinTask) -> Unit = {},
    onFingerprint: () -> Unit = {},
    onLockMinutes: (Int) -> Unit = {},
    onWidgetWallet: (String) -> Unit = {},
    onWidgetTotal: (Boolean) -> Unit = {},
    onWidgetBackground: (String) -> Unit = {},
    onAddWidget: () -> Unit = {},
    timePicker: Sheet.TimePicker? = null,
    onPickHour: (Int) -> Unit = {},
    onPickMinute: (Int) -> Unit = {},
    onCancelTime: () -> Unit = {},
    onConfirmTime: () -> Unit = {},
    onPickNavIcon: (View) -> Unit = {},
    onResetNavIcon: (View) -> Unit = {},
    onThemeNavIcon: (View, Boolean) -> Unit = { _, _ -> },
) {
    val colors = AppTheme.colors
    val state = ui.state
    val budget = ui.budget ?: return

    // Wide screens keep the list on the left; a phone shows the list first, then one category.
    val wide = LocalAppLayout.current.landscape
    val shown = category ?: if (wide) SettingsCategory.Profile else null

    SheetScaffold(
        title = if (wide) t("Pengaturan") else shown?.title ?: t("Pengaturan"),
        onDismiss = onDismiss,
        onBack = if (!wide && shown != null) ({ onCategory(null) }) else null,
        side = if (wide) ({ CategoryList(ui, shown, onCategory) }) else null,
        page = shown,
    ) {
        if (wide && shown != null) {
            Text(
                shown.title,
                modifier = Modifier.padding(bottom = Spacing.s3).semantics { heading() },
                style = AppTheme.typography.title,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
        }
        when (shown) {
            null -> CategoryList(ui, null, onCategory)
            SettingsCategory.Profile -> {
                ProfileSection(ui, onOpenProfile, onEditProfile, onDeleteProfile)
            }
            SettingsCategory.Wallets -> {
                SheetSection(null) {
                    for (wallet in budget.wallets) {
                        val display = getWalletDisplay(wallet)
                        ManageRow(
                            title = wallet.name,
                            detail = t("Saldo {0}\nJatah {1}/hari\nSisa {2}", Money.rupiah(wallet.balance), Money.rupiah(wallet.dailyAllowance - wallet.extraToday), Money.rupiah(display.amount)),
                            badge = { StatusBadge(display.status) },
                        ) {
                            RowIconButton(AppIcon.Edit, t("Ubah dompet {0}", wallet.name)) { onEditWallet(wallet.id) }
                            RowIconButton(AppIcon.Trash, t("Hapus dompet {0}", wallet.name)) { onDeleteWallet(wallet.id) }
                        }
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                        SettingsActionButton(t("Tambah dompet"), { onEditWallet(null) }, Modifier.weight(1f))
                        SettingsActionButton(t("Atur kategori"), onManageCategories, Modifier.weight(1f))
                    }
                }
                PercentResetSection(state.percentReset, onPercentReset)
            }
            SettingsCategory.Recording -> {
                SheetSection(t("Transaksi dan utang")) {
                    SwitchRow(t("Pilih tanggal transaksi"), ui.pickDate, onPickDate)
                    SheetNote(t("Kalau mati, transaksi baru selalu tercatat di hari ini."))
                    Spacer(Modifier.height(Spacing.s3))
                    FieldLabel(t("Cara bayar utang baru"))
                    Spacer(Modifier.height(Spacing.s1))
                    SegmentedChoice(
                        options = listOf(SelectOption("free", t("Bebas")), SelectOption("fixed", t("Cicilan tetap"))),
                        selected = if (ui.debtInstalments) "fixed" else "free",
                        onSelect = { onDebtInstalments(it == "fixed") },
                    )
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("Utang yang sudah dicatat tetap memakai cara lamanya."))
                }

                SheetSection(t("Auto-catat dari notifikasi")) {
                    SettingsActionButton(t("Kelola notifikasi dipantau"), onOpenAutoCaptureSettings, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("{0} transaksi menunggu konfirmasi.", ui.autoCapture.pendingCount))
                }
            }
            SettingsCategory.Reminders -> {
                SheetSection(t("Notifikasi")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Status izin"), modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                        Text(
                            if (ui.notificationPermission) t("Sudah diizinkan") else t("Belum diizinkan"),
                            style = AppTheme.typography.foot,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ui.notificationPermission) colors.green else colors.warnInk,
                        )
                    }
                    if (!ui.notificationPermission) {
                        Spacer(Modifier.height(Spacing.s2))
                        SettingsActionButton(t("Izinkan notifikasi"), onRequestNotifications, Modifier.fillMaxWidth())
                    }
                    SwitchRow(t("Jadwal pengingat"), state.notifications.enabled, onToggleNotifications)
                    // Wraps instead of squeezing, so the tenth time is as tappable as the first.
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
                    ) {
                        for (time in state.notifications.times) {
                            Row(
                                modifier = Modifier
                                    .widthIn(min = 96.dp)
                                    .clip(RoundedCornerShape(Radius.control))
                                    .background(colors.tintChip)
                                    .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.control)),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // The whole time is the button that opens the picker, as in
                                // `timeField()`; only the trailing X removes the slot.
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable(role = Role.Button) { onOpenTimePicker("existing", time) }
                                        .semantics { contentDescription = t("Jam pengingat {0}, ketuk untuk mengubah", Dates.timeLabel(time)) }
                                        .padding(horizontal = Spacing.s2),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        Dates.timeLabel(time),
                                        style = AppTheme.typography.foot,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                RowIconButton(AppIcon.Close, t("Hapus jam {0}", Dates.timeLabel(time))) { onRemoveTime(time) }
                            }
                        }
                    }
                    if (state.notifications.times.isEmpty()) {
                        SheetNote(t("Belum ada jam pengingat."))
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                        SettingsActionButton(Dates.timeLabel(ui.addTimeDraft), { onOpenTimePicker("draft", "") }, Modifier.width(118.dp))
                        SettingsActionButton(t("Tambah jam"), onAddTime, Modifier.weight(1f))
                    }
                    // The picker renders inside Pengaturan, exactly where the web app put it.
                    if (timePicker != null) {
                        Spacer(Modifier.height(Spacing.s2))
                        // One set of wheels per opening; the picked value never rebuilds them.
                        key(timePicker.target, timePicker.key) {
                            TimePickerPanel(
                                time = timePicker.time,
                                onHour = onPickHour,
                                onMinute = onPickMinute,
                                onCancel = onCancelTime,
                                onConfirm = onConfirmTime,
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onResetTimes),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(t("Kembalikan jam bawaan"), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
                    }
                }

                SheetSection(t("Kalender")) {
                    SettingsActionButton(
                        t("Perbarui pengingat kalender"),
                        onCalendarReminder,
                        Modifier.fillMaxWidth(),
                        leading = { Icon(AppIcon.Calendar, size = 17.dp, color = colors.green) },
                    )
                }
            }
            SettingsCategory.Appearance -> {
                SheetSection(t("Tema dan bahasa")) {
                    SegmentedChoice(
                        options = listOf(
                            SelectOption("system", t("Ikuti HP")),
                            SelectOption("light", t("Terang")),
                            SelectOption("dark", t("Gelap")),
                        ),
                        selected = ui.theme,
                        onSelect = onTheme,
                    )
                    Spacer(Modifier.height(Spacing.s3))
                    FieldLabel(t("Bahasa"))
                    Spacer(Modifier.height(Spacing.s1))
                    SegmentedChoice(
                        options = listOf(SelectOption("id", "Indonesia"), SelectOption("en", "English")),
                        selected = if (Language.english) "en" else "id",
                        onSelect = onLanguage,
                    )
                    Spacer(Modifier.height(Spacing.s3))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Ukuran teks"), modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                        Text(
                            AppearancePrefs.FONT_SCALES.keys.toList().let { keys ->
                                listOf(t("Sangat kecil"), t("Kecil"), t("Sedang"), t("Besar"), t("Sangat besar"))[
                                    keys.indexOf(ui.font).coerceAtLeast(0),
                                ]
                            },
                            style = AppTheme.typography.foot,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                        )
                    }
                    Spacer(Modifier.height(Spacing.s1))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
                        val labels = listOf(t("Sangat kecil"), t("Kecil"), t("Sedang"), t("Besar"), t("Sangat besar"))
                        AppearancePrefs.FONT_SCALES.entries.forEachIndexed { index, (key, scale) ->
                            val active = ui.font == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(Radius.small))
                                    .background(if (active) colors.greenPale else colors.field)
                                    .border(1.dp, if (active) colors.green else colors.fieldLine, RoundedCornerShape(Radius.small))
                                    .clickable(role = Role.RadioButton) { onFont(key) }
                                    .semantics {
                                        contentDescription = t("Ukuran teks {0}", labels[index])
                                        selected = active
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Aa", style = AppTheme.typography.body.copy(fontSize = (17 * scale).sp), color = if (active) colors.green else colors.text2)
                            }
                        }
                    }
                }

                SheetSection(t("Efek kaca")) {
                    SegmentedChoice(
                        options = GlassMode.entries.map { SelectOption(it.key, it.label) },
                        selected = ui.glass,
                        onSelect = onGlass,
                    )
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(
                        when (GlassMode.of(ui.glass)) {
                            GlassMode.Liquid -> if (liquidSupported) t("Bilah, jendela, dan pemilih tanggal membiaskan isi di belakangnya seperti lensa.")
                            else t("HP ini belum mendukung Liquid Glass, jadi yang tampil Hyperglass.")
                            GlassMode.Hyper -> t("Bilah, jendela, dan pemilih tanggal memburamkan isi di belakangnya.")
                            GlassMode.Off -> t("Bilah, jendela, dan pemilih tanggal memakai latar polos. Paling hemat baterai.")
                        },
                    )
                }

                SheetSection(t("Ikon navigasi")) {
                    for (view in View.entries) {
                        NavIconRow(
                            view = view,
                            custom = ui.navIcons[view],
                            onPick = { onPickNavIcon(view) },
                            onReset = { onResetNavIcon(view) },
                            onThemed = { onThemeNavIcon(view, it) },
                        )
                    }
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("Gambar dipotong persegi dan hanya disimpan di HP ini. Ikon buatanmu tidak ikut tersimpan di berkas cadangan."))
                }
            }
            SettingsCategory.Widget -> {
                SheetSection(null) {
                    SwitchRow(t("Total semua dompet"), ui.widgetTotal, { onWidgetTotal(!ui.widgetTotal) })
                    for (wallet in ui.wallets) {
                        val shown = ui.widgetWallets?.contains(wallet.id) ?: true
                        SwitchRow(wallet.name, shown, { onWidgetWallet(wallet.id) })
                    }
                    Spacer(Modifier.height(Spacing.s2))
                    Text(t("Latar widget"), style = AppTheme.typography.foot, color = colors.text2)
                    Spacer(Modifier.height(Spacing.s1))
                    SegmentedChoice(
                        options = listOf(
                            SelectOption("liquid", "Liquid Glass"),
                            SelectOption("hyper", "Hyperglass"),
                            SelectOption("solid", t("Polos")),
                        ),
                        selected = ui.widgetBackground,
                        onSelect = onWidgetBackground,
                    )
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("Layar utama tidak bisa memburamkan gambar latar, jadi kaca di widget berupa latar tembus pandang. Mengikuti mode terang/gelap HP."))
                    Spacer(Modifier.height(Spacing.s2))
                    SettingsActionButton(t("Tambah widget ke layar utama"), onAddWidget, Modifier.fillMaxWidth())
                }
            }
            SettingsCategory.Security -> {
                SheetSection(null) {
                    val lock = ui.lock
                    SwitchRow(t("Kunci dengan PIN"), lock.enabled, {
                        onPin(if (lock.enabled) PinTask.TurnOff else PinTask.Create(forgot = false))
                    })
                    if (lock.enabled) {
                        if (lock.fingerprintReady) SwitchRow(t("Buka dengan sidik jari"), lock.fingerprint, onFingerprint)
                        Spacer(Modifier.height(Spacing.s2))
                        FieldLabel(t("Kunci lagi setelah keluar"))
                        Spacer(Modifier.height(Spacing.s1))
                        SegmentedChoice(
                            options = listOf(SelectOption("0", t("Langsung")), SelectOption("1", t("1 menit")), SelectOption("5", t("5 menit"))),
                            selected = lock.minutes.toString(),
                            onSelect = { onLockMinutes(it.toInt()) },
                        )
                        Spacer(Modifier.height(Spacing.s2))
                        SettingsActionButton(t("Ganti PIN"), { onPin(PinTask.Change) }, Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("Angka di widget dan notifikasi tetap tampil. Lupa PIN memakai kunci layar HP, jadi orang yang tahu kunci HP juga bisa membukanya."))
                }
            }
            SettingsCategory.Data -> {
                SheetSection(t("Cadangan")) {
                    SettingsActionButton(t("Kelola cadangan"), onOpenBackup, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(
                        t("Isinya semua dompet, transaksi, kategori, tagihan, target tabungan, utang-piutang, dan tempat sampah."),
                    )
                }

                SheetSection(t("Tempat sampah")) {
                    SettingsActionButton(t("Buka tempat sampah"), onOpenTrash, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(Spacing.s1))
                    SheetNote(t("{0} transaksi bisa dipulihkan.", state.trash.size))
                }
            }
            SettingsCategory.About -> {
                UpdateSection()
                BetaSection(onBeta, onOpenBackup, onReleasePage)

                SheetSection(t("Bantuan")) {
                    SettingsActionButton(t("Laporkan masalah"), onReportBug, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun PercentResetSection(reset: PercentReset, onChange: (PercentReset) -> Unit) {
    val today = Dates.now()
    val start = reset.start(today)
    val next = Dates.short(generateSequence(today) { Dates.addDays(it, 1) }.first { reset.start(it) != start })
    SheetSection(t("Persentase sisa uang")) {
        FieldLabel(t("Dihitung sejak"))
        Spacer(Modifier.height(Spacing.s1))
        // One month back holds each day once, so the date picked is the date the count starts
        // (on the last day of a short month, the 29th to 31st mean that day).
        DateField(
            start.take(10),
            { onChange(PercentReset(it.takeLast(2).toInt())) },
            label = t("Dihitung sejak"),
            min = Dates.key(Dates.addDays(Dates.addMonthsClamped(today, -1), 1)),
            max = Dates.key(today),
        )
        Spacer(Modifier.height(Spacing.s2))
        SettingsActionButton(
            t("Mulai ulang sekarang"),
            { onChange(reset.copy(restarted = "${Dates.key(Dates.now())}T${Dates.currentTimeKey()}")) },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(
            if (start == reset.restarted) t("Dimulai ulang jam {0}. Kembali ke 100% lagi pada {1}. Pilih tanggal untuk membatalkan.", Dates.timeLabel(start.substringAfter('T')), next)
            else t("Kembali ke 100% pada {0}, lalu setiap bulan. Ketuk Mulai ulang sekarang kalau gajian datang di tanggal lain.", next),
        )
    }
}

/** Every category with what it holds now, so most answers need no tap. */
@Composable
private fun CategoryList(ui: UiState, current: SettingsCategory?, onOpen: (SettingsCategory) -> Unit) {
    val colors = AppTheme.colors
    val showsCurrent = LocalAppLayout.current.landscape
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s1)) {
        for (category in SettingsCategory.entries) {
            val selected = category == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(if (selected) colors.greenPale else Color.Transparent)
                    .pressClickable(onClick = { onOpen(category) })
                    .semantics { if (showsCurrent) this.selected = selected }
                    .padding(horizontal = if (showsCurrent) Spacing.s3 else 0.dp, vertical = Spacing.s2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
            ) {
                Icon(category.icon, size = 22.dp, color = if (selected) colors.green else colors.text2)
                Column(Modifier.weight(1f)) {
                    Text(
                        category.title,
                        style = AppTheme.typography.body,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = colors.ink,
                    )
                    Text(category.summary(ui), style = AppTheme.typography.foot, color = colors.text2)
                }
                if (!showsCurrent) Icon(AppIcon.Right, size = 16.dp, color = colors.text3)
            }
        }
    }
}

private fun SettingsCategory.summary(ui: UiState): String = when (this) {
    SettingsCategory.Profile -> ui.profiles.firstOrNull { it.id == ui.profileId }?.name.orEmpty()
    SettingsCategory.Wallets -> t("{0} dompet", ui.wallets.size)
    SettingsCategory.Recording -> t("Tanggal, cicilan utang, auto-catat")
    SettingsCategory.Reminders -> if (ui.state.notifications.enabled) t("{0} jam per hari", ui.state.notifications.times.size) else t("Jadwal mati")
    SettingsCategory.Appearance -> t("Tema, bahasa, teks, ikon")
    SettingsCategory.Widget -> t("Isi dan latar widget")
    SettingsCategory.Security -> if (ui.lock.enabled) t("PIN menyala") else t("PIN mati")
    SettingsCategory.Data -> t("Cadangan dan tempat sampah")
    SettingsCategory.About -> t("Versi {0}", versionLabel(BuildConfig.VERSION_NAME))
}

/** Preview, then "Pilih gambar" and "Reset"; the colour choice only once there is a picture. */
@Composable
private fun NavIconRow(
    view: View,
    custom: CustomNavIcon?,
    onPick: () -> Unit,
    onReset: () -> Unit,
    onThemed: (Boolean) -> Unit,
) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.s1), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
            verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).widthIn(min = 132.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(Radius.control)).background(colors.field)
                        .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.control)),
                    contentAlignment = Alignment.Center,
                ) {
                    NavIcon(view, custom, active = true, tint = colors.green, size = 25.dp)
                }
                Text(view.title, style = AppTheme.typography.sub, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            SettingsActionButton(
                t("Pilih gambar"),
                onPick,
                Modifier.semantics { contentDescription = t("Pilih gambar ikon {0}", view.title) },
            )
            SettingsActionButton(
                t("Atur ulang"),
                onReset,
                Modifier.semantics { contentDescription = t("Atur ulang ikon {0}", view.title) },
                enabled = custom != null,
            )
            }
        }
        if (custom != null) {
            SegmentedChoice(
                options = listOf(SelectOption("theme", t("Ikuti warna tema")), SelectOption("original", t("Warna asli"))),
                selected = if (custom.themed) "theme" else "original",
                onSelect = { onThemed(it == "theme") },
            )
        }
    }
}

/** A wallet form: name, starting balance, optional daily allowance. */
@Composable
fun WalletFormSheet(
    ui: UiState,
    sheet: Sheet.WalletForm,
    onDismiss: () -> Unit,
    onSave: (name: String, amount: Long, dailyAllowance: Long?, edit: (Wallet) -> Wallet) -> Boolean,
    onReconcile: (String) -> Unit,
    onPickLogo: (String) -> Unit,
    onResetLogo: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val wallet = sheet.editingId?.let { id -> ui.wallets.firstOrNull { it.id == id } }
    var name by rememberSaveable(sheet) { mutableStateOf(wallet?.name ?: "") }
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(wallet?.amount ?: 0L)) }
    var allowance by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(wallet?.dailyAllowance ?: 0L)) }
    var color by rememberSaveable(sheet) { mutableStateOf(wallet?.color ?: "") }
    var icon by rememberSaveable(sheet) { mutableStateOf(wallet?.icon ?: "") }
    var leftoverMode by rememberSaveable(sheet) { mutableStateOf(wallet?.leftoverMode ?: "") }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    SheetScaffold(
        title = if (wallet != null) t("Ubah dompet") else t("Dompet baru"),
        onDismiss = onDismiss,
    ) {
        FieldLabel(t("Nama dompet"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it }, placeholder = t("Contoh: Tabungan"), maxLength = 32, label = t("Nama dompet"))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Saldo awal"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "3.000.000", label = t("Saldo awal"))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Jatah harian"), optional = t("(opsional)"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(allowance, { allowance = Money.formatInput(it); error = "" }, placeholder = "100.000", label = t("Jatah harian, opsional"))
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel(t("Sisa jatah kemarin"))
        Spacer(Modifier.height(Spacing.s1))
        SegmentedChoice(
            options = listOf(SelectOption("", t("Tanya")), SelectOption(LEFTOVER_SHOW, t("Tampilkan")), SelectOption(LEFTOVER_OFF, t("Mati"))),
            selected = leftoverMode,
            onSelect = { leftoverMode = it },
        )
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(t("Tanya: sisa jatah muncul di kartu dompet, dan kamu pilih disimpan atau ditambah ke hari ini."))
        Spacer(Modifier.height(Spacing.s3))
        CardLookFields(
            id = wallet?.id.orEmpty(),
            name = name,
            color = color,
            icon = icon,
            image = wallet?.let { ui.walletLogos[it.id] },
            onColor = { color = it },
            onIcon = { icon = it },
            onPickImage = wallet?.let { { onPickLogo(it.id) } },
            onResetImage = { wallet?.let { onResetLogo(it.id) } },
        )
        if (wallet != null) {
            Spacer(Modifier.height(Spacing.s3))
            SettingsActionButton(t("Cocokkan saldo"), { onReconcile(wallet.id) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Pakai ini kalau saldo di aplikasi berbeda dengan saldo sebenarnya. Saldo awal tidak perlu diubah."))
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = t("Batal"), onClick = onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(t("Simpan"), modifier = Modifier.weight(1f), onClick = {
                val parsedAmount = Money.parseInput(amount)
                val parsedAllowance = Money.parseInput(allowance)
                if (!Money.isSafe(parsedAmount) || parsedAmount <= 0 || parsedAllowance < 0) {
                    error = t("Isi saldo awal lebih dari Rp0.")
                } else if (!onSave(name, parsedAmount, parsedAllowance) {
                        it.copy(leftoverMode = leftoverMode.ifEmpty { null }, color = color.ifEmpty { null }, icon = icon.ifEmpty { null })
                    }) {
                    error = t("Penyimpanan gagal. Periksa ruang penyimpanan.")
                }
            })
        }
    }
}

/** Atur kategori: the list, the type switch, then the form. */
@Composable
fun CategoriesSheet(
    ui: UiState,
    sheet: Sheet.Categories,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onType: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val colors = AppTheme.colors
    val state = ui.state
    val type = sheet.type
    SheetScaffold(t("Atur kategori"), onDismiss = onDismiss) {
        FieldLabel(t("Jenis kategori"))
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = type,
            options = listOf(SelectOption("expense", t("Pengeluaran")), SelectOption("income", t("Pemasukan"))),
            onSelect = onType,
            ariaLabel = t("Jenis kategori"),
        )
        Spacer(Modifier.height(Spacing.s3))
        for (name in state.categories.forType(type)) {
            val special = type == "expense" && state.categories.specialExpense.contains(name)
            ManageRow(
                title = categoryLabel(name),
                detail = if (special) t("Kategori khusus") else null,
            ) {
                RowIconButton(AppIcon.Edit, t("Ubah kategori {0}", categoryLabel(name))) { onEdit(name) }
                RowIconButton(AppIcon.Trash, t("Hapus kategori {0}", categoryLabel(name))) { onDelete(name) }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = t("Kembali"), onClick = onBack, modifier = Modifier.weight(1f))
            PrimaryButton(t("Tambah"), onClick = onAdd, modifier = Modifier.weight(1f))
        }
    }
}

/** Category form, with the "kategori khusus" switch on expenses. */
@Composable
fun CategoryFormSheet(
    state: com.dompetjatah.app.domain.AppState,
    sheet: Sheet.CategoryForm,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onSave: (name: String, special: Boolean) -> String?,
) {
    val colors = AppTheme.colors
    var name by rememberSaveable(sheet) { mutableStateOf(sheet.editingName ?: "") }
    var special by rememberSaveable(sheet) {
        mutableStateOf(sheet.editingName != null && state.categories.specialExpense.contains(sheet.editingName))
    }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    SheetScaffold(
        title = if (sheet.editingName != null) t("Ubah kategori") else t("Kategori baru"),
        onDismiss = onDismiss,
        centered = true,
    ) {
        FieldLabel(t("Nama kategori"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it }, maxLength = 32, label = t("Nama kategori"))
        if (sheet.type == "expense") {
            Spacer(Modifier.height(Spacing.s3))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.control))
                    .background(colors.field)
                    .border(1.dp, if (special) colors.green else colors.fieldLine, RoundedCornerShape(Radius.control))
                    .toggleable(special, role = Role.Checkbox) { special = it }
                    .padding(Spacing.s3),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (special) colors.green else Color.Transparent)
                        .border(1.dp, if (special) colors.green else colors.muted, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (special) Icon(AppIcon.Check, size = 14.dp, color = colors.actionInk, strokeWidth = 2.6f)
                }
                Column(Modifier.weight(1f)) {
                    Text(t("Kategori khusus"), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        t("Tetap mengurangi saldo dan perkiraan hari uangmu cukup, tetapi tidak mengurangi jatah harian."),
                        style = AppTheme.typography.foot,
                        color = colors.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = t("Batal"), onClick = onBack, modifier = Modifier.weight(1f))
            PrimaryButton(t("Simpan"),modifier = Modifier.weight(1f), onClick = {
                val message = onSave(name, special)
                if (message != null) error = message
            })
        }
    }
}
