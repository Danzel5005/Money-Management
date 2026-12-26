package com.dompetjatah.app.ui.sheets

import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.walletRemoval
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.Haptic
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.rememberHaptic
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * The warning before a wallet goes: exactly what disappears, what the total will
 * be afterwards, and a delete button that waits for the wallet's name.
 */
@Composable
fun DeleteWalletSheet(
    ui: UiState,
    walletId: String,
    onDismiss: () -> Unit,
    onDelete: () -> Boolean,
) {
    val colors = AppTheme.colors
    // Held from the first frame, so the card keeps its figures while it closes
    // after the wallet itself is already gone.
    val wallet = remember(walletId) { ui.wallets.firstOrNull { it.id == walletId } } ?: return
    val removal = remember(walletId) { walletRemoval(ui.state, walletId) } ?: return
    var typed by rememberSaveable(walletId) { mutableStateOf("") }
    var error by rememberSaveable(walletId) { mutableStateOf("") }
    val haptic = rememberHaptic()
    val matches = typed.trim().equals(wallet.name.trim(), ignoreCase = true)

    SheetScaffold(title = t("Hapus {0}?", wallet.name), onDismiss = onDismiss, centered = true) {
        Text(
            if (removal.isLast) {
                t("Ini dompet terakhirmu. Setelah dihapus, kamu mulai lagi dari membuat dompet baru.")
            } else {
                t("Saldo dan catatan dompet ini ikut terhapus. Total saldomu menjadi {0}.", Money.rupiah(removal.totalAfter))
            },
            style = AppTheme.typography.sub,
            color = colors.text2,
        )
        Spacer(Modifier.height(Spacing.s4))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(colors.dangerPale)
                .padding(Spacing.s3),
            verticalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            LossRow(t("Saldo"), Money.rupiah(removal.balance), strong = true)
            LossRow(t("Pengeluaran"), t("{0} catatan", removal.expenses))
            LossRow(t("Pemasukan"), t("{0} catatan", removal.incomes))
            if (removal.goals.isNotEmpty()) LossRow(t("Target tabungan"), removal.goals.joinToString())
        }
        if (removal.keptTransfers > 0) {
            Spacer(Modifier.height(Spacing.s2))
            SheetNote(
                t("{0} transfer dengan dompet lain tetap disimpan supaya saldo dompet itu tidak berubah.", removal.keptTransfers),
            )
        }
        Spacer(Modifier.height(Spacing.s4))
        FieldLabel(t("Ketik \u201C{0}\u201D untuk menghapus", wallet.name))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(
            value = typed,
            onValueChange = { typed = it; error = "" },
            label = t("Ketik nama dompet {0} untuk menghapus", wallet.name),
        )
        Spacer(Modifier.height(Spacing.s2))
        SheetNote(t("Tidak bisa dibatalkan setelah dihapus."))
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s2))
            FormError(error)
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton(t("Batal"), onDismiss, Modifier.weight(1f))
            DangerButton(
                t("Hapus"),
                modifier = Modifier.weight(1f),
                filled = true,
                enabled = matches,
                onClick = {
                    haptic.performHapticFeedback(Haptic.confirm)
                    if (!onDelete()) error =t("Dompet belum terhapus karena penyimpanan gagal. Periksa ruang penyimpanan, lalu coba lagi.")
                },
            )
        }
    }
}

@Composable
private fun LossRow(label: String, value: String, strong: Boolean = false) {
    val colors = AppTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = AppTheme.typography.foot, color = colors.text2)
        Text(
            value,
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold,
            color = if (strong) colors.red else colors.ink,
        )
    }
}
