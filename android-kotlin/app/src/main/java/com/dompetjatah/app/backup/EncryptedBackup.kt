@file:OptIn(ExperimentalEncodingApi::class)

package com.dompetjatah.app.backup

import com.dompetjatah.app.data.pbkdf2
import com.dompetjatah.app.data.randomBytes
import org.json.JSONObject
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** A password turned into a key; [salt] and [iterations] go in the file so the password alone opens it. */
class BackupKey(val bytes: ByteArray, val salt: ByteArray, val iterations: Int) {
    companion object {
        fun from(password: String): BackupKey {
            val salt = randomBytes(16)
            return BackupKey(pbkdf2(password, salt, ITERATIONS), salt, ITERATIONS)
        }

        private const val ITERATIONS = 200_000
    }
}

/** A whole version 1 backup inside an AES-GCM envelope. Older apps refuse version 2 and touch nothing. */
object EncryptedBackup {
    private const val VERSION = 2

    sealed class File {
        data object Plain : File()
        data object Damaged : File()
        class Locked(val salt: ByteArray, val iterations: Int, val iv: ByteArray, val data: ByteArray) : File()
    }

    fun seal(plain: String, key: BackupKey): String {
        val iv = randomBytes(12)
        return JSONObject()
            .put("app", Backup.BACKUP_APP)
            .put("version", VERSION)
            .put("kdf", "PBKDF2-HMAC-SHA256")
            .put("iterations", key.iterations)
            .put("salt", Base64.encode(key.salt))
            .put("cipher", "AES-256-GCM")
            .put("iv", Base64.encode(iv))
            .put("data", Base64.encode(aes(Cipher.ENCRYPT_MODE, key.bytes, iv, plain.toByteArray())))
            .toString(2)
    }

    /** Anything that is not our version 2 is left to [Backup.parse]. */
    fun read(text: String): File {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return File.Plain
        if (json.optString("app") != Backup.BACKUP_APP || json.optInt("version") != VERSION) return File.Plain
        return try {
            val iterations = json.getInt("iterations")
            // A made-up number must not keep the phone busy for hours.
            if (iterations !in 1..2_000_000) return File.Damaged
            File.Locked(Base64.decode(json.getString("salt")), iterations, Base64.decode(json.getString("iv")), Base64.decode(json.getString("data")))
        } catch (_: Exception) {
            File.Damaged
        }
    }

    /** Null for a wrong password and for a changed file: the two look the same from here. */
    fun open(file: File.Locked, password: String): String? = try {
        aes(Cipher.DECRYPT_MODE, pbkdf2(password, file.salt, file.iterations), file.iv, file.data).toString(Charsets.UTF_8)
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun aes(mode: Int, key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }.doFinal(data)
}
