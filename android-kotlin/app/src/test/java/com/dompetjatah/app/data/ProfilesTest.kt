package com.dompetjatah.app.data

import com.dompetjatah.app.backup.AutoBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfilesTest {

    private val home = Profile(1, "Profil utama")
    private val work = Profile(2, "Uang Kerja")

    @Test
    fun `the list survives saving and drops what is not a slot`() {
        assertEquals(listOf(home, work), Profiles.parse(Profiles.write(listOf(home, work))))
        assertEquals(emptyList<Profile>(), Profiles.parse("rusak"))
        assertEquals(listOf(work), Profiles.parse(Profiles.write(listOf(work, Profile(99, "x"), Profile(2, "ganda")))))
    }

    @Test
    fun `two profiles never share a name or a backup file`() {
        val both = listOf(home, work)
        assertNotNull(Profiles.problem(both, "  ", null))
        assertNotNull(Profiles.problem(both, "uang kerja", null))
        assertNotNull(Profiles.problem(both, "Uang-Kerja!", null))
        assertNull(Profiles.problem(both, "Uang kerja", 2))
        assertNull(Profiles.problem(both, "Rumah", null))
    }

    @Test
    fun `each profile keeps its own seven backups`() {
        val days = (1..9).map { "2026-12-%02d".format(it) }
        val first = days.map { AutoBackup.filename(it) }
        val second = days.map { AutoBackup.filename(it, "uang-kerja") }
        assertEquals("dompet-den-otomatis-2026-12-01.json", first[0])
        assertEquals("dompet-den-otomatis-uang-kerja-2026-12-01.json", second[0])
        assertEquals(first.take(2).toSet(), AutoBackup.expired(first + second).toSet())
        assertEquals(second.take(2).toSet(), AutoBackup.expired(first + second, "uang-kerja").toSet())
        assertTrue(AutoBackup.expired(second, "kerja").isEmpty())
    }

    /** Google's backup must not carry a PIN or a capture setting of any profile. */
    @Test
    fun `the secrets of every slot stay out of every backup`() {
        for ((file, times) in listOf("backup_rules.xml" to 1, "data_extraction_rules.xml" to 2)) {
            val rules = File("src/main/res/xml/$file").readText()
            for (id in 2..Profiles.MAX) for (name in listOf(LockPrefs.SECRETS, "auto_capture_prefs")) {
                assertEquals(times, rules.split("path=\"${Profiles.fileName(name, id)}.xml\"").size - 1)
            }
        }
    }

    /** Deleting a profile clears the files in this list, so a new one has to be added to it. */
    @Test
    fun `every preference file is known`() {
        val named = Regex("""getSharedPreferences\((?:"([^"]+)")""")
        val used = File("src/main/java").walk().filter { it.isFile }.flatMap { named.findAll(it.readText()).map { match -> match.groupValues[1] } }.toSet()
        assertEquals(emptySet<String>(), used - Profiles.PREFERENCES.toSet())
    }
}
