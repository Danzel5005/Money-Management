package com.dompetjatah.app.autocapture;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Captures transaction notifications while no WebView exists.
 *
 * Runs in its own process-less service slot, driven by the system, and writes
 * straight to the pending database. It never needs the app to be open.
 */
public class TransactionNotificationListener extends NotificationListenerService {

    private static final String TAG = "AutoCapture";

    /** Serialized so inserts cannot race each other and defeat dedupe. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private static volatile boolean connected = false;

    public static boolean isConnected() {
        return connected;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        connected = true;
        // Honour the raw-text retention window even if the app is never opened.
        final Context context = getApplicationContext();
        worker.execute(() -> {
            try {
                long cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000;
                new AutoCaptureStore(new AutoCaptureDb(context)).purgeRawTextOlderThan(cutoff);
            } catch (RuntimeException error) {
                Log.w(TAG, "Raw text purge skipped", error);
            }
        });
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        connected = false;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        final String packageName = sbn.getPackageName();
        final int notificationId = sbn.getId();
        final String tag = sbn.getTag();
        final long postedAt = sbn.getPostTime();

        final Notification notification = sbn.getNotification();
        if (notification == null) return;
        // Ongoing notifications are progress/status, not completed transactions.
        if ((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
        if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        final Bundle extras = notification.extras;
        if (extras == null) return;
        final String title = string(extras, Notification.EXTRA_TITLE);
        String text = string(extras, Notification.EXTRA_BIG_TEXT);
        if (text.isEmpty()) text = string(extras, Notification.EXTRA_TEXT);
        if (title.isEmpty() && text.isEmpty()) return;

        final String body = text;
        final Context context = getApplicationContext();

        worker.execute(() -> {
            try {
                process(context, packageName, notificationId, tag, title, body, postedAt);
            } catch (RuntimeException error) {
                // Never log notification content here: it may contain balances.
                Log.w(TAG, "Notification processing failed for " + packageName);
            }
        });
    }

    /**
     * The pipeline. Package-independent so the debug test entry point can reuse it
     * with an explicit package name.
     */
    static PendingTransaction process(Context context, String packageName, int notificationId,
                                      String tag, String title, String text, long postedAt) {
        AutoCaptureDb db = new AutoCaptureDb(context);
        if (!NotificationProcessor.isEligible(packageName, db.isMonitoring(packageName))) {
            return null;
        }

        ParsedTransaction parsed = NotificationProcessor.parse(packageName, title, text);
        if (parsed == null) return null;

        String dedupeKey = NotificationProcessor.dedupeKey(
                packageName, notificationId, tag, title, text);
        String rawText = AutoCapturePrefs.rawLoggingEnabled(context)
                ? TextRules.normalize(title) + " | " + TextRules.normalize(text)
                : null;

        return new AutoCaptureStore(db).insert(parsed, packageName, postedAt, dedupeKey, rawText);
    }

    /**
     * Debug-only entry point used by the ADB test harness.
     *
     * Returns null in release builds, so a shipped app can never be fed a
     * fabricated notification.
     */
    public static PendingTransaction injectForTest(Context context, String packageName,
                                                   int notificationId, String title,
                                                   String text, long postedAt) {
        if (!AutoCapturePrefs.debugTestEnabled(context)) return null;
        return process(context, packageName, notificationId, "adb-test", title, text, postedAt);
    }

    /** Re-arms the listener after a connection loss, if the user still granted access. */
    public static void requestRebindIfEnabled(Context context) {
        try {
            NotificationListenerService.requestRebind(
                    new ComponentName(context, TransactionNotificationListener.class));
        } catch (RuntimeException error) {
            Log.w(TAG, "Rebind request ignored");
        }
    }

    private static String string(Bundle extras, String key) {
        CharSequence value = extras.getCharSequence(key);
        return value == null ? "" : value.toString().trim();
    }

    @Override
    public void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
