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

    private fun release(code: Long, name: String) = UpdateManifest(code, name, 1, hash)

    @Test
    fun `a beta file gives the APK address of that beta`() {
        val beta = UpdateManifest.parse(json(code = "9", name = "2.5.0-beta.1"))!!
        assertTrue(beta.isBeta)
        assertEquals("https://github.com/Danzel5005/Money-Management/releases/download/v2.5.0-beta.1/Dompet-DEN-2.5.0-beta.1.apk", beta.apkUrl)
        assertEquals("2.5.0 beta 1", versionLabel(beta.versionName))
        for (name in listOf("2.5.0-beta", "2.5.0-beta.x", "2.5.0-rc.1", "2.5.0-beta.1/../x")) assertNull(name, UpdateManifest.parse(json(name = name)))
    }

    @Test
    fun `betas come before their own release`() {
        val order = listOf("2.4.0", "2.4.1", "2.5.0-beta.1", "2.5.0-beta.2", "2.5.0-beta.10", "2.5.0", "2.10.0")
        for ((i, a) in order.withIndex()) for ((j, b) in order.withIndex()) {
            assertEquals("$a $b", i.compareTo(j), compareVersions(a, b))
        }
    }

    @Test
    fun `only someone in the beta is offered one`() {
        val stable = release(8, "2.4.0")
        val beta = release(9, "2.5.0-beta.1")
        assertNull(pickUpdate(stable, beta, onBeta = false, 8, "2.4.0"))
        assertEquals(beta, pickUpdate(stable, beta, onBeta = true, 8, "2.4.0"))
        assertNull(pickUpdate(stable, null, onBeta = true, 8, "2.4.0"))
        // A beta published as the stable release by mistake reaches nobody.
        assertNull(pickUpdate(beta, null, onBeta = false, 8, "2.4.0"))
    }

    @Test
    fun `the finished version replaces its betas`() {
        assertEquals("2.5.0", pickUpdate(release(11, "2.5.0"), release(10, "2.5.0-beta.2"), onBeta = true, 10, "2.5.0-beta.2")!!.versionName)
        assertEquals("2.6.0-beta.1", pickUpdate(release(11, "2.5.0"), release(12, "2.6.0-beta.1"), onBeta = true, 10, "2.5.0-beta.2")!!.versionName)
    }

    @Test
    fun `a stable fix reaches who left the beta, not who is still in it`() {
        val fix = release(10, "2.4.1")
        val beta = release(9, "2.5.0-beta.1")
        assertNull(pickUpdate(fix, beta, onBeta = true, 9, "2.5.0-beta.1"))
        assertEquals(fix, pickUpdate(fix, beta, onBeta = false, 9, "2.5.0-beta.1"))
        // Until then nothing changes: Android refuses a lower version code.
        assertNull(pickUpdate(release(8, "2.4.0"), beta, onBeta = false, 9, "2.5.0-beta.1"))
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
        assertEquals(
            "https://github.com/Danzel5005/Money-Management/releases/download/jalur-beta/latest.json",
            UpdateManifest.BETA_URL,
        )
    }
}
