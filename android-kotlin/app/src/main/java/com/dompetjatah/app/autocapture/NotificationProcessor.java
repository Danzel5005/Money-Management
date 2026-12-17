package com.dompetjatah.app.autocapture;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The notification pipeline, free of Android dependencies so it can be unit
 * tested directly.
 *
 * received -> package filter -> monitoring preference -> parse -> validate
 *          -> exact dedupe key -> persist
 */
public final class NotificationProcessor {

    private NotificationProcessor() {
    }

    /**
     * Stable key for exact dedupe.
     *
     * Android reposts and updates the same notification, so the key is derived
     * from the notification identity plus normalized content. Posting time is
     * deliberately excluded: an updated notification keeps its key and therefore
     * cannot create a second row.
     */
    public static String dedupeKey(String packageName, int notificationId, String tag,
                                   String title, String text) {
        String material = (packageName == null ? "" : packageName)
                + "|" + notificationId
                + "|" + (tag == null ? "" : tag)
                + "|" + TextRules.normalize(title)
                + "|" + TextRules.normalize(text);
        return sha256(material);
    }

    /**
     * Whether a notification should be parsed at all. Kept separate so the service
     * can skip work for packages the user did not enable.
     */
    public static boolean isEligible(String packageName, boolean monitored) {
        return monitored && ParserRegistry.isSupported(packageName);
    }

    /** Parses the notification, or returns null when it is not a transaction. */
    public static ParsedTransaction parse(String packageName, String title, String text) {
        if (!ParserRegistry.isSupported(packageName)) return null;
        ParsedTransaction parsed = ParserRegistry.parse(packageName, title, text);
        if (parsed == null || !parsed.isValid()) return null;
        return parsed;
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException error) {
            // SHA-256 is guaranteed on every Android runtime.
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
