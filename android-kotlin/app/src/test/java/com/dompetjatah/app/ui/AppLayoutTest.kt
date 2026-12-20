package com.dompetjatah.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLayoutTest {
    @Test fun portraitKeepsTheBottomBar() {
        val layout = AppLayout.of(411f, 914f)
        assertFalse(layout.landscape || layout.sidebar || layout.compact)
        assertFalse(AppLayout.of(800f, 1280f).sidebar)
    }

    @Test fun smallLandscapeUsesTheLowBar() {
        val layout = AppLayout.of(640f, 360f)
        assertTrue(layout.landscape && layout.compact && layout.twoColumns)
        assertFalse(layout.sidebar)
        assertEquals(46f, layout.fabSize.value, 0f)
    }

    @Test fun wideLandscapeGetsTheSidebar() {
        assertFalse(AppLayout.of(760f, 360f).sidebar)
        assertTrue(AppLayout.of(761f, 360f).sidebar)
        assertTrue(AppLayout.of(900f, 400f).compact)
        assertFalse(AppLayout.of(901f, 400f).compact)
    }

    @Test fun headerDropsTheBrandBeforeTheDate() {
        assertEquals(HeaderFit(true, true), HeaderFit.of(300f, 100f, 150f, 16f))
        assertEquals(HeaderFit(false, true), HeaderFit.of(200f, 100f, 150f, 16f))
        assertEquals(HeaderFit(false, false), HeaderFit.of(120f, 100f, 150f, 16f))
    }
}
