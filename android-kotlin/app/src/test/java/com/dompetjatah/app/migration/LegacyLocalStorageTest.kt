package com.dompetjatah.app.migration

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The legacy read is a one-shot migration path, so its decoding is pinned here:
 * a wrong field name silently produced an empty app once already.
 */
class LegacyLocalStorageTest {

    @Test
    fun `decodes the payload the injected script produces`() {
        // evaluateJavascript answers with a JSON *string* containing this object.
        val inner = JSONObject()
            .put("state", "{\"wallets\":[]}")
            .put("theme", "dark")
            .put("font", "lg")
            .toString()

        val parsed = LegacyLocalStorage.parse(JSONObject.quote(inner))!!

        assertEquals("{\"wallets\":[]}", parsed.first)
        assertEquals("dark", parsed.second)
        assertEquals("lg", parsed.third)
    }

    @Test
    fun `missing values stay null instead of becoming empty strings`() {
        val inner = JSONObject()
            .put("state", JSONObject.NULL)
            .put("theme", "light")
            .put("font", JSONObject.NULL)
            .toString()

        val parsed = LegacyLocalStorage.parse(JSONObject.quote(inner))!!

        assertNull(parsed.first)
        assertEquals("light", parsed.second)
        assertNull(parsed.third)
    }

    @Test
    fun `an undecodable payload is a failure, not an empty result`() {
        // "null" means the page never ran; that must never be read as "no data".
        assertNull(LegacyLocalStorage.parse(null))
        assertNull(LegacyLocalStorage.parse("null"))
        assertNull(LegacyLocalStorage.parse("\"not json at all\""))
        assertNull(LegacyLocalStorage.parse(JSONObject.quote("{\"error\":true}")))
    }

    @Test
    fun `the document key is found in leveldb bytes, utf8 or utf16`() {
        val key = LegacyLocalStorage.KEY_STATE
        val utf8 = "$key\u0000{\"wallets\":[]}".toByteArray(Charsets.UTF_8)
        assertTrue(containsKey(utf8))

        val text = "\u0001\u0000$key\u0000{\"wallets\":[]}"
        val utf16 = ByteArray(text.length * 2).also { out ->
            for ((index, character) in text.withIndex()) {
                out[index * 2] = (character.code and 0xFF).toByte()
                out[index * 2 + 1] = ((character.code shr 8) and 0xFF).toByte()
            }
        }
        assertTrue(containsKey(utf16))
    }

    @Test
    fun `a profile that only has the theme key is not a legacy document`() {
        val bytes = "dompet-jatah-theme\u0000dark".toByteArray(Charsets.UTF_8)
        assertFalse(containsKey(bytes))
    }

    /** Same byte search the production check uses. */
    private fun containsKey(bytes: ByteArray): Boolean {
        fun contains(needle: ByteArray): Boolean {
            if (needle.isEmpty() || bytes.size < needle.size) return false
            outer@ for (start in 0..bytes.size - needle.size) {
                for (offset in needle.indices) {
                    if (bytes[start + offset] != needle[offset]) continue@outer
                }
                return true
            }
            return false
        }
        val key = LegacyLocalStorage.KEY_STATE
        val utf16 = ByteArray(key.length * 2).also { out ->
            for ((index, character) in key.withIndex()) {
                out[index * 2] = (character.code and 0xFF).toByte()
                out[index * 2 + 1] = ((character.code shr 8) and 0xFF).toByte()
            }
        }
        return contains(key.toByteArray(Charsets.UTF_8)) || contains(utf16)
    }
}