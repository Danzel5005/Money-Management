package com.dompetjatah.app.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The things bought, read from the notes of ordinary spending.
 *
 * Nothing here is stored with a record: the note stays the only source, so editing it, or
 * telling the app that a word is not an item, corrects every total at once. Only what the
 * person decided about names is kept, in [ItemRules].
 */
data class ItemRules(
    /** Names that are not items, such as "bayar budi". */
    val ignored: Set<String> = emptySet(),
    /** A name and the one it counts as. Never a chain: the target is not merged itself. */
    val merged: Map<String, String> = emptyMap(),
    /** Shop names from notifications. A note that is only this says where, not what. */
    val stores: Set<String> = emptySet(),
    val extra: Map<String, Any?> = emptyMap(),
) {
    val isEmpty: Boolean get() = ignored.isEmpty() && merged.isEmpty() && stores.isEmpty() && extra.isEmpty()

    fun resolve(key: String): String = merged[key] ?: key

    fun ignore(key: String, on: Boolean): ItemRules = copy(ignored = if (on) ignored + key else ignored - key)

    /** Whatever already counted as [from] follows it, so names never form a chain or a circle. */
    fun merge(from: String, into: String): ItemRules {
        val target = resolve(into)
        if (from == target) return this
        return copy(merged = merged.mapValues { (_, to) -> if (to == from) target else to } + (from to target) - target)
    }

    fun split(key: String): ItemRules = copy(merged = merged - key)

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        return json.put("ignored", JSONArray(ignored)).put("merged", JSONObject(merged)).put("stores", JSONArray(stores))
    }

    companion object {
        /** Reads `items` out of a saved document or a backup. */
        fun from(document: JSONObject): ItemRules {
            val json = document.optJSONObject("items") ?: return ItemRules()
            val merged = json.optJSONObject("merged") ?: JSONObject()
            return ItemRules(
                ignored = json.optJSONArray("ignored").toStringList().toSet(),
                merged = merged.keys().asSequence().associateWith { merged.optString(it) }.filterValues { it.isNotEmpty() },
                stores = json.optJSONArray("stores").toStringList().toSet(),
                extra = extras(json, setOf("ignored", "merged", "stores")),
            )
        }
    }
}

/** How a name is compared: "Kopi  Susu" and "kopi susu" are one item. */
fun itemKey(name: String): String = name.trim().lowercase(Locale.ROOT).replace(SPACES, " ")

data class NoteItem(
    val key: String,
    /** As it was typed. */
    val name: String,
    /** "2", "1,5 kg"; shown, never calculated with. */
    val quantity: String? = null,
    /** For the whole quantity; null when the note does not say, because a guess would look like a fact. */
    val price: Long? = null,
    val ignored: Boolean = false,
)

private val SPACES = Regex("""\s+""")

/** Between items. A comma inside a number, as in "1,5kg", is not one. */
private val SEPARATOR = Regex("""\s*(?:[;\n+&]|,(?!\d)|(?<!\d),|\s(?:dan|and)\s)\s*""", RegexOption.IGNORE_CASE)

private const val UNITS = "kg|kilo|gram|gr|g|ons|liter|ltr|lt|l|ml|pcs|pc|buah|biji|butir|bungkus|bks|botol|btl|dus|pak|pack|" +
    "sachet|saset|lusin|porsi|gelas|cup|ekor|ikat|lembar|kaleng|karton|roll|rol|strip|tablet|slop|sisir|meter|m"
private val QUANTITY = Regex(
    """(?<![\p{L}\d.,/])(\d+/\d+|\d+(?:[.,]\d+)?|setengah|½)\s*($UNITS)(?![\p{L}\d])""",
    RegexOption.IGNORE_CASE,
)
private val PRICE = Regex(
    """(?<![\p{L}\d.,])(@\s*)?(?:(rp)\.?\s*)?(\d+(?:[.,]\d+)*)\s*(ribu|rb|k|juta|jt)?(?![\p{L}\d])""",
    RegexOption.IGNORE_CASE,
)
private val TIMES = Regex("""(?<![\p{L}\d.,])(?:x\s*(\d{1,3})|(\d{1,3})\s*x)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
private val COUNT = Regex("""^(\d{1,3})\s+(?=\p{L})|(?<=\p{L})\s+(\d{1,3})$""")
private val GROUPED = Regex("""\d{1,3}(?:[.,]\d{3})+""")

/** "tadi pagi beli kopi": what was bought comes after the verb. */
private val BOUGHT = Regex("""^(?:.*\s)?(?:beli|belanja|jajan|buy|bought)\s+""", RegexOption.IGNORE_CASE)

/** From here on a note says with whom, where or for what. */
private val AROUND = Regex(
    """(?:^|\s)(?:sama|bareng|dengan|di|ke|dari|buat|untuk|utk|with|at|from|for)(?:\s|$)""",
    RegexOption.IGNORE_CASE,
)
private val EDGES = charArrayOf(' ', '.', ',', ':', '-', '=', '(', ')', '/', '*', '"', '\'')

/** Longer than this is a sentence; only names already known are picked out of it. */
private const val MAX_WORDS = 4

private data class Piece(val name: String, val quantity: String?, val price: Long?, val rest: String) {
    val short: Boolean get() = name.isNotEmpty() && name.count { it == ' ' } < MAX_WORDS
}

private fun amountOf(match: MatchResult): Long? {
    val (unit, rp, digits, suffix) = match.destructured
    val grouped = GROUPED.matches(digits)
    val scale = when (suffix.lowercase(Locale.ROOT)) {
        "" -> 1L
        "juta", "jt" -> 1_000_000L
        else -> 1_000L
    }
    val number = if (grouped) digits.filter(Char::isDigit).toDoubleOrNull() else digits.replace(',', '.').toDoubleOrNull()
    val amount = ((number ?: return null) * scale).toLong()
    // A bare "92" or "2026" is part of the name; "18000" and "18.000" are money.
    val money = suffix.isNotEmpty() || rp.isNotEmpty() || unit.isNotEmpty() || (amount >= 1_000 && amount % 100 == 0L)
    return amount.takeIf { money && it > 0 && Money.isSafe(it) }
}

private fun pieceOf(text: String): Piece {
    var left = text
    var quantity: String? = null
    var price: Long? = null
    QUANTITY.find(left)?.let { match ->
        quantity = "${match.groupValues[1]} ${match.groupValues[2].lowercase(Locale.ROOT)}"
        left = left.removeRange(match.range)
    }
    val money = PRICE.findAll(left).firstNotNullOfOrNull { match -> amountOf(match)?.let { match to it } }
    if (money != null) left = left.removeRange(money.first.range)
    left = left.trim(*EDGES)
    if (quantity == null) (TIMES.find(left) ?: COUNT.find(left))?.let { match ->
        quantity = match.groupValues.drop(1).first { it.isNotEmpty() }
        left = left.removeRange(match.range)
    }
    if (money != null) {
        // "2 kopi @9rb" names the price of one.
        val each = money.first.groupValues[1].isNotEmpty()
        val times = if (each) quantity?.substringBefore(' ')?.replace(',', '.')?.toDoubleOrNull() ?: 1.0 else 1.0
        price = (money.second * times).toLong()
    }
    val whole = BOUGHT.replaceFirst(left.replace(SPACES, " "), "")
    val around = AROUND.find(whole)
    val name = whole.substring(0, around?.range?.first ?: whole.length).trim(*EDGES)
    return Piece(
        name = name.takeIf { it.length > 1 && it.any(Char::isLetter) }.orEmpty(),
        quantity = quantity,
        price = price,
        rest = if (around == null) "" else whole.substring(around.range.last + 1),
    )
}

private fun piecesOf(note: String): List<Piece> = note.split(SEPARATOR).filter { it.isNotBlank() }.map(::pieceOf)

/** Saved notes hardly change, and Laporan reads all of them after every record. */
private val readNotes = ConcurrentHashMap<String, List<Piece>>()

/** The longest known names standing as whole words in [text]. */
private fun knownIn(text: String, known: Set<String>): List<String> {
    if (text.isEmpty() || known.isEmpty()) return emptyList()
    val words = itemKey(text).split(' ').map { it.trim(*EDGES) }
    val found = ArrayList<String>()
    var start = 0
    while (start < words.size) {
        val length = (minOf(MAX_WORDS, words.size - start) downTo 1)
            .firstOrNull { words.subList(start, start + it).joinToString(" ") in known }
        if (length != null) found += words.subList(start, start + length).joinToString(" ")
        start += length ?: 1
    }
    return found
}

/**
 * What [note] says was bought for [amount], including names marked as not an item, so the
 * form can offer them back. [known] is what other notes already named.
 */
fun itemsIn(note: String, amount: Long, rules: ItemRules, known: Set<String>): List<NoteItem> =
    if (itemKey(note) in rules.stores) emptyList() else read(piecesOf(note), amount, rules, known)

private fun read(pieces: List<Piece>, amount: Long, rules: ItemRules, known: Set<String>): List<NoteItem> {
    // "kopi, roti 30rb" for Rp30.000: that is the total, not the price of the bread.
    val total = pieces.size > 1 && pieces.last().price == amount && pieces.count { it.price != null } == 1
    val items = ArrayList<NoteItem>()
    fun add(name: String, quantity: String?, price: Long?) {
        val key = rules.resolve(itemKey(name))
        items += NoteItem(key, name, quantity, price, key in rules.ignored)
    }
    for (piece in pieces) {
        val price = piece.price.takeUnless { total }
        if (piece.short || itemKey(piece.name) in known) add(piece.name, piece.quantity, price)
        else knownIn(piece.name, known).forEach { add(it, null, null) }
        knownIn(piece.rest, known).forEach { add(it, null, null) }
    }
    // One item alone cost what was paid.
    val only = items.singleOrNull()
    if (only != null && pieces.size == 1 && pieces[0].short && only.price == null && amount > 0) {
        return listOf(only.copy(price = amount))
    }
    return items
}

data class Purchase(val entry: Entry, val item: NoteItem)

/** Everything bought under one name, newest first. Never empty. */
data class ItemStats(val key: String, val name: String, val purchases: List<Purchase>) {
    val count: Int get() = purchases.size
    val total: Long = purchases.sumOf { it.item.price ?: 0L }
    val withoutPrice: Int = purchases.count { it.item.price == null }
    val lastDate: String get() = purchases.first().entry.date

    /** The usual number of days between purchases; null before there are three days to compare. */
    val usualGap: Int?
        get() {
            val days = purchases.map { it.entry.date }.distinct()
            if (days.size < 3) return null
            val gaps = days.zipWithNext { later, earlier -> daysUntil(later, earlier) }.sorted()
            return gaps[gaps.size / 2]
        }
}

/** Ordinary spending only: a bill, a correction or an admin fee has a name, not a list of items. */
fun Entry.hasItems(): Boolean = type == TYPE_EXPENSE && kind == null && linkedTransferId == null && !note.isNullOrBlank()

class ItemIndex internal constructor(purchases: List<Purchase>, val known: Set<String>) {
    /** Most expensive first; an item without any price comes after, by how often it was bought. */
    val items: List<ItemStats> = purchases.groupBy { it.item.key }.map { (key, bought) ->
        val newest = bought.sortedByDescending { it.entry.timestamp ?: it.entry.date }
        // A merged name shows the spelling of the one it was merged into.
        val spelled = newest.firstOrNull { itemKey(it.item.name) == key }?.item?.name ?: key
        ItemStats(key, spelled.replace(SPACES, " ").replaceFirstChar { it.titlecase(Locale.ROOT) }, newest)
    }.sortedWith(compareByDescending<ItemStats> { it.total }.thenByDescending { it.count }.thenBy { it.name })

    operator fun get(key: String): ItemStats? = items.firstOrNull { it.key == key }

    /** The same items, counting only the purchases that pass. */
    fun within(test: (Entry) -> Boolean): List<ItemStats> =
        ItemIndex(items.flatMap { it.purchases }.filter { test(it.entry) }, known).items
}

fun indexItems(entries: List<Entry>, rules: ItemRules): ItemIndex {
    val read = entries.filter { it.hasItems() && itemKey(it.note.orEmpty()) !in rules.stores }
        .map { it to readNotes.getOrPut(it.note.orEmpty()) { piecesOf(it.note.orEmpty()) } }
    val known = read.flatMap { (_, pieces) -> pieces.filter { it.short }.map { itemKey(it.name) } }.toSet()
    val purchases = read.flatMap { (entry, pieces) ->
        read(pieces, entry.amount, rules, known).filterNot { it.ignored }.map { Purchase(entry, it) }
    }
    return ItemIndex(purchases, known)
}

/** A known name for the word being typed, and the whole note once it is chosen. */
data class ItemSuggestion(val name: String, val note: String)

private val BEFORE_NAME = Regex("""^\s*(?:(?:beli|belanja|jajan|buy|bought)\s+)?(?:\d+\s*x?\s+)?""", RegexOption.IGNORE_CASE)

fun suggestItems(note: String, index: ItemIndex, limit: Int = 4): List<ItemSuggestion> {
    val start = SEPARATOR.findAll(note).lastOrNull()?.range?.last?.plus(1) ?: 0
    val nameStart = start + (BEFORE_NAME.find(note.substring(start))?.value?.length ?: 0)
    val typed = itemKey(note.substring(nameStart))
    if (typed.length < 2) return emptyList()
    return index.items
        .filter { it.key != typed && (it.key.startsWith(typed) || " $typed" in it.key) }
        .sortedByDescending { it.count }
        .take(limit)
        .map { ItemSuggestion(it.name, note.substring(0, nameStart) + it.name.lowercase(Locale.ROOT)) }
}
