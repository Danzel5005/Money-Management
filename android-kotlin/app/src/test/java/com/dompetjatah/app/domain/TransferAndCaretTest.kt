package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TransferAndCaretTest {
    private fun entry(id: String, type: String = "expense", amount: Long, linked: String? = null) = Entry(
        id = id, type = type, walletId = "a", amount = amount, category = null, note = null,
        date = "2026-12-14", time = null, timestamp = null, linkedTransferId = linked,
    )

    private val entries = listOf(
        entry("e", amount = 100L),
        entry("t", type = TYPE_TRANSFER, amount = 200L),
        entry("f", amount = 5L, linked = "t"),
    )

    @Test
    fun newTransferCountsEveryEntry() {
        assertEquals(listOf("e", "t", "f"), entriesExcludingTransfer(entries, null).map { it.id })
    }

    @Test
    fun editedTransferLeavesOutItselfAndItsFee() {
        assertEquals(listOf("e"), entriesExcludingTransfer(entries, "t").map { it.id })
    }

    /** Typing digit by digit at the caret must give the number typed. */
    @Test
    fun typingDigitByDigitKeepsTheirOrder() {
        var text = ""
        var caret = 0
        for (digit in "1234567") {
            val typed = text.take(caret) + digit + text.drop(caret)
            val formatted = Money.formatInput(typed)
            caret = Money.caretAfterFormat(typed, caret + 1, formatted)
            text = formatted
        }
        assertEquals("1.234.567", text)
        assertEquals(text.length, caret)
    }

    @Test
    fun caretStaysBehindTheDigitEditedInTheMiddle() {
        // 12|.345 with a 9 typed -> 129.|345, three digits still behind
        assertEquals(4, Money.caretAfterFormat("129.345", 3, "129.345"))
        // 1.2|34 with the 2 deleted -> 1|34
        assertEquals(1, Money.caretAfterFormat("1.34", 2, "134"))
    }
}
