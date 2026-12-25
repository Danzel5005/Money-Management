package com.dompetjatah.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 32 bytes from a password. The platform's own version needs Android 8. */
fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
    val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(password.toByteArray(), "HmacSHA256")) }
    mac.update(salt)
    var block = mac.doFinal(byteArrayOf(0, 0, 0, 1))
    val result = block.copyOf()
    repeat(iterations - 1) {
        block = mac.doFinal(block)
        for (index in result.indices) result[index] = (result[index].toInt() xor block[index].toInt()).toByte()
    }
    return result
}

fun randomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }

object LockRules {
    const val PIN_LENGTH = 6
    private const val FREE_TRIES = 5

    /** 30 seconds after the fifth wrong PIN, doubling up to an hour. */
    fun delay(failures: Int): Long =
        if (failures < FREE_TRIES) 0L else (30_000L shl minOf(failures - FREE_TRIES, 7)).coerceAtMost(3_600_000L)

    /** Counted on the time since start-up, so changing the clock does not help; a restart begins the wait again. */
    fun wait(failures: Int, failedAt: Long, now: Long): Long =
        (delay(failures) - (now - failedAt).coerceAtLeast(0L)).coerceAtLeast(0L)

    fun relocks(leftAt: Long, now: Long, minutes: Int): Boolean = now - leftAt >= minutes * 60_000L
}

/** The app lock. This file is left out of Google's backup, and nothing here enters the app's own. */
class LockPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(SECRETS, Context.MODE_PRIVATE)

    val enabled: Boolean get() = prefs.contains(KEY_HASH)

    var fingerprint: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT, true)
        set(value) { prefs.edit().putBoolean(KEY_FINGERPRINT, value).apply() }

    /** Minutes away before it locks again; 0 is at once. */
    var minutes: Int
        get() = prefs.getInt(KEY_MINUTES, 1)
        set(value) { prefs.edit().putInt(KEY_MINUTES, value).apply() }

    fun setPin(pin: String): Boolean {
        val salt = randomBytes(16)
        return prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, hash(pin, salt))
            .putInt(KEY_FAILURES, 0)
            .commit()
    }

    /** A wrong PIN is on disk before the answer is out, so closing the app does not take it back. */
    fun check(pin: String): Boolean {
        if (waitLeft() > 0) return false
        val salt = Base64.decode(prefs.getString(KEY_SALT, ""), Base64.NO_WRAP)
        val right = MessageDigest.isEqual(hash(pin, salt).toByteArray(), prefs.getString(KEY_HASH, "").orEmpty().toByteArray())
        if (right) {
            resetFailures()
        } else {
            prefs.edit()
                .putInt(KEY_FAILURES, prefs.getInt(KEY_FAILURES, 0) + 1)
                .putLong(KEY_FAILED_AT, SystemClock.elapsedRealtime())
                .commit()
        }
        return right
    }

    fun resetFailures() { prefs.edit().putInt(KEY_FAILURES, 0).apply() }

    /** Milliseconds until the next try is allowed. */
    fun waitLeft(): Long {
        val now = SystemClock.elapsedRealtime()
        // The phone restarted since: its clock began again, so the wait does too.
        if (prefs.getLong(KEY_FAILED_AT, 0L) > now) prefs.edit().putLong(KEY_FAILED_AT, now).commit()
        return LockRules.wait(prefs.getInt(KEY_FAILURES, 0), prefs.getLong(KEY_FAILED_AT, 0L), now)
    }

    fun turnOff() {
        prefs.edit().remove(KEY_HASH).remove(KEY_SALT).remove(KEY_FAILURES).remove(KEY_FAILED_AT).commit()
    }

    private fun hash(pin: String, salt: ByteArray) = Base64.encodeToString(pbkdf2(pin, salt, 100_000), Base64.NO_WRAP)

    companion object {
        /** Named in res/xml/backup_rules.xml and data_extraction_rules.xml. */
        const val SECRETS = "dompet-jatah-secrets"
        private const val KEY_HASH = "pin-hash"
        private const val KEY_SALT = "pin-salt"
        private const val KEY_FAILURES = "pin-failures"
        private const val KEY_FAILED_AT = "pin-failed-at"
        private const val KEY_FINGERPRINT = "pin-fingerprint"
        private const val KEY_MINUTES = "pin-minutes"
    }
}
