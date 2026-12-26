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

    // Valid expense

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

    // Valid income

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

    // Decimal amounts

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

    // Invalid / excluded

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

    // Exact dedupe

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

    // Registry

    @Test
    public void registryExposesEveryVerifiedProvider() {
        assertEquals(10, ParserRegistry.providers().size());
        assertTrue(ParserRegistry.isSupported("com.bca.mybca.omni.android"));
        assertTrue(ParserRegistry.isSupported("com.jago.digitalBanking"));
        assertTrue(ParserRegistry.isSupported("ovo.id"));
        assertFalse(ParserRegistry.isSupported("com.jago.digitalbanking"));
        assertFalse(ParserRegistry.isSupported("id.co.ovo"));
    }

    // myBCA / Livin: Indonesian and English wording

    private static void assertCaptured(String pkg, String title, String text, long amount, String type) {
        ParsedTransaction parsed = NotificationProcessor.parse(pkg, title, text);
        assertNotNull(title + " | " + text, parsed);
        assertEquals(amount, parsed.amount);
        assertEquals(type, parsed.type);
    }

    @Test
    public void myBcaIndonesianIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Transaksi Debit", "Transaksi debit Rp 50.000 di INDOMARET berhasil.", 50000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Dana Masuk", "Dana masuk Rp 250.000 dari ANI WIJAYA.", 250000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void myBcaEnglishIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Transfer Successful", "You have successfully transferred IDR 100,000.00 to BUDI SANTOSO.", 100000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Incoming Transfer", "You received IDR 250,000.00 from ANI WIJAYA.", 250000L, ParsedTransaction.TYPE_INCOME);
        assertCaptured(p, "Debit Transaction", "Your debit card was used for IDR 50,000.00 at INDOMARET.", 50000L, ParsedTransaction.TYPE_EXPENSE);
    }

    @Test
    public void livinEnglishIsCaptured() {
        String p = "id.bmri.livin";
        assertCaptured(p, "Transfer Successful", "You have transferred Rp100,000 to Budi Santoso.", 100000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Payment Successful", "Your payment of Rp25,000 to Warung Kopi was successful.", 25000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Money Received", "You received Rp250,000 from Ani.", 250000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void transactionWithHarmlessMarketingWordIsNotDropped() {
        assertCaptured("id.bmri.livin", "Pembayaran", "Pembayaran tagihan listrik Rp215.000 berhasil. Nikmati kemudahan bayar tagihan.", 215000L, ParsedTransaction.TYPE_EXPENSE);
    }

    @Test
    public void englishOtpAndPromoStayRejected() {
        assertNull(NotificationProcessor.parse("id.bmri.livin", "Livin'", "Your OTP is 482913. Do not share this code."));
        assertNull(NotificationProcessor.parse("com.bca.mybca.omni.android", "myBCA", "Limited time discount up to IDR 50,000 for you!"));
    }

    // Teks asli dari perangkat: myBCA "Catatan Finansial" dan GoPay top up

    @Test
    public void myBcaCatatanFinansialExpenseIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Catatan Finansial", "Pengeluaran sebesar IDR 21,000.00 di kategori Belanja.", 21000L, ParsedTransaction.TYPE_EXPENSE);
        ParsedTransaction parsed = NotificationProcessor.parse(p, "Catatan Finansial",
                "Pengeluaran sebesar IDR 21,000.00 di kategori Belanja.");
        assertEquals("myBCA", parsed.merchant);
    }

    @Test
    public void myBcaCatatanFinansialIncomeIsCaptured() {
        assertCaptured("com.bca.mybca.omni.android", "Catatan Finansial",
                "Pemasukan sebesar IDR 100,000.00 di kategori Gaji.", 100000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void myBcaDigestIsRejected() {
        assertNull(NotificationProcessor.parse("com.bca.mybca.omni.android", "Catatan Finansial",
                "Pengeluaran sebesar IDR 2,500,000.00 bulan ini di kategori Belanja."));
    }

    @Test
    public void gopayTopUpViaBcaPhoneBankingIsIncome() {
        assertCaptured("com.gojek.gopay", "Top up berhasil",
                "Top up Rp20.000 via BCA Phone banking sudah masuk.", 20000L, ParsedTransaction.TYPE_INCOME);
    }

    // Livin' push wording, and its e-mails as Gmail shows them (names are made up)

    @Test
    public void livinPushWithLoginInvitationIsCaptured() {
        String p = "id.bmri.livin", title = "Ini Dia Transaksi Terbaru Anda";
        String end = " rek. ****1234. Login ke Livin' by Mandiri untuk cek Mutasi Transaksi.";
        assertCaptured(p, title, "Dana Rp 1.000,00 didebit dari" + end, 1000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, title, "Dana Rp 1.000,00 masuk ke" + end, 1000L, ParsedTransaction.TYPE_INCOME);
        assertEquals("Livin' by Mandiri", NotificationProcessor.parse(p, title, "Dana Rp 1.000,00 masuk ke" + end).merchant);
        assertNull(NotificationProcessor.parse(p, "Livin'", "Login baru di perangkat lain. Transaksi Rp1.000 aman."));
    }

    private static final String GMAIL = "com.google.android.gm";

    private static void assertMail(String text, long amount, String merchant) {
        ParsedTransaction parsed = NotificationProcessor.parse(GMAIL, "Livin'", text);
        assertNotNull(text, parsed);
        assertEquals(amount, parsed.amount);
        assertEquals(ParsedTransaction.TYPE_EXPENSE, parsed.type);
        assertEquals(merchant, parsed.merchant);
    }

    @Test
    public void livinMailCutOffBeforeTheAmountKeepsTheShop() {
        String start = "Pembayaran Berhasil!\nPembayaran Berhasil\nHalo PENGGUNA DEMO,\n"
                + "Berikut adalah detail transaksi Anda dengan QR:\nPenerima\nWarung Contoh\nKota Bekasi - ID\nTanggal\n26 Des 2026";
        assertMail(start + "\u2026", 0L, "Warung Contoh");
        assertMail(start + "\nJam\n23:19:01 WIB\nNominal Transaksi\nRp 10.0...", 0L, "Warung Contoh");
        assertMail(start + "\nJam\n23:19:01 WIB\nNominal Transaksi\nRp 10.000,00\nNo. Referensi\n129630509", 10000L, "Warung Contoh");
        assertMail(start.substring(0, start.indexOf("arung")) + "arung Con...", 0L, "Warung Con");
    }

    @Test
    public void otherLivinMailsAreCaptured() {
        assertMail("Top-up Berhasil\nHalo PENGGUNA DEMO,\nBerikut adalah detail transaksi Anda:\nPenyedia Jasa\nGoPay Customer\n****0000\n"
                + "Tanggal\n25 Sep 2026\nJam\n17:28:08 WIB\nNominal Top-up\nRp 50.000,00\nBiaya Transaksi\nRp 1.200,00\nTotal Transaksi\nRp 51.200,00",
                51200L, "GoPay Customer");
        assertMail("Top-up e-money Berhasil\nBerikut adalah detail transaksi Anda:\nPenyedia Jasa\ne-money\n****7267\nTanggal", 0L, "e-money");
        assertMail("Pembayaran Berhasil\nBerikut adalah detail transaksi Anda:\nPenyedia Jasa\nKartu Kredit Mandiri\n****2166\n"
                + "Nominal Pembayaran\nRp 4.626.726,00\nBiaya", 4626726L, "Kartu Kredit Mandiri");
        assertMail("Transfer Berhasil Berikut adalah detail transaksi Anda: Penerima BUDI CONTOH ****1111 Jumlah Transfer Rp 75.000,00 Tanggal", 75000L, "BUDI CONTOH");
    }

    @Test
    public void everyOtherMailIsUnrelated() {
        String receipt = "Pembayaran Berhasil!\nBerikut adalah detail transaksi Anda:\nPenerima\nWarung Contoh";
        for (String[] mail : new String[][]{
                {"Budi", receipt},
                {"Livin'", "Pembayaran Gagal\nBerikut adalah detail transaksi Anda:"},
                {"Livin'", "Transfer Masuk Berhasil\nBerikut adalah detail transaksi Anda:"},
                {"Livin'", "Top-up Berhasil? Dapatkan cashback Rp 50.000,00"},
                {"Livin'", "e-Statement Anda"},
        }) {
            assertEquals(CaptureReason.UNRELATED,
                    com.dompetjatah.app.autocapture.parsers.ParserRegistry.parse(GMAIL, mail[0], mail[1]).reason);
        }
    }
}
