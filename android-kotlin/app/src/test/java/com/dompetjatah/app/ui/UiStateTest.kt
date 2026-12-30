package com.dompetjatah.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class UiStateTest {
    @Test
    fun `closing a saved form leaves nothing saved behind for the next one`() {
        val closed = UiState(sheet = Sheet.Transfer(), sheetVisible = true, saved = true).withTopClosed()
        assertNull(closed.sheet)
        assertFalse(closed.saved)
    }

    @Test
    fun `an edit card closes back to the list under it`() {
        val list = Sheet.AllEntries("all")
        val open = UiState(sheet = list, sheetVisible = true, overSheet = Sheet.Transfer("t"), overVisible = true, saved = true)
        assertEquals(open.copy(overSheet = null, overVisible = false, saved = false), open.withTopClosed())
    }
}
