package com.dompetjatah.app.ui.screens

import com.dompetjatah.app.t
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.daysUntil
import com.dompetjatah.app.domain.dueLabel
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.IconTile
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing

/** Every bill with its next due date, the most urgent first. */
@Composable
fun BillsCard(bills: List<Bill>, todayKey: String, onOpen: (id: String, due: String) -> Unit, onAdd: () -> Unit) {
    Card(contentPadding = Spacing.s4) {
        Text(
            t("Tagihan dan cicilan"),
            modifier = Modifier.semantics { heading() },
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.ink,
        )
        if (bills.isEmpty()) {
            EmptyInline(AppIcon.Bell, t("Belum ada tagihan"), t("Tambahkan supaya jatuh temponya tampil di kalender dan diingatkan."))
        } else {
            Spacer(Modifier.height(Spacing.s2))
            BillList(bills.sortedWith(compareBy({ it.nextDue() == null }, { it.shownDue() })).map { it to it.shownDue() }, todayKey, onOpen)
        }
        Spacer(Modifier.height(Spacing.s2))
        OutlineButton(t("Tambah tagihan"), onAdd)
    }
}

@Composable
fun BillList(rows: List<Pair<Bill, String>>, todayKey: String, onOpen: (id: String, due: String) -> Unit) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, (bill, due) ->
            if (index > 0) Hairline(Modifier.padding(start = 48.dp))
            val paid = bill.isPaid(due)
            val late = !paid && daysUntil(due, todayKey) < 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .pressClickable(onClick = { onOpen(bill.id, due) })
                    .padding(vertical = Spacing.s2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
            ) {
                when {
                    paid -> IconTile(AppIcon.Check, colors.green, colors.greenPale)
                    late -> IconTile(AppIcon.Bell, colors.red, colors.dangerPale)
                    else -> IconTile(AppIcon.Bell, colors.text2, colors.tintNeutral)
                }
                Column(Modifier.weight(1f)) {
                    Text(bill.name, style = AppTheme.typography.body, fontWeight = FontWeight.Medium, color = colors.ink)
                    Text(
                        listOfNotNull(Money.rupiah(bill.amount), bill.progress(due)).joinToString(" \u00B7 "),
                        style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                        color = colors.text3,
                    )
                    Text(
                        dueText(bill, due, todayKey),
                        style = AppTheme.typography.foot,
                        color = when {
                            paid -> colors.green
                            late -> colors.red
                            else -> colors.text3
                        },
                    )
                }
            }
        }
    }
}

/** "5 Jan 2027, lewat 3 hari" */
fun dueText(bill: Bill, due: String, todayKey: String): String {
    val date = Dates.parseKey(due)?.let(Dates::short) ?: due
    return "$date, " + when {
        bill.nextDue() == null -> t("semua sudah lunas")
        bill.isPaid(due) -> t("sudah lunas")
        else -> dueLabel(due, todayKey)
    }
}
