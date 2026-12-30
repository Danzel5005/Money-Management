package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Goal
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.freeBalance
import com.dompetjatah.app.domain.getWalletBalance
import com.dompetjatah.app.domain.monthlySuggestion
import com.dompetjatah.app.domain.newId
import com.dompetjatah.app.domain.setAside
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.Sheet
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DELETED_WALLET
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.DateField
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.SwitchRow
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

@Composable
fun GoalsSheet(ui: UiState, onDismiss: () -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    SheetScaffold(t("Target tabungan"), onDismiss = onDismiss) {
        if (ui.state.goals.isEmpty()) {
            EmptyInline(AppIcon.Wallet, t("Belum ada target"), t("Kumpulkan uang untuk satu tujuan, misalnya HP baru atau liburan."))
        }
        ui.state.goals.forEachIndexed { index, goal ->
            if (index > 0) Hairline()
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .pressClickable(onClick = { onOpen(goal.id) })
                    .padding(vertical = Spacing.s3),
            ) {
                Text(goal.name, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
                Spacer(Modifier.height(Spacing.s1))
                GoalProgress(ui, goal)
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        PrimaryButton(t("Tambah target"), onAdd)
    }
}

/** Bar, amounts, and where the money is. */
@Composable
internal fun GoalProgress(ui: UiState, goal: Goal) {
    val colors = AppTheme.colors
    val collected = goal.collected(ui.state)
    val share = (collected.toFloat() / maxOf(goal.target, 1L)).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(colors.tintTrack)) {
        Box(Modifier.fillMaxWidth(share).height(8.dp).clip(RoundedCornerShape(4.dp)).background(colors.green))
    }
    Spacer(Modifier.height(Spacing.s1))
    Text(
        t("{0} dari {1} ({2}%)", Money.rupiah(collected), Money.rupiah(goal.target), (share * 100).toInt()),
        style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
        color = colors.ink,
    )
    val wallet = ui.wallets.firstOrNull { it.id == goal.walletId }?.name ?: DELETED_WALLET
    val suggestion = monthlySuggestion(goal.target, collected, goal.deadline, Dates.now())
    Text(
        listOfNotNull(
            if (goal.separate) t("Dompet {0}", wallet) else t("Disisihkan di {0}", wallet),
            when {
                collected >= goal.target -> t("Target tercapai")
                suggestion != null -> t("Sekitar {0} per bulan sampai {1}", Money.rupiah(suggestion), Dates.parseKey(goal.deadline!!)?.let { Dates.short(it) }.orEmpty())
                goal.deadline != null -> t("Tenggat sudah lewat")
                else -> null
            },
        ).joinToString(" \u00B7 "),
        style = AppTheme.typography.foot,
        color = colors.text3,
    )
}

/** One goal: put money in, take it out, or change the goal. */
@Composable
fun GoalDetailSheet(
    ui: UiState,
    sheet: Sheet.GoalDetail,
    onDismiss: () -> Unit,
    onMove: (goal: Goal, delta: Long) -> String?,
    onTransfer: (walletId: String) -> Unit,
    onEdit: () -> Unit,
) {
    val goal = ui.state.goals.firstOrNull { it.id == sheet.id } ?: return
    var amount by rememberSaveable(sheet) { mutableStateOf("") }
    var error by rememberSaveable(sheet) { mutableStateOf("") }
    SheetScaffold(goal.name, onDismiss = onDismiss) {
        GoalProgress(ui, goal)
        Spacer(Modifier.height(Spacing.s4))
        if (goal.separate) {
            SheetNote(t("Seluruh saldo dompet ini dihitung sebagai tabungan. Isi atau ambil lewat Transfer."))
            Spacer(Modifier.height(Spacing.s3))
            PrimaryButton(t("Transfer ke dompet ini"), { onTransfer(goal.walletId) })
        } else {
            val wallet = ui.wallets.firstOrNull { it.id == goal.walletId }
            val balance = wallet?.let { getWalletBalance(it, ui.expenses) } ?: 0L
            val aside = setAside(ui.state.goals, goal.walletId)
            FieldLabel(t("Nominal"))
            Spacer(Modifier.height(Spacing.s1))
            MoneyField(amount, { amount = Money.formatInput(it); error = "" }, placeholder = "100.000", large = true, label = t("Nominal"))
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(
                if (balance < aside) t("Saldo {0} lebih kecil dari tabungannya. Sebagian sudah terpakai.", wallet?.name.orEmpty())
                else t("Saldo {0} tetap {1}. Yang masih bebas {2}.", wallet?.name.orEmpty(), Money.rupiah(balance), Money.rupiah(freeBalance(balance, aside))),
            )
            Spacer(Modifier.height(Spacing.s2))
            FormError(error)
            Spacer(Modifier.height(Spacing.s2))
            val typed = Money.parseInput(amount)
            fun move(delta: Long) {
                error = onMove(goal, delta).orEmpty()
                if (error.isEmpty()) amount = ""
            }
            SheetActions {
                OutlineButton(t("Ambil kembali"), { move(-typed) }, Modifier.weight(1f), enabled = typed > 0)
                PrimaryButton(t("Sisihkan"), { move(typed) }, Modifier.weight(1f), enabled = typed > 0)
            }
        }
        Spacer(Modifier.height(Spacing.s3))
        SettingsActionButton(t("Ubah target"), onEdit, Modifier.fillMaxWidth())
    }
}

@Composable
fun GoalFormSheet(ui: UiState, sheet: Sheet.GoalForm, onDismiss: () -> Unit, onSave: (Goal) -> String?, onDelete: (Goal) -> Unit) {
    val editing = sheet.editingId?.let { id -> ui.state.goals.firstOrNull { it.id == id } }
    var name by rememberSaveable(sheet) { mutableStateOf(editing?.name ?: "") }
    var target by rememberSaveable(sheet) { mutableStateOf(Money.formatInput(editing?.target ?: 0L)) }
    var separate by rememberSaveable(sheet) { mutableStateOf(editing?.separate ?: false) }
    var walletId by rememberSaveable(sheet) { mutableStateOf(editing?.walletId ?: ui.wallets.firstOrNull()?.id ?: "") }
    var deadline by rememberSaveable(sheet) { mutableStateOf(editing?.deadline ?: "") }
    var error by rememberSaveable(sheet) { mutableStateOf("") }
    // Money already set aside belongs to that wallet.
    val fixed = (editing?.saved ?: 0L) > 0

    SheetScaffold(if (editing != null) t("Ubah target") else t("Tambah target"), onDismiss = onDismiss) {
        FieldLabel(t("Nama target"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it; error = "" }, placeholder = t("Contoh: liburan"), maxLength = 40, label = t("Nama target"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Yang ingin dikumpulkan"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(target, { target = Money.formatInput(it); error = "" }, placeholder = "6.000.000", label = t("Yang ingin dikumpulkan"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Uangnya disimpan"))
        Spacer(Modifier.height(Spacing.s1))
        if (fixed) {
            SheetNote(t("Sudah ada uang yang disisihkan di {0}. Ambil kembali dulu untuk mengganti dompetnya.", ui.wallets.firstOrNull { it.id == walletId }?.name.orEmpty()))
        } else {
            SegmentedChoice(
                options = listOf(SelectOption("in", t("Di dalam dompet")), SelectOption("own", t("Dompet terpisah"))),
                selected = if (separate) "own" else "in",
                onSelect = { separate = it == "own"; error = "" },
            )
            Spacer(Modifier.height(Spacing.s2))
            SelectField(
                value = walletId,
                options = ui.wallets.map { SelectOption(it.id, it.name) },
                onSelect = { walletId = it; error = "" },
                ariaLabel = t("Pilih dompet tabungan"),
            )
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(
                if (separate) t("Seluruh saldo dompet ini dihitung sebagai tabungan, dan hanya untuk satu target.")
                else t("Saldo dompet tetap utuh, tapi uang yang disisihkan tidak dihitung di perkiraan sisa hari."),
            )
        }
        Spacer(Modifier.height(Spacing.s3))

        SwitchRow(t("Pakai tenggat"), deadline.isNotEmpty(), {
            deadline = if (deadline.isEmpty()) Dates.key(Dates.addMonthsClamped(Dates.now(), 6)) else ""
        })
        if (deadline.isNotEmpty()) {
            DateField(deadline, { deadline = it }, label = t("Tenggat"))
            monthlySuggestion(Money.parseInput(target), editing?.collected(ui.state) ?: 0L, deadline, Dates.now())?.let {
                Spacer(Modifier.height(Spacing.s1))
                SheetNote(t("Sisihkan sekitar {0} per bulan.", Money.rupiah(it)))
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            if (editing != null) {
                DangerButton(
                    t("Hapus"),
                    onClick = { onDelete(editing) },
                    modifier = Modifier.weight(1f),
                    leading = { Icon(AppIcon.Trash, size = 17.dp, color = AppTheme.colors.red) },
                )
            }
            PrimaryButton(t("Simpan"), modifier = Modifier.weight(1f), onClick = {
                val goal = (editing ?: Goal(newId(), "", 0L, walletId, separate)).copy(
                    name = name.trim(),
                    target = Money.parseInput(target),
                    walletId = walletId,
                    separate = separate,
                    deadline = deadline.ifEmpty { null },
                )
                error = onSave(goal).orEmpty()
            })
        }
    }
}
