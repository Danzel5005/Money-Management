package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Exact dedupe: a repost is one transaction, the same text tomorrow is another. */
public class DedupeTest {

    private static final long NOON = 1_700_000_000_000L;
    private static final long MINUTE = 60_000L;
    private static final long DAY = 24 * 60 * MINUTE;

    /** The table reduced to the columns the decision reads. */
    private static final class Table {
        final List<Dedupe.Row> rows = new ArrayList<>();

        boolean post(String title, String text, long postedAt) {
            String hash = Dedupe.contentHash("id.dana", 7, null, title, text);
            if (Dedupe.isDuplicate(rows, hash, hash, postedAt)) return false;
            rows.add(new Dedupe.Row(hash, postedAt));
            return true;
        }
    }

    @Test
    public void repostWithinTwoMinutesIsOneRow() {
        Table table = new Table();
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON));
        assertFalse(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON + 2 * MINUTE));
        assertFalse(table.post("DANA", "Pembayaran  Rp25.000 berhasil", NOON - MINUTE));
        assertEquals(1, table.rows.size());
    }

    @Test
    public void identicalTextNextDayIsTwoRows() {
        Table table = new Table();
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON));
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON + DAY));
        assertEquals(2, table.rows.size());
    }

    @Test
    public void justOverTwoMinutesIsAnotherTransaction() {
        Table table = new Table();
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON));
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON + 2 * MINUTE + 1));
    }

    @Test
    public void catchUpOfTheSamePostTimeAddsNothing() {
        Table table = new Table();
        assertTrue(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON));
        assertFalse(table.post("DANA", "Pembayaran Rp25.000 berhasil", NOON));
    }

    @Test
    public void rowFromBeforeTheUpgradeIsRecognisedEvenWhenMoreTextIsReadNow() {
        // v2 hashed only one text field; v3 may read more of the same notification.
        String old = Dedupe.contentHash("id.dana", 7, null, "DANA", "Rp25.000");
        String now = Dedupe.contentHash("id.dana", 7, null, "DANA", "Rp25.000 ke Toko A");
        List<Dedupe.Row> rows = new ArrayList<>();
        rows.add(new Dedupe.Row(old, NOON));
        assertTrue(Dedupe.isDuplicate(rows, now, old, NOON));
        // Another moment and other content: the narrow v2 hash alone proves nothing.
        assertFalse(Dedupe.isDuplicate(rows, now, old, NOON + MINUTE));
    }

    @Test
    public void rowKeyFollowsPostTime() {
        String hash = Dedupe.contentHash("id.dana", 7, null, "DANA", "x");
        assertEquals(Dedupe.rowKey(hash, NOON), Dedupe.rowKey(hash, NOON));
        assertNotEquals(Dedupe.rowKey(hash, NOON), Dedupe.rowKey(hash, NOON + 1));
        assertNotEquals(hash, Dedupe.rowKey(hash, NOON));
    }

    @Test
    public void contentHashKeepsTheV2Formula() {
        // Rows copied from v2 hold this exact value in dedupe_key.
        assertEquals(NotificationProcessor.sha256("id.dana|7||dana|pembayaran rp25.000 berhasil"),
                Dedupe.contentHash("id.dana", 7, null, "DANA", "Pembayaran  Rp25.000 berhasil"));
    }
}
