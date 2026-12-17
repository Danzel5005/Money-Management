package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.data.AppearancePrefs
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.sheets.RowIconButton
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.StatusBadge
import com.dompetjatah.app.ui.components.ToggleSwitch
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
    onCalendarReminder: () -> Unit,
    onOpenAutoCaptureSettings: () -> Unit,
    onTheme: (String) -> Unit,
    onFont: (String) -> Unit,
    timePicker: Sheet.TimePicker? = null,
    onPickTime: (String, String) -> Unit = { _, _ -> },
    onCancelTime: () -> Unit = {},
    onConfirmTime: () -> Unit = {},
) {
    val colors = AppTheme.colors
    val state = ui.state
    val budget = ui.budget ?: return

    SheetScaffold("Atur", "PENGATURAN", onDismiss = onDismiss) {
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
                            .border(1.dp, if (active) colors.greenLine else colors.line, RoundedCornerShape(Radius.small))
                            .clickable(role = Role.RadioButton) { onFont(key) }
                            .semantics { contentDescription = "Ukuran teks ${labels[index]}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Aa", style = AppTheme.typography.body.copy(fontSize = (17 * scale).sp), color = if (active) colors.green else colors.text2)
                    }
                }
            }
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
                    RowIconButton(AppIcon.Edit, "Ubah dompet") { onEditWallet(wallet.id) }
                    RowIconButton(AppIcon.Trash, "Hapus dompet") { onDeleteWallet(wallet.id) }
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
                SettingsActionButton("Atur Izin Notifikasi", onRequestNotifications, Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Jadwal pengingat", modifier = Modifier.weight(1f), style = AppTheme.typography.foot, color = colors.text2)
                ToggleSwitch(state.notifications.enabled, { onToggleNotifications() })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                for (time in state.notifications.times) {
                    Row(
                        modifier = Modifier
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
                TimePickerPanel(
                    time = timePicker.time,
                    onPick = onPickTime,
                    onCancel = onCancelTime,
                    onConfirm = onConfirmTime,
                )
            }
            Spacer(Modifier.height(Spacing.s2))
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onResetTimes),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("Kembalikan ke default", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = colors.green)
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
    var name by remember(sheet) { mutableStateOf(wallet?.name ?: "") }
    var amount by remember(sheet) { mutableStateOf(Money.formatInput(wallet?.amount ?: 0L)) }
    var allowance by remember(sheet) { mutableStateOf(Money.formatInput(wallet?.dailyAllowance ?: 0L)) }
    var error by remember(sheet) { mutableStateOf("") }

    SheetScaffold(
        title = if (wallet != null) "Ubah dompet" else "Dompet baru",
        eyebrow = "DOMPET",
        onDismiss = onDismiss,
    ) {
        FieldLabel("Nama dompet")
        Spacer(Modifier.height(Spacing.s1))
        com.dompetjatah.app.ui.components.AppTextField(name, { name = it }, placeholder = "Dompet Utama", maxLength = 32)
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel("Saldo awal")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(amount, { amount = Money.formatInput(it) }, placeholder = "3.000.000")
        Spacer(Modifier.height(Spacing.s3))
        FieldLabel("Jatah harian", optional = "(opsional)")
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(allowance, { allowance = Money.formatInput(it) }, placeholder = "100.000")
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton("Simpan dompet", modifier = Modifier.weight(1f), onClick = {
                val parsedAmount = Money.parseInput(amount)
                val parsedAllowance = Money.parseInput(allowance)
                if (!Money.isSafe(parsedAmount) || parsedAmount <= 0 || parsedAllowance < 0) {
                    error = "Masukkan saldo dan jatah harian yang valid."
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
    SheetScaffold("Atur kategori", "KATEGORI", onDismiss = onDismiss) {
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
                title = if (special) "$name  ·  Khusus" else name,
            ) {
                RowIconButton(AppIcon.Edit, "Ubah kategori") { onEdit(name) }
                RowIconButton(AppIcon.Trash, "Hapus kategori") { onDelete(name) }
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(label = "Kembali", onClick = onBack, modifier = Modifier.weight(1f))
            PrimaryButton("Tambah kategori", onClick = onAdd, modifier = Modifier.weight(1f))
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
    var name by remember(sheet) { mutableStateOf(sheet.editingName ?: "") }
    var special by remember(sheet) {
        mutableStateOf(sheet.editingName != null && state.categories.specialExpense.contains(sheet.editingName))
    }
    var error by remember(sheet) { mutableStateOf("") }

    SheetScaffold(
        title = if (sheet.editingName != null) "Ubah kategori" else "Kategori baru",
        eyebrow = "KATEGORI",
        onDismiss = onDismiss,
    ) {
        FieldLabel("Nama kategori")
        Spacer(Modifier.height(Spacing.s1))
        com.dompetjatah.app.ui.components.AppTextField(name, { name = it }, maxLength = 32)
        if (sheet.type == "expense") {
            Spacer(Modifier.height(Spacing.s3))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.small))
                    .background(colors.field)
                    .border(1.dp, colors.line, RoundedCornerShape(Radius.small))
                    .clickable { special = !special }
                    .padding(Spacing.s3),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (special) colors.green else Color.Transparent)
                        .border(1.dp, colors.fieldLine, RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.size(Spacing.s2))
                Column {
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
            PrimaryButton("Simpan kategori", modifier = Modifier.weight(1f), onClick = {
                val message = onSave(name, special)
                if (message != null) error = message
            })
        }
    }
}
