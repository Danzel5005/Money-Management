package com.dompetjatah.app

import com.dompetjatah.app.domain.Dates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class LanguageTest {

    @After
    fun reset() {
        Language.english = false
    }

    /** Every `t("…")` in the source needs an English text that uses the same placeholders. */
    @Test
    fun `every shown text has an English version`() {
        val call = Regex("""(?<![\w])t\("((?:[^"\\]|\\.)*)"""")
        val escapes = Regex("""\\u([0-9A-Fa-f]{4})""")
        val place = Regex("""\{\d}""")
        val missing = File("src/main/java").walk().filter { it.extension == "kt" || it.extension == "java" }
            .flatMap { file -> call.findAll(file.readText()).map { it.groupValues[1] } }
            .map { raw -> escapes.replace(raw) { it.groupValues[1].toInt(16).toChar().toString() }.replace("\\n", "\n").replace("\\\"", "\"") }
            .filter { key ->
                val english = ENGLISH[key]
                english == null || place.findAll(key).map { it.value }.toSet() != place.findAll(english).map { it.value }.toSet()
            }
            .toSet()
        assertEquals(emptySet<String>(), missing)
    }

    @Test
    fun `arguments, plurals and dates follow the language`() {
        val day = Dates.parseKey("2026-05-01")!!
        assertEquals("3 hari", t("{0} hari", 3))
        assertEquals("1 Mei 2026", Dates.long(day))
        assertEquals("06.00", Dates.timeLabel("06:00"))
        Language.english = true
        assertEquals("3 days", t("{0} hari", 3))
        assertEquals("1 day", t("{0} hari", 1))
        assertEquals("21 days", t("{0} hari", 21))
        assertEquals("1 May 2026", Dates.long(day))
        assertEquals("06:00", Dates.timeLabel("06:00"))
        assertEquals("Other", categoryLabel("Lainnya"))
        assertEquals("Kopi", categoryLabel("Kopi"))
    }

    /** What the user typed is data: a brace in a wallet name is not a placeholder. */
    @Test
    fun `an argument is never read as a placeholder`() {
        assertEquals("Dompet {1} dihapus.", t("Dompet {0} dihapus.", "{1}"))
    }
}
