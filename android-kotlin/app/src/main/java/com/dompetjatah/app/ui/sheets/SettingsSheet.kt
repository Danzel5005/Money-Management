package com.dompetjatah.app.ui.sheets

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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.View
import com.dompetjatah.app.ui.components.CustomNavIcon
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
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.AppTextField
import androidx.compose.ui.semantics.selected
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * Atur, ported from `renderWalletsModal` plus every section the web app kept
 * inside it: appearance, wallets, notifications with the custom time picker,
 * backup, calendar and auto-capture.
 */
@Composable
fun SettingsSheet(
    ui: UiState,
    onDismiss: () -> Unit,
    onEditWallet: (String?) -> Unit,
    onDeleteWallet: (String) -> Unit,
    onManageCategories: () -> Unit,
    onToggleNotifications: () -> Unit,
    onAddTime: () -> Unit,
    onRemoveTime: (String) -> Unit,
    onOpenTimePicker: (String, String) -> Unit,
    onResetTimes: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBackup: () -> Unit,
    onReportBug: () -> Unit,
    onCalendarReminder: () -> Unit,
    onOpenAutoCaptureSettings: () -> Unit,
    onTheme: (String) -> Unit,
    onFont: (String) -> Unit,
    onGlass: (String) -> Unit = {},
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

    SheetScaffold("Atur", onDismiss = onDismiss) {
        // --- Appearance ---------------------------------------------------
        SheetSection("Tampilan") {
            SegmentedChoice(
                options = listOf(
                    SelectOption("system", "Ikuti perangkat"),
                    SelectOption("light", "Terang"),
                    SelectOption("dark", "Gelap"),
                ),
                selected = ui.theme,
                onSelect = onTheme,
            )
            Spacer(Modifier.height(Spacing.s2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ukuran teks", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                Text(
                    AppearancePrefs.FONT_SCALES.keys.toList().let { keys ->
                        listOf("Sangat kecil", "Kecil", "Sedang", "Besar", "Sangat besar")[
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
                val labels = listOf("Sangat kecil", "Kecil", "Sedang", "Besar", "Sangat besar")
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
                                contentDescription = "Ukuran teks ${labels[index]}"
                                selected = active
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Aa", style = AppTheme.typography.body.copy(fontSize = (17 * scale).sp), color = if (active) colors.green else colors.text2)
                    }
                }
            }
        }

        SheetSection("Efek kaca") {
            SegmentedChoice(
                options = GlassMode.entries.map { SelectOption(it.key, it.label) },
                selected = ui.glass,
                onSelect = onGlass,
            )
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(
                when (GlassMode.of(ui.glass)) {
                    GlassMode.Liquid -> if (liquidSupported) "Bar, modal, dan pemilih tanggal membiaskan isi di belakangnya seperti lensa."
                    else "Perangkat ini belum mendukung Liquid Glass, jadi yang tampil Hyperglass."
                    GlassMode.Hyper -> "Bar, modal, dan pemilih tanggal memburamkan isi di belakangnya."
                    GlassMode.Off -> "Bar, modal, dan pemilih tanggal memakai latar solid. Paling hemat baterai."
                },
            )
        }

        // --- Home screen widget -------------------------------------------
        SheetSection("Widget layar utama") {
            SwitchRow("Total semua dompet", ui.widgetTotal, { onWidgetTotal(!ui.widgetTotal) })
            for (wallet in ui.wallets) {
                val shown = ui.widgetWallets?.contains(wallet.id) ?: true
                SwitchRow(wallet.name, shown, { onWidgetWallet(wallet.id) })
            }
            Spacer(Modifier.height(Spacing.s2))
            Text("Latar widget", style = AppTheme.typography.foot, color = colors.text2)
            Spacer(Modifier.height(Spacing.s1))
            SegmentedChoice(
                options = listOf(
                    SelectOption("liquid", "Liquid Glass"),
                    SelectOption("hyper", "Hyperglass"),
                    SelectOption("solid", "Solid"),
                ),
                selected = ui.widgetBackground,
                onSelect = onWidgetBackground,
            )
            Spacer(Modifier.height(Spacing.s1))
            SheetNote("Layar utama tidak bisa memburamkan wallpaper, jadi kaca di widget berupa latar tembus pandang. Mengikuti mode terang/gelap perangkat.")
            Spacer(Modifier.height(Spacing.s2))
            SettingsActionButton("Tambah widget ke layar utama", onAddWidget, Modifier.fillMaxWidth())
        }

        // --- Navigation icons ---------------------------------------------
        SheetSection("Ikon navigasi") {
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
            SheetNote("Gambar dipotong persegi dan hanya disimpan di perangkat ini. Ikon kustom tidak ikut tersimpan di file backup.")
        }

        // --- Wallets ------------------------------------------------------
        SheetSection("Dompet") {
            for (wallet in budget.wallets) {
                val display = getWalletDisplay(wallet)
                ManageRow(
                    title = wallet.name,
                    detail = "Saldo ${Money.rupiah(wallet.balance)}\nJatah ${Money.rupiah(wallet.dailyAllowance)}/hari\nSisa ${Money.rupiah(display.amount)}",
                    badge = { StatusBadge(display.status) },
                ) {
                    RowIconButton(AppIcon.Edit, "Ubah dompet ${wallet.name}") { onEditWallet(wallet.id) }
                    RowIconButton(AppIcon.Trash, "Hapus dompet ${wallet.name}") { onDeleteWallet(wallet.id) }
                }
            }
            Spacer(Modifier.height(Spacing.s2))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                SettingsActionButton("Tambah dompet", { onEditWallet(null) }, Modifier.weight(1f))
                SettingsActionButton("Atur kategori", onManageCategories, Modifier.weight(1f))
            }
        }

        // --- Notifications ------------------------------------------------
        SheetSection("Notifikasi") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Status izin", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                Text(
                    if (ui.notificationPermission) "Sudah diizinkan" else "Belum diizinkan",
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ui.notificationPermission) colors.green else colors.warnInk,
                )
            }
            if (!ui.notificationPermission) {
                Spacer(Modifier.height(Spacing.s2))
                SettingsActionButton("Izinkan notifikasi", onRequestNotifications, Modifier.fillMaxWidth())
            }
            SwitchRow("Jadwal pengingat", state.notifications.enabled, onToggleNotifications)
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
                                .semantics { contentDescription = "Jam pengingat $time, ketuk untuk mengubah" }
                                .padding(horizontal = Spacing.s2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                time,
                                style = AppTheme.typography.foot,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        RowIconButton(AppIcon.Close, "Hapus jam $time") { onRemoveTime(time) }
                    }
                }
            }
            if (state.notifications.times.isEmpty()) {
                SheetNote("Belum ada jam pengingat.")
            }
            Spacer(Modifier.height(Spacing.s2))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                SettingsActionButton(ui.addTimeDraft, { onOpenTimePicker("draft", "") }, Modifier.width(118.dp))
                SettingsActionButton("Tambah jam", onAddTime, Modifier.weight(1f))
            }
            // The picker renders inside Atur, exactly where the web app put it.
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
                Text("Kembalikan jam default", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
            }
        }

        // --- Backup -------------------------------------------------------
        SheetSection("Backup") {
            SettingsActionButton("Kelola backup", onOpenBackup, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(
                "Backup menyimpan semua catatan transaksi, baik Pengeluaran, Pemasukan, maupun " +
                    "Transfer, beserta tanggal dan jamnya.",
            )
        }

        // --- Calendar -----------------------------------------------------
        SheetSection("Kalender") {
            SettingsActionButton(
                "Perbarui pengingat kalender",
                onCalendarReminder,
                Modifier.fillMaxWidth(),
                leading = { Icon(AppIcon.Calendar, size = 17.dp, color = colors.green) },
            )
        }

        // --- Auto-capture -------------------------------------------------
        SheetSection("Auto-catat dari notifikasi") {
            SettingsActionButton("Kelola notifikasi dipantau", onOpenAutoCaptureSettings, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.s1))
            SheetNote("${ui.autoCapture.pendingCount} transaksi menunggu konfirmasi.")
        }

        SheetSection("Bantuan") {
            SettingsActionButton("Laporkan bug", onReportBug, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.s1))
            SheetNote("Dompet DEN versi ${com.dompetjatah.app.BuildConfig.VERSION_NAME}")
        }
    }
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
                "Pilih gambar",
                onPick,
                Modifier.semantics { contentDescription = "Pilih gambar ikon ${view.title}" },
            )
            SettingsActionButton(
                "Reset",
                onReset,
                Modifier.semantics { contentDescription = "Reset ikon ${view.title}" },
                enabled = custom != null,
            )
            }
        }
        if (custom != null) {
            SegmentedChoice(
                options = listOf(SelectOption("theme", "Ikuti warna tema"), SelectOption("original", "Warna asli")),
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
    onSave: (name: String, amount: Long, dailyAllowance: Long?) -> Boolean,
) {
    val colors = AppTheme.colors
    val wallet = sheet.editingId?.let { id -> ui.wallets.firstOrNull { it.id == id } }
    var name by rememberSaveable(sheet) { mutableStateOf(wallet?.name ?: "") }
    var amount by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(wallet?.amount ?: 0L)) }
    var allowance by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(wallet?.dailyAllowance ?: 0L)) }
    var error by rememberSaveable(sheet) { mutableStateOf("") }

    SheetScaffold(
        title = if (wallet != null) "Ubah dompet" else "Dompet baru",
        onDismiss = onDismiss,
    ) {
        FieldLabel("Nama dompet")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it }, placeholder = "Contoh: Tabungan", maxLength = 32, label = "Nama dompet")
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel("Saldo awal")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "3.000.000", label = "Saldo awal")
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel("Jatah harian", optional = "(opsional)")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(allowance, { allowance = Money.formatInput(it); error = "" }, placeholder = "100.000", label = "Jatah harian, opsional")
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton("Simpan", modifier = Modifier.weight(1f), onClick = {
                val parsedAmount = Money.parseInput(amount)
                val parsedAllowance = Money.parseInput(allowance)
                if (!Money.isSafe(parsedAmount) || parsedAmount <= 0 || parsedAllowance < 0) {
                    error = "Isi saldo awal lebih dari Rp0."
                } else if (!onSave(name, parsedAmount, parsedAllowance)) {
                    error = "Penyimpanan gagal. Periksa ruang perangkat."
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
    SheetScaffold("Atur kategori", onDismiss = onDismiss) {
        FieldLabel("Jenis kategori")
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = type,
            options = listOf(SelectOption("expense", "Pengeluaran"), SelectOption("income", "Pemasukan")),
            onSelect = onType,
            ariaLabel = "Jenis kategori",
        )
        Spacer(Modifier.height(Spacing.s3))
        for (name in state.categories.forType(type)) {
            val special = type == "expense" && state.categories.specialExpense.contains(name)
            ManageRow(
                title = name,
                detail = if (special) "Kategori khusus" else null,
            ) {
                RowIconButton(AppIcon.Edit, "Ubah kategori $name") { onEdit(name) }
                RowIconButton(AppIcon.Trash, "Hapus kategori $name") { onDelete(name) }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = "Kembali", onClick = onBack, modifier = Modifier.weight(1f))
            PrimaryButton("Tambah", onClick = onAdd, modifier = Modifier.weight(1f))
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
        title = if (sheet.editingName != null) "Ubah kategori" else "Kategori baru",
        onDismiss = onDismiss,
    ) {
        FieldLabel("Nama kategori")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it }, maxLength = 32, label = "Nama kategori")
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
                    Text("Kategori khusus", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        "Tetap mengurangi saldo dan hari estimasi habis, tetapi tidak mengurangi jatah harian.",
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
            OutlineButton(label = "Batal", onClick = onBack, modifier = Modifier.weight(1f))
            PrimaryButton("Simpan",modifier = Modifier.weight(1f), onClick = {
                val message = onSave(name, special)
                if (message != null) error = message
            })
        }
    }
}
