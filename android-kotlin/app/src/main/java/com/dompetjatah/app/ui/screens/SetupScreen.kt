package com.dompetjatah.app.ui.screens

import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import androidx.compose.ui.text.style.TextAlign
import com.dompetjatah.app.ui.components.DangerButton
import com.dompetjatah.app.ui.components.PageHeading
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.FormError
import com.dompetjatah.app.ui.components.MoneyField
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

/**
 * First run, ported from `renderSetup`.
 *
 * One wallet, one balance, one daily allowance, the only three things the rest
 * of the app cannot work without. Copy is verbatim.
 */
@Composable
fun SetupScreen(
    onCreate: (String, Long, Long?) -> String?,
    modifier: Modifier = Modifier,
    /** The way back to another profile. */
    switch: @Composable (Modifier) -> Unit = {},
    onDeleteProfile: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    var name by rememberSaveable { mutableStateOf("Dompet Utama") }
    var amount by rememberSaveable { mutableStateOf("") }
    var allowance by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.s6, vertical = Spacing.s6),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.green),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Wallet, size = 21.dp, color = Color.White)
            }
            Spacer(Modifier.size(Spacing.s3))
            Row {
                Text("Dompet ", style = AppTheme.typography.title, fontWeight = FontWeight.ExtraBold, color = colors.ink, letterSpacing = (-1).sp)
                Text("DEN", style = AppTheme.typography.title, fontWeight = FontWeight.ExtraBold, color = colors.green, letterSpacing = (-1).sp)
            }
        }
        Spacer(Modifier.height(Spacing.s8))
        switch(Modifier.padding(bottom = Spacing.s6))
        PageHeading(
            t("Buat dompet pertamamu"),
            t("Isi saldo yang kamu punya sekarang. Dari situ aplikasi menghitung jatah harian dan berapa hari uangmu cukup."),
        )
        Spacer(Modifier.height(Spacing.s2))

        FieldLabel(t("Nama dompet"))
        Spacer(Modifier.height(Spacing.s1))
        AppTextField(name, { name = it }, maxLength = 32, label = t("Nama dompet"))
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Saldo awal"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(
            value = amount,
            onValueChange = { amount = Money.formatInput(it); error = "" },
            placeholder = "3.000.000",
            label = t("Saldo awal"),
        )
        Spacer(Modifier.height(Spacing.s3))

        FieldLabel(t("Jatah harian"), optional = t("(opsional)"))
        Spacer(Modifier.height(Spacing.s1))
        MoneyField(
            value = allowance,
            onValueChange = { allowance = Money.formatInput(it); error = "" },
            placeholder = "100.000",
            label = t("Jatah harian, opsional"),
        )
        Spacer(Modifier.height(Spacing.s2))
        FormError(error)
        Spacer(Modifier.height(Spacing.s2))
        PrimaryButton(t("Buat dompet"), onClick = {
            val parsedAmount = Money.parseInput(amount)
            val parsedAllowance = if (allowance.isBlank()) 0L else Money.parseInput(allowance)
            if (!Money.isSafe(parsedAmount) || parsedAmount <= 0 || parsedAllowance < 0) {
                error = t("Isi saldo awal lebih dari Rp0.")
                return@PrimaryButton
            }
            keyboard?.hide()
            error = onCreate(name, parsedAmount, parsedAllowance) ?: ""
        })
        Spacer(Modifier.height(Spacing.s4))
        Text(
            t("Disimpan di HP-mu, tanpa perlu akun."),
            modifier = Modifier.fillMaxWidth(),
            style = AppTheme.typography.foot,
            color = colors.text4,
            textAlign = TextAlign.Center,
        )
        if (onDeleteProfile != null) {
            Spacer(Modifier.height(Spacing.s6))
            DangerButton(t("Hapus profil ini"), onDeleteProfile, Modifier.fillMaxWidth())
        }
    }
}
