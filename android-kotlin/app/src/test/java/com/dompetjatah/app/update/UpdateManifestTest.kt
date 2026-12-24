package com.dompetjatah.app.update

import com.dompetjatah.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class UpdateManifestTest {
    private val hash = "a".repeat(64)

    private fun json(code: String = "5", name: String = "2.2.1", size: String = "3472676", sha: String = hash) =
        """{"versionCode":$code,"versionName":"$name","size":$size,"sha256":"$sha"}"""

    @Test
    fun `the release file gives the APK address of its own version`() {
        val manifest = UpdateManifest.parse(json())
        assertEquals(UpdateManifest(5, "2.2.1", 3472676, hash), manifest)
        assertEquals(
            "https://github.com/Danzel5005/Money-Management/releases/download/v2.2.1/Dompet-DEN-2.2.1.apk",
            manifest!!.apkUrl,
        )
    }

    @Test
    fun `a broken or hostile file is refused`() {
        assertNotNull(UpdateManifest.parse(json()))
        val bad = listOf(
            "", "Not Found", "{}", json(code = "0"), json(size = "0"), json(size = "999999999999"),
            json(name = "../../../evil/x"), json(name = "2.2"), json(sha = "abc"), json(sha = "A".repeat(64)),
        )
        for (text in bad) assertNull(text, UpdateManifest.parse(text))
    }

    @Test
    fun `sha256 matches the known value`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Updater.sha256("abc".byteInputStream()),
        )
    }

    @Test
    fun `only a real connection failure blames the connection`() {
        val checking = UpdateState(UpdateStatus.Checking)
        assertEquals(UpdateStatus.NotPublished, afterFailure(checking, HttpError(404)).status)
        val missingApk = afterFailure(UpdateState(UpdateStatus.Downloading, "2.2.1"), HttpError(404))
        for (state in listOf(missingApk, afterFailure(checking, HttpError(503)))) {
            assertEquals(UpdateStatus.Error, state.status)
            assertFalse(state.error!!.contains("internet"))
        }
        assertTrue(afterFailure(checking, UnknownHostException()).error!!.contains("internet"))
    }

    // Changing either one cuts every installed app off from updates.
    @Test
    fun `the app id and the update address stay what installed apps expect`() {
        assertEquals("com.dompetjatah.app", BuildConfig.APPLICATION_ID)
        assertEquals(
            "https://github.com/Danzel5005/Money-Management/releases/latest/download/latest.json",
            UpdateManifest.URL,
        )
    }
}
