package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Synthetic texts for the shared rules: exclusions, main amount and direction. */
public class ParserRulesTest {

    private static final String IN = ParsedTransaction.TYPE_INCOME;
    private static final String OUT = ParsedTransaction.TYPE_EXPENSE;

    private static ParsedTransaction parse(String text) {
        return NotificationProcessor.parse("com.gojek.gopay", "GoPay", text);
    }

    private static ParsedTransaction captured(String text, String type, long amount) {
        ParsedTransaction parsed = parse(text);
        assertNotNull(text, parsed);
        assertEquals(text, type, parsed.type);
        assertEquals(text, amount, parsed.amount);
        return parsed;
    }

    private static void refused(String text) {
        assertNull(text, parse(text));
    }

    // Finished transactions that mention a promotion ---------------------------

    @Test
    public void paymentWithCashbackIsAnExpense() {
        assertEquals("Kopi Kenangan", captured(
                "Pembayaran Rp25.000 ke Kopi Kenangan berhasil. Kamu dapat cashback Rp1.000",
                OUT, 25000L).merchant);
        captured("Pembayaran Rp25.000 berhasil, kamu dapat cashback Rp1.000", OUT, 25000L);
        captured("Pembayaran Rp25.000 berhasil. Kamu dapat Rp1.000 cashback", OUT, 25000L);
    }

    @Test
    public void paymentWithVoucherHintIsAnExpense() {
        captured("Pembayaran Rp25.000 berhasil. Pakai voucher", OUT, 25000L);
    }

    @Test
    public void titleCanCarryTheProof() {
        ParsedTransaction parsed = NotificationProcessor.parse("com.gojek.gopay",
                "Pembayaran berhasil!", "Rp25.000 ke Kopi Kenangan. Kamu dapat cashback Rp1.000");
        assertNotNull(parsed);
        assertEquals(25000L, parsed.amount);
    }

    @Test
    public void advertisementsStayRefused() {
        refused("Dapatkan cashback Rp50.000 untuk pembayaran QRIS");
        refused("Pembayaran berhasil! Dapatkan cashback Rp50.000");
        refused("Bayar Rp50.000 dan dapatkan voucher jika transaksi berhasil");
        refused("Dapatkan voucher setelah pembayaran Rp50.000 berhasil");
        refused("Top up Rp100.000 sekarang dan dapatkan cashback Rp10.000");
        refused("Setiap transfer Rp50.000 berhasil, kamu dapat poin reward");
        refused("Sudah bayar Rp50.000? Klaim sekarang vouchernya");
        refused("Pembayaran Rp50.000 tidak berhasil. Pakai voucher");
    }

    // Codes ---------------------------------------------------------------------

    @Test
    public void transactionCodeIsNotAnOtp() {
        assertEquals("BUDI", captured(
                "Transfer Rp100.000 ke BUDI berhasil. Kode transaksi 123456", OUT, 100000L).merchant);
        captured("Pembayaran Rp100.000 ke Toko A berhasil. Kode referensi: 123456", OUT, 100000L);
        captured("Pembayaran Rp100.000 ke Toko A berhasil. Kode pembayaran 88123456", OUT, 100000L);
    }

    @Test
    public void realCodesStayRefused() {
        refused("Kode 123456 untuk pembayaran Rp100.000 ke Toko A");
        refused("Kode transaksi 123456 untuk transfer Rp100.000 ke BUDI. Jangan berikan ke siapa pun");
        refused("Kode transaksi 123456. Kode kamu 9988 untuk transfer Rp100.000 ke BUDI");
        refused("Kode OTP 123456 untuk pembayaran Rp100.000 berhasil dikirim");
    }

    // Main amount ----------------------------------------------------------------

    @Test
    public void topUpOfTheBalanceIsAnIncome() {
        captured("Isi saldo Rp50.000 berhasil", IN, 50000L);
    }

    @Test
    public void amountTakenFromTheBalanceIsTheExpense() {
        assertEquals("Alfamart", captured(
                "Saldo GoPay kamu terpotong Rp25.000 untuk pembayaran ke Alfamart",
                OUT, 25000L).merchant);
        captured("Saldo GoPay kamu terpotong Rp25.000 menjadi Rp475.000", OUT, 25000L);
    }

    @Test
    public void adminFeeIsNeitherTheAmountNorAddedToIt() {
        captured("Transfer Rp50.000 berhasil. Biaya admin Rp2.500", OUT, 50000L);
        captured("Transfer Rp50.000 ke BUDI berhasil (biaya admin Rp2.500)", OUT, 50000L);
        captured("Top up Rp50.000 berhasil. Biaya admin Rp1.000", IN, 50000L);
    }

    @Test
    public void aFeeOnItsOwnIsTheTransaction() {
        captured("Biaya admin Rp6.500 telah didebit dari rekening", OUT, 6500L);
        refused("Transfer berhasil. Biaya admin Rp2.500");
    }

    @Test
    public void closingBalanceIsNeverTheAmount() {
        captured("Pembayaran Rp25.000 ke Toko A berhasil. Sisa saldo Rp475.000", OUT, 25000L);
        captured("Pembayaran Rp25.000 ke Toko A berhasil. Diskon Rp5.000", OUT, 25000L);
        refused("Saldo setelah pembayaran Rp25.000 adalah Rp475.000");
        refused("Pembayaran berhasil. Saldo akhir sebesar Rp475.000");
        refused("Saldo setelah pembayaran ke Alfamart Rp475.000");
    }

    @Test
    public void repeatedAmountIsOneAmountAndTwoAmountsAreRefused() {
        captured("Pembayaran Rp25.000 berhasil\nPembayaran Rp25.000 ke Toko A", OUT, 25000L);
        refused("Transfer Rp50.000 dan Rp75.000 ke BUDI berhasil");
        refused("Pembayaran Rp50.000 ke Toko A. Pembayaran Rp75.000 ke Toko B");
    }

    // Direction ------------------------------------------------------------------

    @Test
    public void paymentReceivedByTheShopIsAnExpense() {
        assertEquals("Toko Maju", captured(
                "Pembayaran Rp50.000 ke Toko Maju telah diterima", OUT, 50000L).merchant);
        captured("Transfer Rp50.000 kepada BUDI telah diterima", OUT, 50000L);
        captured("Pembayaran QRIS Rp50.000 ke Toko Maju telah diterima", OUT, 50000L);
    }

    @Test
    public void paymentReceivedFromSomeoneIsAnIncome() {
        assertEquals("Budi", captured("Pembayaran diterima dari Budi Rp50.000", IN, 50000L).merchant);
        captured("Pembayaran QRIS Rp50.000 diterima dari Budi", IN, 50000L);
        captured("Dana diterima Rp50.000 dari Siti via QRIS", IN, 50000L);
        captured("Transfer masuk Rp50.000 dari Budi ke rekening kamu", IN, 50000L);
    }

    @Test
    public void laterSentencesDoNotTurnTheDirection() {
        captured("Transfer Rp50.000 berhasil dikirim ke Budi. Dana masuk ke rekening penerima",
                OUT, 50000L);
        captured("Pembayaran Rp50.000 ke Toko A berhasil. Refund maksimal 7 hari", OUT, 50000L);
        captured("Refund Rp50.000 dari pembayaran ke Toko A berhasil", IN, 50000L);
    }

    @Test
    public void unclearDirectionIsRefused() {
        refused("Transfer berhasil Rp50.000 telah diterima");
        refused("Rp50.000");
    }

    @Test
    public void merchantNameIsNotCutInsideAWord() {
        assertEquals("Warung Onde", captured(
                "Pembayaran Rp25.000 di Warung Onde berhasil", OUT, 25000L).merchant);
    }

    @Test
    public void bankDigestIsNotRescuedByAnotherParser() {
        assertNull(NotificationProcessor.parse("com.bca", "Ringkasan",
                "Total pembayaran ke merchant bulan ini Rp2.500.000"));
    }
}
