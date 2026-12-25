package com.dompetjatah.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.dompetjatah.app.backup.BACKUP_DAILY
import com.dompetjatah.app.backup.BackupKey
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** When backups are made by themselves, and the key that locks them. */
class BackupPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(LockPrefs.SECRETS, Context.MODE_PRIVATE)

    var schedule: String
        get() = prefs.getString("backup-schedule", null) ?: BACKUP_DAILY
        set(value) { prefs.edit().putString("backup-schedule", value).apply() }

    /** Day of the last automatic backup. */
    val lastDay: String? get() = prefs.getString("backup-last", null)

    /** Fingerprint of what it held, so nothing is written again while nothing changed. */
    val lastContent: String? get() = prefs.getString("backup-content", null)

    fun done(day: String, content: String) {
        prefs.edit().putString("backup-last", day).putString("backup-content", content).apply()
    }

    val encrypted: Boolean get() = prefs.contains("backup-key")

    /** The password is not kept: only the key made from it, locked by the phone's own keystore. */
    fun setKey(key: BackupKey): Boolean = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, phoneKey(create = true)) }
        prefs.edit()
            .putString("backup-key", encode(cipher.doFinal(key.bytes)))
            .putString("backup-key-iv", encode(cipher.iv))
            .putString("backup-salt", encode(key.salt))
            .putInt("backup-iterations", key.iterations)
            // The next automatic backup is due at once, now locked.
            .remove("backup-last").remove("backup-content")
            .commit()
    }.getOrDefault(false)

    /** Null when the phone can no longer open it; the caller must not fall back to a plain file. */
    fun key(): BackupKey? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, phoneKey(create = false), GCMParameterSpec(128, decode("backup-key-iv")))
        BackupKey(cipher.doFinal(decode("backup-key")), decode("backup-salt"), prefs.getInt("backup-iterations", 0))
    }.getOrNull()

    fun clearKey() {
        prefs.edit().remove("backup-key").remove("backup-key-iv").remove("backup-salt").remove("backup-iterations").commit()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(name: String) = Base64.decode(prefs.getString(name, ""), Base64.NO_WRAP)

    private fun phoneKey(create: Boolean): SecretKey? {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val ALIAS = "dompet-den-backup"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
