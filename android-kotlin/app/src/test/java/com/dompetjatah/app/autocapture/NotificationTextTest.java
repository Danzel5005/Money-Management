package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Joining the text fields of one notification. */
public class NotificationTextTest {

    private static final List<String> NO_LINES = Collections.emptyList();

    @Test
    public void repeatedFieldsAreKeptOnce() {
        assertEquals("Pembayaran Rp25.000 berhasil", NotificationText.body(
                "Pembayaran Rp25.000 berhasil", "Pembayaran  Rp25.000 berhasil", NO_LINES));
        assertEquals("DANA", NotificationText.title("DANA", "DANA"));
    }

    @Test
    public void shortFieldInsideTheLongOneAddsNothing() {
        String big = "Pembayaran Rp25.000 berhasil di Kopi Kenangan. Lihat detail.";
        assertEquals(big, NotificationText.body(big, "Pembayaran Rp25.000 berhasil", NO_LINES));
        assertEquals(big, NotificationText.body("Pembayaran Rp25.000 berhasil", big, NO_LINES));
    }

    @Test
    public void fieldsThatCompleteEachOtherAreJoined() {
        assertEquals("Rp25.000\nPembayaran ke Toko A berhasil", NotificationText.body(
                "Rp25.000", "Pembayaran ke Toko A berhasil", NO_LINES));
    }

    @Test
    public void linesAreReadWhenTheyAreTheOnlyText() {
        assertEquals("Pembayaran berhasil\nRp25.000 ke Toko A", NotificationText.body(
                "", "", Arrays.asList("Pembayaran berhasil", "Rp25.000 ke Toko A")));
    }

    @Test
    public void olderTransactionsInTheLineHistoryDoNotHideTheNewestOne() {
        assertEquals("Pembayaran Rp25.000 berhasil", NotificationText.body(
                "", "Pembayaran Rp25.000 berhasil",
                Arrays.asList("Pembayaran Rp25.000 berhasil", "Pembayaran Rp10.000 berhasil")));
    }

    @Test
    public void severalTransactionsWithoutANewestOneAreRefused() {
        String body = NotificationText.body("", "",
                Arrays.asList("Pembayaran Rp25.000 berhasil", "Pembayaran Rp10.000 berhasil"));
        assertNull(NotificationProcessor.parse("id.dana", "DANA", body));
    }

    @Test
    public void sameAmountInTwoFieldsIsOneAmount() {
        String body = NotificationText.body("Pembayaran ke Toko A Rp25.000 berhasil. Lihat detail",
                "Pembayaran Rp25.000 berhasil", NO_LINES);
        ParsedTransaction parsed = NotificationProcessor.parse("id.dana", "DANA", body);
        assertNotNull(parsed);
        assertEquals(25000L, parsed.amount);
    }

    @Test
    public void nothingToReadIsEmpty() {
        assertEquals("", NotificationText.body(null, " ", Arrays.asList("", null)));
        assertEquals("", NotificationText.title(null, null));
    }
}
