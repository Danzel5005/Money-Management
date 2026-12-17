package com.dompetjatah.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import androidx.compose.foundation.clickable

/**
 * One transaction row, ported from `expenseRow()`.
 *
 * Copy and order are fixed: "17 Des 2026 \u00B7 12.30 \u00B7 Dompet Utama \u00B7 Makan siang"
 * under the category name, amount on the right, edit affordance last.
 */
@Composable
fun ExpenseRow(
    entry: Entry,
    wallets: List<Wallet>,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val date = Dates.parseKey(entry.date)
    val time = Dates.parseTime(entry.time)
    val dateLabel = date?.let { Dates.short(it) } ?: entry.date
    val timeLabel = time?.let { Dates.timeLabel(it.first, it.second) } ?: (entry.time ?: "")
    val note = entry.note?.takeIf { it.isNotBlank() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 52.dp else 56.dp)
            .padding(vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (entry.type == TYPE_TRANSFER) {
            val from = wallets.firstOrNull { it.id == entry.fromWalletId }?.name ?: "Dompet"
            val to = wallets.firstOrNull { it.id == entry.toWalletId }?.name ?: "Dompet"
            MarkCell(
                label = null,
                icon = AppIcon.Swap,
                ink = colors.blue,
                background = colors.bluePale,
                size = if (compact) 32.dp else 36.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = "$from \u2192 $to",
                    style = typography.body,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    append(dateLabel)
                    append(" \u00B7 Transfer")
                    if (note != null) append(" \u00B7 $note")
                    if ((entry.fee ?: 0L) > 0) append(" \u00B7 Biaya ${Money.rupiah(entry.fee!!)}")
                }
                Spacer(Modifier.size(Spacing.s1))
                Text(meta, style = typography.foot, color = colors.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = Money.rupiah(entry.amount),
                style = typography.body.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = colors.blue,
                textAlign = TextAlign.End,
            )
            EditAffordance("Edit transfer") { onEdit(entry.id) }
            return@Row
        }

        val walletName = wallets.firstOrNull { it.id == entry.walletId }?.name ?: "Dompet"
        val isIncome = entry.type == TYPE_INCOME
        val category = entry.category ?: "Lainnya"
        MarkCell(
            label = category.take(1).uppercase(),
            icon = null,
            ink = categoryInk(category),
            background = categoryTint(category),
            size = if (compact) 32.dp else 36.dp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = category,
                style = typography.body,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(Spacing.s1))
            val meta = buildString {
                append(dateLabel)
                if (timeLabel.isNotEmpty()) append(" \u00B7 $timeLabel")
                append(" \u00B7 $walletName")
                if (note != null) append(" \u00B7 $note")
            }
            Text(meta, style = typography.foot, color = colors.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = (if (isIncome) "+" else "-") + Money.rupiah(entry.amount),
            style = typography.body.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = if (isIncome) colors.green else colors.ink,
            textAlign = TextAlign.End,
        )
        EditAffordance("Edit transaksi") { onEdit(entry.id) }
    }
}

@Composable
private fun EditAffordance(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcon.Edit, size = 17.dp, color = AppTheme.colors.text3)
    }
}

/** The category square: one letter, or an icon for transfers. */
@Composable
private fun MarkCell(
    label: String?,
    icon: AppIcon?,
    ink: Color,
    background: Color,
    size: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(Radius.control))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, size = size * 0.5f, color = ink)
        } else {
            Text(
                text = label ?: "",
                style = AppTheme.typography.sub,
                fontWeight = FontWeight.Bold,
                color = ink,
            )
        }
    }
}

/** Category ink, matching `.category-*` from the stylesheet. */
@Composable
fun categoryInk(category: String): Color {
    val colors = AppTheme.colors
    return when (category) {
        "Transportasi" -> colors.catTransport
        "Belanja" -> colors.catShop
        "Tagihan", "Biaya Admin" -> colors.catBill
        "Hiburan", "Lainnya" -> colors.catFun
        else -> colors.catFood
    }
}

@Composable
fun categoryTint(category: String): Color {
    val colors = AppTheme.colors
    return when (category) {
        "Transportasi" -> colors.tintBlue
        "Belanja" -> colors.tintPurple
        "Tagihan", "Biaya Admin" -> colors.tintAmber
        "Hiburan", "Lainnya" -> colors.tintRed
        else -> colors.greenPale
    }
}

/** A section of transaction rows, with the inset separators the stylesheet drew. */
@Composable
fun ExpenseList(
    entries: List<Entry>,
    wallets: List<Wallet>,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) Hairline(Modifier.padding(start = 48.dp))
            ExpenseRow(entry, wallets, onEdit, compact = compact)
        }
    }
}

/** A legend chip: a coloured square plus a word. */
@Composable
fun LegendItem(label: String, color: Color, modifier: Modifier = Modifier, outlined: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .then(if (outlined) Modifier.background(Color.Transparent) else Modifier.background(color))
                .then(if (outlined) Modifier.border(1.dp, color, RoundedCornerShape(3.dp)) else Modifier),
        )
        Text(label, style = AppTheme.typography.foot, color = AppTheme.colors.text3)
    }
}
