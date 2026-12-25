package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {

    private val wallets = listOf(wallet("a", 1_000_000, name = "BCA"), wallet("b", 0, name = "=Tabungan"))

    private fun rows(vararg entries: Entry) =
        transactionsCsv(AppState(wallets = wallets, expenses = entries.toList())).split("\r\n").drop(1).dropLast(1)

    @Test
    fun `it opens in Excel with all nine columns`() {
        val text = transactionsCsv(AppState(wallets = wallets))
        assertEquals("\uFEFFTanggal;Jam;Jenis;Dompet;Dompet tujuan;Kategori;Catatan;Nominal;Biaya admin\r\n", text)
    }

    @Test
    fun `a transfer is one row with its fee`() {
        val transfer = entry("t", type = TYPE_TRANSFER, walletId = null, amount = 200_000, fee = 2_500, fromWalletId = "a", toWalletId = "b", date = "2026-12-26")
        val fee = entry("f", walletId = "a", amount = 2_500, category = "Biaya Admin", date = "2026-12-26").copy(linkedTransferId = "t")
        assertEquals(listOf("2026-12-26;12:00;Transfer;BCA;'=Tabungan;;;200000;2500"), rows(transfer, fee))
        // A fee whose transfer is gone still counts as money spent.
        assertEquals(1, rows(fee).size)
    }

    @Test
    fun `notes can not break the table or run as a formula`() {
        val rows = rows(
            entry("1", walletId = "a", amount = 5, category = "Makanan", note = "nasi; \"telur\"", date = "2026-12-02"),
            entry("2", walletId = "a", amount = 6, category = "Makanan", note = "=1+1", date = "2026-12-01"),
        )
        assertEquals("2026-12-01;12:00;Pengeluaran;BCA;;Makanan;'=1+1;6;0", rows[0])
        assertEquals("2026-12-02;12:00;Pengeluaran;BCA;;Makanan;\"nasi; \"\"telur\"\"\";5;0", rows[1])
    }

    @Test
    fun `adjustments and debts have a type of their own`() {
        val adjusted = entry("1", type = TYPE_INCOME, walletId = "a", amount = 5).copy(kind = KIND_ADJUSTMENT)
        val lent = entry("2", walletId = "a", amount = 6).copy(kind = KIND_DEBT, debtId = "2")
        assertEquals(listOf("Penyesuaian masuk", "Utang-piutang keluar"), rows(adjusted, lent).map { it.split(";")[2] })
    }
}
