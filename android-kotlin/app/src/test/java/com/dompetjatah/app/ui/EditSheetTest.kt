package com.dompetjatah.app.ui

import com.dompetjatah.app.domain.Entry
import com.dompetjatah.app.domain.TYPE_EXPENSE
import com.dompetjatah.app.domain.TYPE_INCOME
import com.dompetjatah.app.domain.TYPE_TRANSFER
import org.junit.Assert.assertEquals
import org.junit.Test

class EditSheetTest {
    private fun entry(type: String) = Entry(
        id = "e1", type = type, walletId = "a", amount = 300_000,
        category = null, note = null, date = "2026-12-22", time = null, timestamp = null,
    )

    @Test
    fun `a transfer is edited as a transfer, never as an expense`() {
        assertEquals(Sheet.Transfer(editingId = "e1"), editSheet(entry(TYPE_TRANSFER)))
    }

    @Test
    fun `an expense and an income keep their own type`() {
        for (type in listOf(TYPE_EXPENSE, TYPE_INCOME)) {
            assertEquals(Sheet.TransactionEntry(editingId = "e1", entryType = type), editSheet(entry(type)))
        }
    }
}
