package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import org.junit.Test;

/**
 * Provider and pipeline fixtures.
 *
 * Fixtures describe the notification shapes these providers are known to send.
 * They are marked BETA in the UI because provider wording changes without notice.
 */
public class ParserFixtureTest {

    // ------------------------------------------------------------------
    // Valid expense
    // ------------------------------------------------------------------

    @Test
    public void gopayExpenseIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("com.gojek.gopay", "GoPay",
                "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan");
        assertNotNull(parsed);
        assertEquals(25000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
    }

    @Test
    public void danaExpenseIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("id.dana", "DANA",
                "Pembayaran Rp75.500 berhasil ke Toko Berkah");
        assertNotNull(parsed);
        assertEquals(75500L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
    }

    // ------------------------------------------------------------------
    // Valid income
    // ------------------------------------------------------------------

    @Test
    public void ovoIncomeIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("ovo.id", "OVO",
                "Transfer masuk sebesar Rp150.000 dari Budi");
        assertNotNull(parsed);
        assertEquals(150000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_INCOME, parsed.type);
    }

    @Test
    public void shopeepayIncomeIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("com.shopeepay.id", "ShopeePay",
                "Dana diterima Rp99.000 dari Siti");
        assertNotNull(parsed);
        assertEquals(99000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_INCOME, parsed.type);
    }

    // ------------------------------------------------------------------
    // Decimal amounts
    // ------------------------------------------------------------------

    @Test
    public void decimalAmountRoundsToWholeRupiah() {
        ParsedTransaction parsed = NotificationProcessor.parse("id.dana", "DANA",
                "Pembayaran berhasil Rp25.000,50 di Toko A");
        assertNotNull(parsed);
        assertEquals(25001L, parsed.amount);
    }

    @Test
    public void bankTransferExpenseIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("com.bca", "BCA mobile",
                "Transaksi debit Rp250.000 di Indomaret");
        assertNotNull(parsed);
        assertEquals(250000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
    }

    @Test
    public void livinTransferIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("id.bmri.livin", "Livin' by Mandiri",
                "Transfer keluar sebesar Rp500.000 ke Andi");
        assertNotNull(parsed);
        assertEquals(500000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
    }

    @Test
    public void brimoTransferIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("id.co.bri.brimo", "BRImo",
                "Transfer berhasil Rp1.250.000 ke Toko Maju");
        assertNotNull(parsed);
        assertEquals(1250000L, parsed.amount);
    }

    @Test
    public void jagoPaymentIsCaptured() {
        ParsedTransaction parsed = NotificationProcessor.parse("com.jago.digitalBanking", "Jago",
                "Kamu membayar Rp45.000 di Warung Makan");
        assertNotNull(parsed);
        assertEquals(45000L, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
    }

    // ------------------------------------------------------------------
    // Invalid / excluded
    // ------------------------------------------------------------------

    @Test
    public void otpIsRejected() {
        assertNull(NotificationProcessor.parse("com.gojek.gopay", "GoPay",
                "Kode OTP kamu adalah 123456"));
        assertNull(NotificationProcessor.parse("id.dana", "DANA",
                "Kode verifikasi 998877. Jangan bagikan kode ini."));
    }

    @Test
    public void promotionalNotificationIsRejected() {
        assertNull(NotificationProcessor.parse("ovo.id", "OVO",
                "Promo cashback hingga Rp50.000 untukmu! Klaim sekarang."));
        assertNull(NotificationProcessor.parse("com.shopeepay.id", "ShopeePay",
                "Diskon 50% voucher belanja, buruan sebelum kadaluarsa"));
    }

    @Test
    public void loginNotificationIsRejected() {
        assertNull(NotificationProcessor.parse("com.bca", "BCA mobile",
                "Login berhasil dari perangkat baru"));
    }

    @Test
    public void notificationWithoutAmountIsRejected() {
        assertNull(NotificationProcessor.parse("id.dana", "DANA",
                "Pembayaran berhasil"));
    }

    @Test
    public void unknownFormatIsRejected() {
        assertNull(NotificationProcessor.parse("com.gojek.gopay", "GoPay",
                "Halo, ada yang bisa kami bantu?"));
    }

    @Test
    public void unsupportedPackageIsNeverParsed() {
        assertNull(NotificationProcessor.parse("com.example.unknown", "Bank Lain",
                "Pembayaran berhasil Rp25.000"));
    }

    // ------------------------------------------------------------------
    // Exact dedupe
    // ------------------------------------------------------------------

    @Test
    public void dedupeKeyIsStableForRepostedNotification() {
        String first = NotificationProcessor.dedupeKey("id.dana", 42, "tag",
                "DANA", "Pembayaran Rp25.000 berhasil");
        String second = NotificationProcessor.dedupeKey("id.dana", 42, "tag",
                "DANA", "Pembayaran  Rp25.000 berhasil");
        assertEquals(first, second);
    }

    @Test
    public void dedupeKeyDiffersPerProviderAndId() {
        String gopay = NotificationProcessor.dedupeKey("com.gojek.gopay", 1, null, "t", "x");
        String dana = NotificationProcessor.dedupeKey("id.dana", 1, null, "t", "x");
        String otherId = NotificationProcessor.dedupeKey("com.gojek.gopay", 2, null, "t", "x");
        assertFalse(gopay.equals(dana));
        assertFalse(gopay.equals(otherId));
    }

    // ------------------------------------------------------------------
    // Registry
    // ------------------------------------------------------------------

    @Test
    public void registryExposesEveryVerifiedProvider() {
        assertEquals(8, ParserRegistry.providers().size());
        assertTrue(ParserRegistry.isSupported("com.jago.digitalBanking"));
        assertTrue(ParserRegistry.isSupported("ovo.id"));
        assertFalse(ParserRegistry.isSupported("com.jago.digitalbanking"));
        assertFalse(ParserRegistry.isSupported("id.co.ovo"));
    }
}
