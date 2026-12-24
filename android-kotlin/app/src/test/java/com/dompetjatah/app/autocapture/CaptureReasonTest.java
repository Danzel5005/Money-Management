package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import org.junit.Test;

/** Every refusal names its reason, so it can be shown to the user. */
public class CaptureReasonTest {

    private static void refused(CaptureReason expected, String title, String text) {
        ParseResult result = ParserRegistry.parse("com.bca", title, text);
        assertNull(text, result.transaction);
        assertEquals(text, expected, result.reason);
    }

    @Test
    public void refusalsNameTheirReason() {
        refused(CaptureReason.OTP, "BCA", "Kode OTP kamu adalah 123456");
        refused(CaptureReason.LOGIN, "BCA", "Login berhasil dari perangkat baru");
        refused(CaptureReason.PROMO, "BCA", "Dapatkan cashback Rp50.000 untuk pembayaran QRIS");
        refused(CaptureReason.DIGEST, "BCA", "Total pembayaran bulan ini Rp2.500.000");
        refused(CaptureReason.NO_AMOUNT, "BCA", "Pembayaran berhasil");
        refused(CaptureReason.NO_AMOUNT, "BCA", "Sisa saldo Rp475.000");
        refused(CaptureReason.AMBIGUOUS_AMOUNT, "BCA", "Transfer Rp50.000 dan Rp75.000 ke BUDI");
        refused(CaptureReason.NO_DIRECTION, "BCA", "Tagihan Rp50.000 jatuh tempo besok");
        refused(CaptureReason.EMPTY_TEXT, "", " ");
        refused(CaptureReason.EMPTY_TEXT, null, null);
    }

    @Test
    public void hiddenSensitiveContentIsRefusedInAnyLanguage() {
        // Android 15+ replaces the text; the wording differs per language and version.
        refused(CaptureReason.NO_AMOUNT, "BCA", "Sensitive notification content hidden");
        refused(CaptureReason.NO_AMOUNT, "BCA", "Konten notifikasi sensitif disembunyikan");
    }

    @Test
    public void aCaptureCarriesItsTransaction() {
        ParseResult result = ParserRegistry.parse("com.bca", "BCA", "Pembayaran Rp5.000 berhasil");
        assertNotNull(result.transaction);
        assertEquals(CaptureReason.CAPTURED, result.reason);
        assertEquals("captured", result.reason.result());
        assertEquals("skipped", CaptureReason.PROMO.result());
        assertEquals("error", CaptureReason.ERROR.result());
    }

    @Test
    public void unknownPackageIsNeverParsed() {
        assertNull(ParserRegistry.parse("com.example", "Bank", "Pembayaran Rp5.000 berhasil"));
    }
}
