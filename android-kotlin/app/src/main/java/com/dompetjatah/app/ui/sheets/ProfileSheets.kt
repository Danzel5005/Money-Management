package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.ProfileRow
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.Haptic
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SelectField
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.rememberHaptic
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

/** The list in Pengaturan. Only the open profile can be renamed or deleted: the others may have a PIN. */
@Composable
fun ProfileSection(ui: UiState, onOpen: (Int) -> Unit, onEdit: (Int?) -> Unit, onDelete: () -> Unit) {
    val colors = AppTheme.colors
    SheetSection(null) {
        for (profile in ui.profiles) {
            val open = profile.id == ui.profileId
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = Spacing.s1),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                        Text(
                            profile.name,
                            Modifier.weight(1f, fill = false),
                            style = AppTheme.typography.body,
                            fontWeight = if (open) FontWeight.Bold else FontWeight.Medium,
                            color = colors.ink,
                        )
                        if (open) Icon(AppIcon.Check, size = 16.dp, color = colors.green)
                    }
                    val detail = when {
                        open -> t("Sedang dipakai")
                        profile.locked -> t("Terkunci PIN")
                        else -> null
                    }
                    if (detail != null) Text(detail, style = AppTheme.typography.foot, color = colors.text2)
                }
                if (open) {
                    RowIconButton(AppIcon.Edit, t("Ubah nama profil {0}", profile.name)) { onEdit(profile.id) }
                    if (profile.id != Profiles.FIRST) {
                        RowIconButton(AppIcon.Trash, t("Hapus profil {0}", profile.name)) { onDelete() }
                    }
                } else {
                    SettingsActionButton(
                        t("Buka"),
                        { onOpen(profile.id) },
                        Modifier.semantics { contentDescription = t("Buka profil {0}", profile.name) },
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.s2))
        if (ui.profiles.size < Profiles.MAX) {
            SettingsActionButton(t("Buat profil baru"), { onEdit(null) }, Modifier.fillMaxWidth())
        } else {
            SheetNote(t("Sudah {0} profil, itu batasnya. Hapus satu untuk membuat yang baru.", Profiles.MAX))
        }
        Spacer(Modifier.height(Spacing.s2))
        SheetNote(t("Tiap profil punya dompet, pengaturan, dan PIN sendiri. Auto-catat dan widget mengikuti profil yang terakhir dibuka. Pengingat semua profil tetap muncul, dengan nama profilnya."))
    }
}

/** Another way in where Pengaturan cannot be reached: the lock and the first-wallet screen. */
@Composable
fun ProfileSwitch(profiles: List<ProfileRow>, current: Int, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (profiles.size < 2) return
    Column(modifier) {
        FieldLabel(t("Profil"))
        Spacer(Modifier.height(Spacing.s1))
        SelectField(
            value = current.toString(),
            options = profiles.map { SelectOption(it.id.toString(), it.name) },
            onSelect = { if (it != current.toString()) onOpen(it.toInt()) },
            ariaLabel = t("Profil"),
        )
    }
}

@Composable
fun ProfileFormSheet(ui: UiState, rename: Boolean, onDismiss: () -> Unit, onSave: (String) -> String?) {
    val current = ui.profiles.firstOrNull { it.id == ui.profileId }?.name.orEmpty()
    var name by rememberSaveable(rename) { mutableStateOf(if (rename) current else "") }
    var error by rememberSaveable(rename) { mutableStateOf("") }
    SheetScaffold(if (rename) t("Ubah nama profil") else t("Profil baru"), onDismiss, centered = true) {
        FieldLabel(t("Nama profil"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it; error = "" }, placeholder = t("Contoh: Usaha"), maxLength = 24, label = t("Nama profil"))
        if (!rename) {
            Spacer(Modifier.height(Spacing.s2))
            SheetNote(t("Mulai dari nol: buat dompet pertamanya, lalu pasang PIN di Pengaturan kalau perlu."))
        }
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(t("Batal"), onDismiss, Modifier.weight(1f))
            PrimaryButton(if (rename) t("Simpan") else t("Buat profil"), { error = onSave(name).orEmpty() }, Modifier.weight(1f))
        }
    }
}

/** Everything of one profile goes at once, so it asks for the name like deleting a wallet does. */
@Composable
fun DeleteProfileSheet(ui: UiState, onDismiss: () -> Unit, onDelete: () -> Boolean) {
    val name = remember { ui.profiles.firstOrNull { it.id == ui.profileId }?.name.orEmpty() }
    var typed by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    val haptic = rememberHaptic()
    SheetScaffold(t("Hapus {0}?", name), onDismiss, centered = true) {
        Text(
            t("{0} dompet dan {1} catatan di profil ini terhapus, beserta pengaturan dan PIN-nya. Profil lain tidak berubah.", ui.wallets.size, ui.expenses.size),
            style = AppTheme.typography.sub,
            color = AppTheme.colors.text2,
        )
        Spacer(Modifier.height(Spacing.s4))
        FieldLabel(t("Ketik \u201C{0}\u201D untuk menghapus", name))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(typed, { typed = it; error = "" }, label = t("Ketik nama profil {0} untuk menghapus", name))
        Spacer(Modifier.height(Spacing.s2))
        SheetNote(t("Tidak bisa dibatalkan setelah dihapus. Berkas cadangan di folder Download tetap ada."))
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s2))
            FormError(error)
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(t("Batal"), onDismiss, Modifier.weight(1f))
            DangerButton(
                t("Hapus"),
                {
                    haptic.performHapticFeedback(Haptic.confirm)
                    if (!onDelete()) error = t("Penyimpanan gagal. Periksa ruang penyimpanan.")
                },
                Modifier.weight(1f),
                filled = true,
                enabled = typed.trim().equals(name, ignoreCase = true),
            )
        }
    }
}
