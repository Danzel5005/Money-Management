package com.dompetjatah.app.ui.components

import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.KIND_ADJUSTMENT
import com.dompetjatah.app.domain.KIND_DEBT
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import com.dompetjatah.app.domain.Wallet
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * One transaction row, ported from `expenseRow()`.
 *
 * Copy and order are fixed: "17 Des 2026 \u00B7 12.30 \u00B7 Dompet Utama \u00B7 Makan siang"
 * under the category name, amount on the right, edit affordance last. In a narrow
 * column (landscape detail pane, 320dp phones, large fonts) the amount moves under
 * the name, so the name is never squeezed to a few letters.
 */
@Composable
fun ExpenseRow(
    entry: Entry,
    wallets: List<Wallet>,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** Leaves out the date and the wallet, where the list already says them. */
    brief: Boolean = false,
) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val date = Dates.parseKey(entry.date)
    val time = Dates.parseTime(entry.time)
    val dateLabel = date?.let { Dates.short(it) } ?: entry.date
    val timeLabel = time?.let { Dates.timeLabel(it.first, it.second) } ?: (entry.time ?: "")
    val note = entry.note?.takeIf { it.isNotBlank() }

    BoxWithConstraints(modifier.fillMaxWidth()) {
    val stacked = maxWidth < NARROW_ROW * LocalDensity.current.fontScale
    val amount: @Composable () -> Unit = {
        Text(
            text = when (entry.type) {
                TYPE_TRANSFER -> ""
                TYPE_INCOME -> "+"
                else -> "-"
            } + Money.rupiah(entry.amount),
            style = typography.body.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = when (entry.type) {
                TYPE_TRANSFER -> colors.blue
                TYPE_INCOME -> colors.green
                else -> colors.ink
            },
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 52.dp else 56.dp)
            .padding(vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (entry.type == TYPE_TRANSFER) {
            MarkCell(
                label = null,
                icon = AppIcon.Swap,
                ink = colors.blue,
                background = colors.bluePale,
                size = if (compact) 32.dp else 36.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = walletLabel(entry, wallets),
                    style = typography.body,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    if (!brief) append("$dateLabel \u00B7 ")
                    append("Transfer")
                    if (note != null) append(" \u00B7 $note")
                    if ((entry.fee ?: 0L) > 0) append(t(" \u00B7 Biaya {0}", Money.rupiah(entry.fee!!)))
                }
                if (stacked) amount()
                Spacer(Modifier.size(Spacing.s1))
                Text(meta, style = typography.foot, color = colors.text3, maxLines = META_LINES, overflow = TextOverflow.Ellipsis)
            }
            if (!stacked) amount()
            EditAffordance(t("Ubah transfer")) { onEdit(entry.id) }
            return@Row
        }

        val category = entry.category ?: "Lainnya"
        MarkCell(
            label = entryTitle(entry).take(1).uppercase(),
            icon = null,
            ink = categoryInk(category),
            background = categoryTint(category),
            size = if (compact) 32.dp else 36.dp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = entryTitle(entry),
                style = typography.body,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (stacked) amount()
            val meta = listOfNotNull(
                dateLabel.takeIf { !brief },
                timeLabel.takeIf { it.isNotEmpty() },
                walletLabel(entry, wallets).takeIf { !brief },
                note.takeIf { entry.kind != KIND_ADJUSTMENT },
            ).joinToString(" \u00B7 ")
            if (meta.isNotEmpty()) Spacer(Modifier.size(Spacing.s1))
            if (meta.isNotEmpty()) Text(meta, style = typography.foot, color = colors.text3, maxLines = META_LINES, overflow = TextOverflow.Ellipsis)
        }
        if (!stacked) amount()
        EditAffordance(if (entry.kind != KIND_ADJUSTMENT) t("Ubah transaksi") else t("Hapus penyesuaian saldo")) { onEdit(entry.id) }
    }
    }
}

/** Date, time and wallet fill two lines on a phone; the third keeps the note readable. */
private const val META_LINES = 3

/** What a record is called in a list. */
fun entryTitle(entry: Entry): String = when {
    entry.isTransfer -> "Transfer"
    entry.kind == KIND_ADJUSTMENT -> t("Penyesuaian saldo")
    entry.kind == KIND_DEBT -> t("Utang-piutang")
    else -> categoryLabel(entry.category ?: "Lainnya")
}

/** The wallet of a record, or both sides of a transfer. */
fun walletLabel(entry: Entry, wallets: List<Wallet>): String {
    fun name(id: String?) = wallets.firstOrNull { it.id == id }?.name ?: DELETED_WALLET
    return if (entry.isTransfer) "${name(entry.fromWalletId)} \u2192 ${name(entry.toWalletId)}" else if (entry.walletId == null) t("Tanpa dompet") else name(entry.walletId)
}

/** The other side of a transfer whose wallet is gone; the transfer itself is kept. */
val DELETED_WALLET get() = t("Dompet dihapus")

/** Below this row width (at 1x font) the amount gets its own line. */
private val NARROW_ROW = 290.dp

@Composable
private fun EditAffordance(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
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
    intro: Intro? = null,
    /** Where these rows come in the order of [intro]. */
    introFrom: Int = 0,
) {
    val places = remember(entries) { entries.withIndex().associate { (index, entry) -> entry.id to index } }
    MovingRows(entries, Entry::id, modifier) { entry ->
        val index = places[entry.id] ?: 0
        Column(Modifier.comesIn(intro, introFrom + index)) {
            if (index > 0) Hairline(Modifier.padding(start = 48.dp))
            ExpenseRow(entry, wallets, onEdit, compact = compact)
        }
    }
}

/** A legend chip: a coloured square plus a word. */
@Composable
fun LegendItem(label: String, color: Color, modifier: Modifier = Modifier, outlined: Boolean = false, symbol: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // A status is known by its mark, as in the grid; the dot is only for what has none.
        if (symbol != null) {
            Text(symbol, style = AppTheme.typography.foot, fontWeight = FontWeight.Bold, color = color)
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .then(if (outlined) Modifier.background(Color.Transparent) else Modifier.background(color))
                    .then(if (outlined) Modifier.border(1.dp, color, RoundedCornerShape(3.dp)) else Modifier),
            )
        }
        Text(label, style = AppTheme.typography.foot, color = AppTheme.colors.text3)
    }
}
