package com.dompetjatah.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** File rules and pixel maths; decoding itself needs a device. */
class NavIconStoreTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun oneFilePerPage() {
        assertEquals(File(temp.root, "nav_icons/home.png"), NavIconStore.fileFor(temp.root, "home"))
    }

    @Test fun missingOrEmptyFilesFallBack() {
        assertNull(NavIconStore.existing(null))
        assertNull(NavIconStore.existing(File(temp.root, "gone.png").path))
        val file = temp.newFile("home.png")
        assertNull(NavIconStore.existing(file.path))
        file.writeBytes(byteArrayOf(1))
        assertEquals(file, NavIconStore.existing(file.path))
    }

    @Test fun cropsTheCentreSquare() {
        assertEquals(NavIconStore.Crop(150, 0, 100), NavIconStore.centerCrop(400, 100))
        assertEquals(NavIconStore.Crop(0, 50, 100), NavIconStore.centerCrop(100, 200))
    }

    @Test fun decodesNoSmallerThanTheStoredSize() {
        assertEquals(1, NavIconStore.sampleFor(128, 128))
        assertEquals(16, NavIconStore.sampleFor(4000, 3000))
        assertEquals(1, NavIconStore.sampleFor(40, 40))
    }

    @Test fun transparentPicturesAreAlreadyAShape() {
        val pixels = intArrayOf(0x00000000, 0xFFFF0000.toInt(), 0, 0)
        assertArrayEquals(pixels, NavIconStore.silhouette(pixels, 2))
    }

    @Test fun opaquePicturesLoseTheirBackground() {
        val white = 0xFFFFFFFF.toInt()
        val pixels = IntArray(9) { if (it == 4) 0xFF000000.toInt() else white }
        val shape = NavIconStore.silhouette(pixels, 3)
        assertEquals(0, shape[0] ushr 24)
        assertEquals(255, shape[4] ushr 24)
    }
}
