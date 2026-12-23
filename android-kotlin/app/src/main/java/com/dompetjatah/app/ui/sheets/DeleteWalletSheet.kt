package com.dompetjatah.app.ui.sheets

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

    SheetScaffold(title = "Hapus ${wallet.name}?", onDismiss = onDismiss, centered = true) {
        Text(
            if (removal.isLast) {
                "Ini dompet terakhirmu. Setelah dihapus, kamu mulai lagi dari membuat dompet baru."
            } else {
                "Saldo dan catatan dompet ini ikut terhapus. Total saldomu menjadi ${Money.rupiah(removal.totalAfter)}."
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
            LossRow("Saldo", Money.rupiah(removal.balance), strong = true)
            LossRow("Pengeluaran", "${removal.expenses} catatan")
            LossRow("Pemasukan", "${removal.incomes} catatan")
        }
        if (removal.keptTransfers > 0) {
            Spacer(Modifier.height(Spacing.s2))
            SheetNote(
                "${removal.keptTransfers} transfer dengan dompet lain tetap disimpan supaya saldo dompet itu tidak berubah.",
            )
        }
        Spacer(Modifier.height(Spacing.s4))
        FieldLabel("Ketik \u201C${wallet.name}\u201D untuk menghapus")
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(
            value = typed,
            onValueChange = { typed = it; error = "" },
            label = "Ketik nama dompet ${wallet.name} untuk menghapus",
        )
        Spacer(Modifier.height(Spacing.s2))
        SheetNote("Tidak bisa dibatalkan setelah dihapus.")
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s2))
            FormError(error)
        }
        Spacer(Modifier.height(Spacing.s3))
        SheetActions {
            OutlineButton("Batal", onDismiss, Modifier.weight(1f))
            DangerButton(
                "Hapus",
                modifier = Modifier.weight(1f),
                filled = true,
                enabled = matches,
                onClick = {
                    haptic.performHapticFeedback(Haptic.confirm)
                    if (!onDelete()) error ="Dompet belum terhapus karena penyimpanan gagal. Periksa ruang perangkat, lalu coba lagi."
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
