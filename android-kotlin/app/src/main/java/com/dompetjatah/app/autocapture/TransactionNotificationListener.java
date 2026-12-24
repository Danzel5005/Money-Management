package com.dompetjatah.app.autocapture;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import com.dompetjatah.app.MainActivity;
import com.dompetjatah.app.R;
import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import java.text.NumberFormat;
import java.util.Locale;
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
    private static final String CAPTURE_CHANNEL_ID = "auto-capture-transactions";
    private static final String SILENT_CAPTURE_CHANNEL_ID = "auto-capture-duplicates";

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
                PendingTransaction captured = process(
                        context, packageName, notificationId, tag, title, body, postedAt);
                if (captured != null) showCaptureNotification(context, captured);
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

        String contentHash = NotificationProcessor.dedupeKey(
                packageName, notificationId, tag, title, text);
        String rawText = AutoCapturePrefs.rawLoggingEnabled(context)
                ? TextRules.normalize(title) + " | " + TextRules.normalize(text)
                : null;

        return new AutoCaptureStore(db).insert(
                parsed, packageName, postedAt, contentHash, contentHash, rawText);
    }

    /**
     * An alert is a side effect of a newly inserted pending row only. Duplicate
     * notifications return null from insert(), leaving the capture queue unchanged.
     */
    private static void showCaptureNotification(Context context, PendingTransaction capture) {
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CAPTURE_CHANNEL_ID, "Transaksi auto-catat",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Transaksi baru yang menunggu konfirmasi Anda");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            manager.createNotificationChannel(channel);

            NotificationChannel silentChannel = new NotificationChannel(
                    SILENT_CAPTURE_CHANNEL_ID, "Kemungkinan transaksi ganda",
                    NotificationManager.IMPORTANCE_LOW);
            silentChannel.setDescription("Transaksi yang mungkin tercatat dari aplikasi lain");
            silentChannel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            silentChannel.setSound(null, null);
            silentChannel.enableVibration(false);
            manager.createNotificationChannel(silentChannel);
        }

        Intent openInbox = new Intent(Intent.ACTION_VIEW, Uri.parse("dompetjatah://inbox"));
        openInbox.setClass(context, MainActivity.class);
        openInbox.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int notificationId = capture.id.hashCode();
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, notificationId, openInbox,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String transactionType = ParsedTransaction.TYPE_INCOME.equals(capture.type)
                ? "Pemasukan" : "Pengeluaran";
        String amount = "Rp" + NumberFormat.getNumberInstance(new Locale("id", "ID"))
                .format(capture.amount);
        String merchant = capture.merchant == null || capture.merchant.trim().isEmpty()
                ? ParserRegistry.labelFor(capture.sourcePackage) : capture.merchant.trim();
        String body = merchant + " · " + ParserRegistry.labelFor(capture.sourcePackage)
                + ". Menunggu konfirmasi.";

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, capture.possibleDuplicate
                        ? SILENT_CAPTURE_CHANNEL_ID : CAPTURE_CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(transactionType + " · "
                        + (ParsedTransaction.TYPE_INCOME.equals(capture.type) ? "+" : "") + amount)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true);

        // A likely cross-source duplicate remains in the inbox but should not
        // produce a second audible alert for the same transaction.
        if (capture.possibleDuplicate) {
            builder.setDefaults(0);
            if (Build.VERSION.SDK_INT < 26) {
                builder.setPriority(Notification.PRIORITY_LOW);
            }
        }

        try {
            manager.notify(notificationId, builder.build());
        } catch (RuntimeException error) {
            // Permission may have been revoked between checking and posting.
            Log.w(TAG, "Capture notification could not be displayed");
        }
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
