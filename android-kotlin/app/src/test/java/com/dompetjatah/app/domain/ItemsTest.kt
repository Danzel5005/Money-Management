package com.dompetjatah.app.domain

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemsTest {
    /** "name|quantity|price" of every item, which is what the chips show. */
    private fun read(note: String, amount: Long = 30_000, rules: ItemRules = ItemRules(), known: Set<String> = emptySet()) =
        itemsIn(note, amount, rules, known).map { "${it.key}|${it.quantity.orEmpty()}|${it.price ?: ""}" }

    @Test
    fun `one item costs what was paid`() {
        assertEquals(listOf("kopi susu||30000"), read("Kopi  susu"))
        assertEquals(listOf("kopi||30000"), read("beli kopi"))
        assertEquals(listOf("kopi||18000"), read("kopi 18rb"))
    }

    @Test
    fun `several items without prices get none`() {
        for (note in listOf("kopi, roti, telur", "kopi + roti & telur", "kopi; roti dan telur", "kopi,roti,telur")) {
            assertEquals(note, listOf("kopi||", "roti||", "telur||"), read(note))
        }
    }

    @Test
    fun `every way to write a price`() {
        for (price in listOf("18rb", "18 ribu", "18k", "18.000", "18000", "Rp18.000", "rp 18000", "Rp18rb")) {
            assertEquals(price, listOf("kopi||18000", "roti||12500"), read("kopi $price, roti 12,5rb"))
        }
        assertEquals(listOf("hp||1500000", "casing||50000"), read("hp 1,5jt, casing 50rb"))
    }

    @Test
    fun `quantities stay with the item and are not prices`() {
        assertEquals(listOf("kopi|2|", "telur|1 kg|", "beras|1,5 kg|75000"), read("2 kopi, telur 1kg, beras 1,5 kg 75rb"))
        assertEquals(listOf("kopi|2|18000"), read("2 kopi @9rb"))
        assertEquals(listOf("indomie|5|"), read("indomie x5, sabun").take(1))
        assertEquals(listOf("air|1500 ml|30000"), read("air 1500ml"))
        assertEquals(listOf("gula|1/2 kg|30000"), read("gula 1/2 kg"))
    }

    @Test
    fun `a number in a name is not money`() {
        assertEquals(listOf("kalender 2027 meja||30000"), read("kalender 2027 meja"))
    }

    @Test
    fun `a price after a list that equals the amount is the total`() {
        assertEquals(listOf("kopi||", "roti||"), read("kopi, roti 30rb"))
        assertEquals(listOf("kopi||", "roti||12000"), read("kopi, roti 12rb"))
    }

    @Test
    fun `company, place and purpose are not part of the name`() {
        assertEquals(listOf("kopi||30000"), read("beli kopi sama Budi"))
        assertEquals(listOf("makan siang||30000"), read("makan siang di warteg"))
        assertEquals(listOf("kopi||30000"), read("tadi pagi di jalan beli kopi"))
        assertTrue(read("di warteg").isEmpty())
        assertTrue(read("30rb").isEmpty())
    }

    @Test
    fun `known names are found inside a sentence, others are not guessed`() {
        val sentence = "capek banget habis lembur minum kopi susu dingin"
        assertTrue(read(sentence).isEmpty())
        // The longest name wins, and what the sentence cost is not what the coffee cost.
        assertEquals(listOf("kopi susu||"), read(sentence, known = setOf("kopi", "kopi susu")))
        assertEquals(listOf("sabun||", "sampo||"), read("sabun sama sampo", known = setOf("sampo")))
        assertTrue(read(sentence, known = setOf("kop")).isEmpty())
    }

    @Test
    fun `a shop name from a notification is not an item, an edited note is`() {
        val rules = ItemRules(stores = setOf("indomaret"))
        assertTrue(read("INDOMARET", rules = rules).isEmpty())
        assertEquals(listOf("kopi||", "roti||"), read("kopi, roti", rules = rules))
    }

    @Test
    fun `merged names never form a chain`() {
        val rules = ItemRules().merge("kpoi", "kopi").merge("kopi", "kopi susu")
        assertEquals(mapOf("kpoi" to "kopi susu", "kopi" to "kopi susu"), rules.merged)
        // Merging back turns it around instead of making a circle.
        assertEquals(mapOf("kpoi" to "kopi", "kopi susu" to "kopi"), rules.split("kopi").merge("kopi susu", "kopi").merged)
        assertEquals(rules, rules.merge("kopi susu", "kopi"))
        assertEquals(setOf("kopi"), rules.split("kpoi").merged.keys)
    }

    private val history = listOf(
        entry("1", amount = 18_000, note = "kopi", date = "2026-11-01"),
        entry("2", amount = 30_000, note = "Kopi, roti", date = "2026-11-03"),
        entry("3", amount = 20_000, note = "KPOI", date = "2026-11-08"),
        entry("4", amount = 90_000, note = "bayar budi", date = "2026-11-09"),
        entry("5", amount = 50_000, note = "kopi", date = "2026-11-10", type = TYPE_INCOME),
        entry("6", amount = 50_000, note = "kopi", date = "2026-11-10").copy(kind = KIND_BILL),
        entry("7", amount = 2_500, note = "kopi", date = "2026-11-10", linkedTransferId = "t"),
    )
    private val rules = ItemRules(ignored = setOf("bayar budi")).merge("kpoi", "kopi")

    @Test
    fun `totals count only real prices of ordinary spending`() {
        val index = indexItems(history, rules)
        assertEquals(listOf("kopi", "roti"), index.items.map { it.key })
        val coffee = index["kopi"]!!
        assertEquals("Kopi", coffee.name)
        assertEquals(3, coffee.count)
        assertEquals(38_000L, coffee.total)
        assertEquals(1, coffee.withoutPrice)
        assertEquals("2026-11-08", coffee.lastDate)
        assertEquals(listOf("3", "2", "1"), coffee.purchases.map { it.entry.id })
    }

    @Test
    fun `the usual gap needs three days and is the middle one`() {
        fun gap(vararg dates: String) = indexItems(dates.mapIndexed { i, d -> entry("$i", amount = 1, note = "sabun", date = d) }, ItemRules())["sabun"]!!.usualGap
        assertNull(gap("2026-10-01", "2026-10-31"))
        assertNull(gap("2026-10-01", "2026-10-31", "2026-10-31"))
        assertEquals(30, gap("2026-07-01", "2026-07-31", "2026-08-30", "2026-11-30"))
    }

    @Test
    fun `a period keeps the merged names and drops the rest`() {
        val week = indexItems(history, rules).within { it.date >= "2026-11-05" }
        assertEquals(listOf("kopi" to 20_000L), week.map { it.key to it.total })
    }

    @Test
    fun `suggestions complete the word being typed`() {
        val index = indexItems(
            listOf(
                entry("1", note = "kopi susu"), entry("2", note = "kopi susu"), entry("3", note = "kopi"),
                entry("4", note = "es kopi"), entry("5", note = "roti"),
            ),
            ItemRules(),
        )
        assertEquals(listOf("Kopi susu", "Es kopi", "Kopi"), suggestItems("ko", index).map { it.name })
        assertEquals("roti, 2 kopi susu", suggestItems("roti, 2 ko", index).first().note)
        assertEquals("beli kopi susu", suggestItems("beli kop", index).first().note)
        assertTrue(suggestItems("roti", index).isEmpty())
        assertTrue(suggestItems("kopi, ", index).isEmpty())
        assertTrue(suggestItems("k", index).isEmpty())
    }

    @Test
    fun `rules survive the document and a newer app's keys do too`() {
        val saved = rules.copy(stores = setOf("indomaret"), extra = mapOf("later" to "x"))
        assertEquals(saved, ItemRules.from(JSONObject().put("items", JSONObject(saved.toJson().toString()))))
        assertTrue(ItemRules.from(JSONObject()).isEmpty)
    }

    /** Laporan reads every note on the main thread after each change. */
    @Test
    fun `ten thousand notes are read quickly`() {
        val many = (0 until 10_000).map { entry("$it", amount = 30_000, note = "kopi ${it % 50} rb, roti $it, telur 1,5kg sama teman") }
        indexItems(many, rules)
        val start = System.nanoTime()
        indexItems(many, rules)
        val ms = (System.nanoTime() - start) / 1_000_000
        println("indexItems 10000: $ms ms")
        assertTrue("$ms ms", ms < 1_000)
    }
}
