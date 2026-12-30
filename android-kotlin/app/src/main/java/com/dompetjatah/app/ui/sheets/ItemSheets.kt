package com.dompetjatah.app.ui.sheets

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.ItemIndex
import com.dompetjatah.app.domain.ItemStats
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.NoteItem
import com.dompetjatah.app.domain.daysUntil
import com.dompetjatah.app.domain.indexItems
import com.dompetjatah.app.domain.itemKey
import com.dompetjatah.app.domain.suggestItems
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.UiState
import com.dompetjatah.app.ui.components.AppTextField
import com.dompetjatah.app.ui.components.EmptyInline
import com.dompetjatah.app.ui.components.FieldLabel
import com.dompetjatah.app.ui.components.Hairline
import com.dompetjatah.app.ui.components.InlineRow
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.SegmentedChoice
import com.dompetjatah.app.ui.components.SelectOption
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

private const val PAGE = 30

@Composable
fun rememberItems(ui: UiState): ItemIndex = remember(ui.expenses, ui.state.items) { indexItems(ui.expenses, ui.state.items) }

private fun agoLabel(date: String, today: String): String = when (val days = -daysUntil(date, today)) {
    0 -> t("hari ini")
    1 -> t("kemarin")
    else -> t("{0} hari lalu", days)
}

private fun countLabel(item: ItemStats): String = t("{0} kali", item.count)

/** What an item cost, or that no note ever said so. */
fun itemTotal(item: ItemStats): String = if (item.withoutPrice == item.count) t("Tanpa harga") else Money.rupiah(item.total)

private fun titled(name: String): String = name.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }

/** Under the note field: names to finish the word being typed. */
@Composable
fun ItemSuggestions(note: String, index: ItemIndex, maxLength: Int, onPick: (String) -> Unit) {
    val colors = AppTheme.colors
    val suggestions = remember(note, index) { suggestItems(note, index) }.filter { it.note.length <= maxLength }
    if (suggestions.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.s2).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        for (suggestion in suggestions) {
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(Radius.pill))
                    .border(1.dp, colors.fieldLine, RoundedCornerShape(Radius.pill))
                    .pressClickable(onClick = { onPick(suggestion.note) })
                    .padding(horizontal = Spacing.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(suggestion.name, style = AppTheme.typography.foot, fontWeight = FontWeight.Medium, color = colors.text2, maxLines = 1)
            }
        }
    }
}

/** What the note says was bought. A tap crosses a wrong one out, and takes that back. */
@Composable
fun NoteItems(items: List<NoteItem>, amount: Long, onIgnore: (String, Boolean) -> Unit) {
    if (items.isEmpty()) return
    val colors = AppTheme.colors
    Spacer(Modifier.height(Spacing.s3))
    FieldLabel(t("Barang di catatan"))
    Spacer(Modifier.height(Spacing.s1))
    // Laid out like a receipt, prices in one column. Pills would repeat the category choice above.
    items.forEachIndexed { position, item ->
        if (position > 0) Hairline()
        val state = if (item.ignored) t("Bukan barang") else t("Dihitung sebagai barang")
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(!item.ignored, role = Role.Checkbox) { onIgnore(item.key, !it) }
                .semantics { stateDescription = state },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            Text(
                // "2x", so a bare number does not read as a price.
                listOfNotNull(titled(item.name), item.quantity?.let { if (it.all(Char::isDigit)) it + "x" else it }).joinToString(" \u00B7 "),
                Modifier.weight(1f),
                style = AppTheme.typography.sub,
                textDecoration = if (item.ignored) TextDecoration.LineThrough else null,
                color = if (item.ignored) colors.text3 else colors.ink,
            )
            val price = item.price?.takeUnless { item.ignored }
            Text(
                if (item.ignored) t("Bukan barang") else price?.let { Money.rupiah(it) } ?: t("Tanpa harga"),
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (price == null) FontWeight.Normal else FontWeight.SemiBold,
                color = if (price == null) colors.text3 else colors.ink,
            )
            Icon(if (item.ignored) AppIcon.Plus else AppIcon.Close, size = 16.dp, color = colors.text2)
        }
    }
    Spacer(Modifier.height(Spacing.s1))
    val counted = items.filterNot { it.ignored }
    val sum = counted.sumOf { it.price ?: 0L }
    if (counted.size > 1 && counted.size == items.size && counted.all { it.price != null } && amount > 0 && sum != amount) {
        Text(
            t("Jumlah harga barang {0}, nominalnya {1}.", Money.rupiah(sum), Money.rupiah(amount)),
            style = AppTheme.typography.foot,
            color = colors.warnInk,
        )
        Spacer(Modifier.height(Spacing.s1))
    }
    SheetNote(t("Ketuk yang bukan barang, nanti tidak dihitung lagi."))
}

/** One item with its count and total, used on Laporan and in the list. */
@Composable
fun ItemRow(item: ItemStats, detail: String, onOpen: () -> Unit, rank: Int? = null) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).pressClickable(onClick = onOpen).padding(vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        if (rank != null) {
            Text(rank.toString(), Modifier.width(28.dp), style = AppTheme.typography.foot, color = colors.text3)
        }
        Column(Modifier.weight(1f)) {
            Text(item.name, style = AppTheme.typography.sub, color = colors.ink)
            Text(detail, style = AppTheme.typography.foot, color = colors.text3)
        }
        val priced = item.withoutPrice < item.count
        Text(
            itemTotal(item),
            style = (if (priced) AppTheme.typography.sub else AppTheme.typography.foot).copy(fontFeatureSettings = "tnum"),
            fontWeight = if (priced) FontWeight.SemiBold else FontWeight.Normal,
            color = if (priced) colors.ink else colors.text3,
        )
    }
}

/** Every item ever bought, and the names that were crossed out. */
@Composable
fun ItemsSheet(ui: UiState, onDismiss: () -> Unit, onOpen: (String) -> Unit, onRestore: (String) -> Unit) {
    val index = rememberItems(ui)
    var query by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf("total") }
    var limit by rememberSaveable { mutableIntStateOf(PAGE) }
    val found = remember(index, query, order) {
        val matching = index.items.filter { itemKey(query) in itemKey(it.name) }
        when (order) {
            "count" -> matching.sortedByDescending { it.count }
            "last" -> matching.sortedByDescending { it.lastDate }
            else -> matching
        }
    }
    SheetScaffold(title = t("Barang"), onDismiss = onDismiss) {
        if (index.items.isEmpty()) {
            EmptyInline(AppIcon.Cart, t("Belum ada barang"), t("Tulis barangnya di catatan pengeluaran, misalnya \"kopi 18rb, roti 12rb\"."))
        } else {
            AppTextField(
                query,
                { query = it; limit = PAGE },
                placeholder = t("Cari barang"),
                maxLength = 40,
                label = t("Cari barang"),
            )
            Spacer(Modifier.height(Spacing.s2))
            SegmentedChoice(
                options = listOf(
                    // Short and unlike each other: large text cuts them off after a few letters.
                    SelectOption("total", t("Total")),
                    SelectOption("count", t("Sering")),
                    SelectOption("last", t("Terakhir")),
                ),
                selected = order,
                onSelect = { order = it; limit = PAGE },
            )
            Spacer(Modifier.height(Spacing.s2))
            if (found.isEmpty()) EmptyInline(AppIcon.Cart, t("Tidak ada yang cocok"), t("Coba kata lain."))
            found.take(limit).forEachIndexed { position, item ->
                if (position > 0) Hairline()
                ItemRow(item, countLabel(item) + " \u00B7 " + t("terakhir {0}", agoLabel(item.lastDate, ui.todayKey)), { onOpen(item.key) })
            }
            if (found.size > limit) {
                Spacer(Modifier.height(Spacing.s3))
                OutlineButton(t("Tampilkan {0} lagi", minOf(PAGE, found.size - limit)), { limit += PAGE })
            }
        }
        val ignored = ui.state.items.ignored
        if (ignored.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.s5))
            SheetSection(t("Bukan barang")) {
                SheetNote(t("Nama ini dicoret dan tidak dihitung."))
                for (key in ignored.sorted()) {
                    ManageRow(titled(key)) {
                        SettingsActionButton(t("Hitung lagi"), { onRestore(key) }, Modifier.padding(start = Spacing.s2))
                    }
                }
            }
        }
    }
}

/** One item: what it cost, when it was last bought, and which names count as it. */
@Composable
fun ItemDetailSheet(
    ui: UiState,
    key: String,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: (String) -> Unit,
    onIgnore: () -> Unit,
    onMerge: (String) -> Unit,
    onSplit: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val index = rememberItems(ui)
    val item = index[key]
    var merging by rememberSaveable(key) { mutableStateOf(false) }
    var query by rememberSaveable(key) { mutableStateOf("") }
    var limit by rememberSaveable(key) { mutableIntStateOf(PAGE) }
    SheetScaffold(
        title = if (merging) t("Gabungkan dengan") else item?.name ?: titled(key),
        onDismiss = onDismiss,
        onBack = { if (merging) merging = false else onBack() },
        page = merging,
    ) {
        if (item == null) {
            // Its last note was edited or deleted while this was open.
            EmptyInline(AppIcon.Cart, t("Barang ini tidak ada lagi"), t("Tidak ada catatan yang menyebutnya."))
            return@SheetScaffold
        }
        if (merging) {
            SheetNote(t("Pembelian {0} akan dihitung sebagai barang yang kamu pilih. Catatannya tidak berubah.", item.name))
            Spacer(Modifier.height(Spacing.s2))
            AppTextField(query, { query = it }, placeholder = t("Cari barang"), maxLength = 40, label = t("Cari barang"))
            Spacer(Modifier.height(Spacing.s2))
            val others = index.items.filter { it.key != item.key && itemKey(query) in itemKey(it.name) }
            if (others.isEmpty()) EmptyInline(AppIcon.Cart, t("Tidak ada yang cocok"), t("Coba kata lain."))
            others.take(PAGE).forEachIndexed { position, other ->
                if (position > 0) Hairline()
                ItemRow(other, countLabel(other), { onMerge(other.key) })
            }
            return@SheetScaffold
        }

        Text(t("Total belanja"), style = AppTheme.typography.foot, color = colors.text2)
        Text(
            itemTotal(item),
            style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = colors.ink,
        )
        if (item.withoutPrice in 1 until item.count) {
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("{0} dari {1} pembelian tidak menulis harganya, jadi tidak masuk total.", item.withoutPrice, item.count))
        }
        Spacer(Modifier.height(Spacing.s2))
        Figure(t("Dibeli"), countLabel(item))
        Figure(t("Terakhir"), agoLabel(item.lastDate, ui.todayKey))
        item.usualGap?.let { Figure(t("Biasanya"), if (it == 1) t("tiap hari") else t("tiap {0} hari", it)) }
        Spacer(Modifier.height(Spacing.s4))

        SheetSection(t("Pembelian")) {
            item.purchases.take(limit).forEachIndexed { position, (entry, bought) ->
                if (position > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).pressClickable(onClick = { onEdit(entry.id) }).padding(vertical = Spacing.s2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(Dates.parseKey(entry.date)?.let { Dates.full(it) } ?: entry.date, style = AppTheme.typography.sub, color = colors.ink)
                        Text(entry.note.orEmpty().trim(), style = AppTheme.typography.foot, color = colors.text3)
                    }
                    Text(
                        bought.price?.let { Money.rupiah(it) } ?: t("Tanpa harga"),
                        style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (bought.price == null) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (bought.price == null) colors.text3 else colors.ink,
                    )
                }
            }
            if (item.count > limit) {
                Spacer(Modifier.height(Spacing.s3))
                OutlineButton(t("Tampilkan {0} lagi", minOf(PAGE, item.count - limit)), { limit += PAGE })
            }
        }

        val merged = ui.state.items.merged.filterValues { it == item.key }.keys.sorted()
        if (merged.isNotEmpty()) {
            SheetSection(t("Nama yang digabung")) {
                for (name in merged) {
                    ManageRow(titled(name)) { SettingsActionButton(t("Pisahkan"), { onSplit(name) }, Modifier.padding(start = Spacing.s2)) }
                }
            }
        }

        SheetSection(t("Salah baca?")) {
            if (index.items.size > 1) {
                SettingsActionButton(t("Gabungkan dengan barang lain"), { merging = true; query = "" }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(Spacing.s2))
            }
            SettingsActionButton(t("Ini bukan barang"), onIgnore, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.s1))
            SheetNote(t("Yang dicoret bisa dihitung lagi dari bagian bawah daftar Barang."))
        }
    }
}

@Composable
private fun Figure(label: String, value: String) = InlineRow(label) {
    Text(value, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
}
