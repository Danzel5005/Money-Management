package com.dompetjatah.app.native

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a second export never replaces the first`() {
        assertEquals("laporan.pdf", Downloads.freeName(folder.root, "laporan.pdf").name)
        folder.newFile("laporan.pdf")
        assertEquals("laporan (1).pdf", Downloads.freeName(folder.root, "laporan.pdf").name)
        folder.newFile("laporan (1).pdf")
        assertEquals("laporan (2).pdf", Downloads.freeName(folder.root, "laporan.pdf").name)
    }
}
