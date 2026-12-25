package com.dompetjatah.app.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBackupTest {

    private val key = BackupKey.from("rahasia dompet")
    private val plain = """{"app":"dompet-jatah","version":1,"wallets":[],"expenses":[],"catatan":"é €"}"""

    private fun open(text: String, password: String) = EncryptedBackup.open(EncryptedBackup.read(text) as EncryptedBackup.File.Locked, password)

    @Test
    fun `only automatic files beyond the newest seven go`() {
        val auto = (1..9).map { AutoBackup.filename("2026-12-%02d".format(it)) }
        val others = listOf("dompet-den-backup-2026-01-01.json", "dompet-den-otomatis-2026-01-01 salinan.json", "laporan.pdf")
        assertEquals(auto.take(2).toSet(), AutoBackup.expired((auto + others).shuffled()).toSet())
        assertTrue(AutoBackup.expired(auto.take(7) + others).isEmpty())
        val twice = auto.take(7) + "dompet-den-otomatis-2026-12-01 (1).json"
        assertEquals(listOf(auto[0]), AutoBackup.expired(twice))
    }

    @Test
    fun `it is due once a day or once a week`() {
        assertTrue(AutoBackup.due(BACKUP_DAILY, null, "2026-12-26"))
        assertFalse(AutoBackup.due(BACKUP_DAILY, "2026-12-26", "2026-12-26"))
        assertTrue(AutoBackup.due(BACKUP_DAILY, "2026-12-25", "2026-12-26"))
        assertFalse(AutoBackup.due(BACKUP_WEEKLY, "2026-12-20", "2026-12-26"))
        assertTrue(AutoBackup.due(BACKUP_WEEKLY, "2026-12-19", "2026-12-26"))
        assertFalse(AutoBackup.due(BACKUP_OFF, null, "2026-12-26"))
        assertTrue(AutoBackup.due(BACKUP_WEEKLY, "2027-12-26", "2026-12-26"))
    }

    @Test
    fun `a locked file opens with its password only`() {
        val sealed = EncryptedBackup.seal(plain, key)
        assertFalse(sealed.contains("wallets"))
        assertEquals(plain, open(sealed, "rahasia dompet"))
        assertNull(open(sealed, "Rahasia dompet"))
        assertFalse(sealed == EncryptedBackup.seal(plain, key))
    }

    @Test
    fun `a damaged file is refused`() {
        val sealed = JSONObject(EncryptedBackup.seal(plain, key))
        val data = sealed.getString("data")
        val changed = JSONObject(sealed.toString()).put("data", (if (data[0] == 'A') "B" else "A") + data.drop(1))
        assertNull(open(changed.toString(), "rahasia dompet"))
        for (broken in listOf(
            JSONObject(sealed.toString()).put("data", "%%%"),
            JSONObject(sealed.toString()).put("iterations", 2_000_000_000),
            JSONObject(sealed.toString()).apply { remove("salt") },
        )) assertTrue(EncryptedBackup.read(broken.toString()) is EncryptedBackup.File.Damaged)
    }

    @Test
    fun `older apps refuse a locked file and plain files stay as they were`() {
        // Backup.parse is what 2.2.0 runs on any file.
        val refused = Backup.parse(EncryptedBackup.seal(plain, key)) as Backup.ParseResult.Error
        assertEquals("Berkas cadangan dari versi aplikasi yang lebih baru.", refused.message)
        assertTrue(EncryptedBackup.read(plain) is EncryptedBackup.File.Plain)
        assertTrue(EncryptedBackup.read("bukan json") is EncryptedBackup.File.Plain)
    }
}
