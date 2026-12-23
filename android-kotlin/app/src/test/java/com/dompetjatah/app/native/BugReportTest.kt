package com.dompetjatah.app.native

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BugReportTest {
    private val device = BugReport.Device("2.1.0", "16", "Google Pixel 9")

    @Test
    fun `opens a new issue in the app's repository with the text intact`() {
        val text = "Saldo & jatah salah 100% #1\nLangkah: buka Laporan + ganti dompet"
        val url = BugReport.url(text, device)
        assertTrue(url.startsWith("https://github.com/Danzel5005/Money-Management/issues/new?title="))
        assertFalse("raw characters would cut the link short", url.contains(" ") || url.contains("#"))
        val query = url.substringAfter("?").split("&").associate { it.substringBefore("=") to it.substringAfter("=") }
        assertEquals(setOf("title", "body"), query.keys)
        assertEquals("Bug: Saldo & jatah salah 100% #1", URLDecoder.decode(query["title"], "UTF-8"))
        val body = URLDecoder.decode(query["body"], "UTF-8")
        assertTrue(body.contains(text))
        assertTrue(body.contains("- Dompet DEN 2.1.0\n- Android 16\n- Google Pixel 9"))
    }

    @Test
    fun `a long first line is shortened in the title only`() {
        val text = "a".repeat(200)
        assertEquals("Bug: " + "a".repeat(70) + "...", BugReport.title(text))
        assertTrue(BugReport.body(text, device).contains(text))
    }

    @Test
    fun `the longest report still fits in a link`() {
        assertTrue(BugReport.url("\u00E9 ".repeat(BugReport.MAX_LENGTH / 2), device).length < 8000)
    }
}
