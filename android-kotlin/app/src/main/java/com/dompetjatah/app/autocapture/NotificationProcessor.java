package com.dompetjatah.app.autocapture;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The notification pipeline, free of Android dependencies so it can be unit
 * tested directly.
 *
 * received -> package filter -> monitoring preference -> parse -> dedupe -> persist
 *          -> capture_log
 */
public final class NotificationProcessor {

    private NotificationProcessor() {
    }

    /** Identity plus content of a notification, see {@link Dedupe#contentHash}. */
    public static String dedupeKey(String packageName, int notificationId, String tag,
                                   String title, String text) {
        return Dedupe.contentHash(packageName, notificationId, tag, title, text);
    }

    /**
     * Whether a notification should be parsed at all. Kept separate so the service
     * can skip work for packages the user did not enable.
     */
    public static boolean isEligible(String packageName, boolean monitored) {
        return monitored && ParserRegistry.isSupported(packageName);
    }

    /** The transaction in the notification, or null when it is not one. */
    public static ParsedTransaction parse(String packageName, String title, String text) {
        ParseResult result = ParserRegistry.parse(packageName, title, text);
        return result == null ? null : result.transaction;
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
