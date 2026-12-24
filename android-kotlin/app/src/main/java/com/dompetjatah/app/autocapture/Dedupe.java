package com.dompetjatah.app.autocapture;

/**
 * Decides whether a notification was already recorded. Free of Android types so
 * the rule is unit tested; {@link AutoCaptureStore} only fetches the rows.
 *
 * Android reposts and updates the same notification, so equal content within a
 * short window is one transaction. The same content later is a new transaction:
 * people do pay the same shop the same amount on different days.
 */
final class Dedupe {

    static final long REPOST_WINDOW_MS = 2 * 60 * 1000L;

    /** The columns of a stored row that the decision needs. */
    static final class Row {
        final String contentHash;
        final long postedAt;

        Row(String contentHash, long postedAt) {
            this.contentHash = contentHash;
            this.postedAt = postedAt;
        }
    }

    private Dedupe() {
    }

    /**
     * Identity plus normalized content, without the time. The formula is frozen:
     * rows from database v2 carry it as their content hash.
     */
    static String contentHash(String packageName, int notificationId, String tag,
                              String title, String text) {
        String material = (packageName == null ? "" : packageName)
                + "|" + notificationId
                + "|" + (tag == null ? "" : tag)
                + "|" + TextRules.normalize(title)
                + "|" + TextRules.normalize(text);
        return NotificationProcessor.sha256(material);
    }

    /** The UNIQUE value of a row: this content at this moment. */
    static String rowKey(String contentHash, long postedAt) {
        return NotificationProcessor.sha256(contentHash + "|" + postedAt);
    }

    /**
     * @param legacyHash hash of the single text field v2 read. It covers less text
     *                   than contentHash, so it only counts at the same post time.
     */
    static boolean isDuplicate(Iterable<Row> rows, String contentHash, String legacyHash,
                               long postedAt) {
        for (Row row : rows) {
            long gap = Math.abs(row.postedAt - postedAt);
            if (row.contentHash.equals(contentHash) && gap <= REPOST_WINDOW_MS) return true;
            if (row.contentHash.equals(legacyHash) && gap == 0) return true;
        }
        return false;
    }
}
