package com.dompetjatah.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LockTest {

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    @Test
    fun `the hash is standard PBKDF2 with SHA-256`() {
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(pbkdf2("password", "salt".toByteArray(), 1)))
        assertEquals("ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43", hex(pbkdf2("password", "salt".toByteArray(), 2)))
    }

    @Test
    fun `five wrong tries start a wait that grows`() {
        assertEquals(listOf(0L, 30_000L, 60_000L, 120_000L, 3_600_000L, 3_600_000L), listOf(4, 5, 6, 7, 12, 90).map { LockRules.delay(it) })
        assertEquals(30_000L, LockRules.wait(5, failedAt = 1_000, now = 1_000))
        assertEquals(1L, LockRules.wait(5, failedAt = 1_000, now = 30_999))
        assertEquals(0L, LockRules.wait(5, failedAt = 1_000, now = 31_000))
        // Restarted: the phone's running time is lower than when it went wrong.
        assertEquals(30_000L, LockRules.wait(5, failedAt = 900_000, now = 10))
    }

    @Test
    fun `it locks again only after the chosen time`() {
        assertTrue(LockRules.relocks(leftAt = 5, now = 5, minutes = 0))
        assertFalse(LockRules.relocks(leftAt = 0, now = 59_999, minutes = 1))
        assertTrue(LockRules.relocks(leftAt = 0, now = 60_000, minutes = 1))
    }

    @Test
    fun `the PIN stays out of every backup`() {
        val file = "path=\"${LockPrefs.SECRETS}.xml\""
        fun count(name: String) = File("src/main/res/xml/$name").readText().split(file).size - 1
        assertEquals(1, count("backup_rules.xml"))
        assertEquals(2, count("data_extraction_rules.xml"))
        // The app's own document and backup are built from the state alone, which has no place for one.
        val names = com.dompetjatah.app.domain.AppState::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(names.none { "pin" in it || "lock" in it })
    }
}
