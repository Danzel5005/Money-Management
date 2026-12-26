package com.dompetjatah.app.autocapture;

import com.dompetjatah.app.Text;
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
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import androidx.core.app.NotificationManagerCompat;

import com.dompetjatah.app.MainActivity;
import com.dompetjatah.app.R;
import com.dompetjatah.app.autocapture.parsers.GmailLivinParser;
import com.dompetjatah.app.autocapture.parsers.ParserRegistry;
import com.dompetjatah.app.data.Profiles;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    /** Fixed id, so a later summary replaces the previous one. */
    private static final int CATCH_UP_NOTIFICATION_ID = "auto-capture-catch-up".hashCode();
    private static final long CATCH_UP_WINDOW_MS = 24 * 60 * 60 * 1000L;

    /** True only between onListenerConnected() and the loss of that connection. */
    private static volatile boolean connected = false;
    private static volatile long lastRebindAt = ListenerHealth.NEVER;

    /** The access the user granted and the live connection are separate facts. */
    public static ListenerHealth.Status status(Context context) {
        return ListenerHealth.status(hasAccess(context), connected);
    }

    private static boolean hasAccess(Context context) {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.getPackageName());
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
                for (Context profile : Profiles.allContexts(context)) {
                    new AutoCaptureStore(new AutoCaptureDb(profile)).purgeRawTextOlderThan(cutoff);
                }
            } catch (RuntimeException error) {
                Log.w(TAG, "Raw text purge skipped", error);
            }
            catchUp(Profiles.activeContext(context));
        });
    }

    /**
     * Reads what arrived while the listener was not connected. Only notifications
     * still in the shade can be recovered; dedupe drops the ones already recorded.
     */
    private void catchUp(Context context) {
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (RuntimeException error) {
            // The connection can drop again before this runs.
            Log.w(TAG, "Active notifications unavailable");
            return;
        }
        if (active == null) return;

        long cutoff = ListenerHealth.catchUpCutoff(System.currentTimeMillis(),
                CATCH_UP_WINDOW_MS, AutoCapturePrefs.pendingClearedAt(context));
        List<StatusBarNotification> recent = new ArrayList<>();
        for (StatusBarNotification sbn : active) {
            if (sbn != null && sbn.getPostTime() > cutoff) recent.add(sbn);
        }
        recent.sort(Comparator.comparingLong(StatusBarNotification::getPostTime));

        List<PendingTransaction> captured = new ArrayList<>();
        for (StatusBarNotification sbn : recent) {
            PendingTransaction row = capture(context, sbn, true);
            if (row != null) captured.add(row);
        }
        if (captured.size() == 1) {
            showCaptureNotification(context, captured.get(0));
        } else if (captured.size() > 1) {
            showCatchUpSummary(context, captured.size());
        }
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        connected = false;
        requestRebindIfNeeded(getApplicationContext());
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !ParserRegistry.isSupported(sbn.getPackageName())) return;
        final Context context = getApplicationContext();
        worker.execute(() -> {
            // A transaction goes to the profile that is open when it arrives.
            Context profile = Profiles.activeContext(context);
            PendingTransaction captured = capture(profile, sbn, false);
            if (captured != null) showCaptureNotification(profile, captured);
        });
    }

    /** Shared by live notifications and catch-up. Returns the new row, or null. */
    private static PendingTransaction capture(Context context, StatusBarNotification sbn,
                                              boolean catchUp) {
        String packageName = sbn.getPackageName();
        long postedAt = postedAt(sbn);
        boolean watched = false;
        try {
            // Before anything of the content is read: unwatched apps stay unread.
            AutoCaptureDb db = new AutoCaptureDb(context);
            if (!NotificationProcessor.isEligible(packageName, db.isMonitoring(packageName))) {
                return null;
            }
            // Read before in another profile: after switching it must not come in twice.
            if (loggedElsewhere(context, packageName, postedAt)) return null;
            watched = true;

            Notification notification = sbn.getNotification();
            if (notification == null) return null;
            // Ongoing notifications are progress/status, not completed transactions.
            if ((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0) return null;
            if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null;

            Bundle extras = notification.extras;
            if (extras == null) return null;
            String plainTitle = string(extras, Notification.EXTRA_TITLE);
            String bigText = string(extras, Notification.EXTRA_BIG_TEXT);
            String plainText = string(extras, Notification.EXTRA_TEXT);
            String title = NotificationText.title(
                    plainTitle, string(extras, Notification.EXTRA_TITLE_BIG));
            String text = NotificationText.body(bigText, plainText, lines(extras));

            // Database v2 read only these two fields; its rows are recognised by them.
            String legacyHash = Dedupe.contentHash(packageName, sbn.getId(), sbn.getTag(),
                    plainTitle, bigText.isEmpty() ? plainText : bigText);
            return process(context, packageName, sbn.getId(), sbn.getTag(),
                    title, text, postedAt, legacyHash, catchUp);
        } catch (RuntimeException error) {
            // Never log notification content here: it may contain balances.
            Log.w(TAG, "Notification processing failed for " + packageName);
            if (watched) note(context, packageName, postedAt, CaptureReason.ERROR);
            return null;
        }
    }

    /**
     * Gmail posts an e-mail again whenever another one arrives; only the e-mail's own
     * time stays the same, and that is what keeps it from being captured twice.
     */
    private static long postedAt(StatusBarNotification sbn) {
        long when = sbn.getNotification() == null ? 0 : sbn.getNotification().when;
        return GmailLivinParser.PACKAGE.equals(sbn.getPackageName()) && when > 0 ? when : sbn.getPostTime();
    }

    private static boolean loggedElsewhere(Context context, String packageName, long postedAt) {
        for (Context other : Profiles.allContexts(context)) {
            if (Profiles.idOf(other) == Profiles.idOf(context)) continue;
            if (new AutoCaptureStore(new AutoCaptureDb(other)).isLogged(packageName, postedAt)) return true;
        }
        return false;
    }

    /** Best effort: a failing log must not cost the user a capture or its alert. */
    private static void note(Context context, String packageName, long postedAt,
                             CaptureReason reason) {
        try {
            new AutoCaptureStore(new AutoCaptureDb(context)).log(packageName, postedAt, reason);
        } catch (RuntimeException error) {
            Log.w(TAG, "Capture log unavailable");
        }
    }

    /**
     * The pipeline. Package-independent so the debug test entry point can reuse it
     * with an explicit package name.
     */
    static PendingTransaction process(Context context, String packageName, int notificationId,
                                      String tag, String title, String text, long postedAt,
                                      String legacyHash, boolean catchUp) {
        AutoCaptureDb db = new AutoCaptureDb(context);
        if (!NotificationProcessor.isEligible(packageName, db.isMonitoring(packageName))) {
            return null;
        }

        AutoCaptureStore store = new AutoCaptureStore(db);
        // Read before; its reason is already in the log and would only repeat.
        boolean noted = catchUp && store.isLogged(packageName, postedAt);

        ParseResult result = ParserRegistry.parse(packageName, title, text);
        if (result.transaction == null) {
            if (!noted && result.reason != CaptureReason.UNRELATED) note(context, packageName, postedAt, result.reason);
            return null;
        }

        String contentHash = Dedupe.contentHash(
                packageName, notificationId, tag, title, text);
        String rawText = AutoCapturePrefs.rawLoggingEnabled(context)
                ? TextRules.normalize(title) + " | " + TextRules.normalize(text)
                : null;

        PendingTransaction stored = store.insert(result.transaction, packageName, postedAt,
                contentHash, legacyHash, rawText);
        if (!noted) {
            note(context, packageName, postedAt,
                    stored == null ? CaptureReason.DUPLICATE : CaptureReason.CAPTURED);
        }
        return stored;
    }

    /**
     * An alert is a side effect of a newly inserted pending row only. Duplicate
     * notifications return null from insert(), leaving the capture queue unchanged.
     */
    private static void showCaptureNotification(Context context, PendingTransaction capture) {
        String transactionType = ParsedTransaction.TYPE_INCOME.equals(capture.type)
                ? Text.t("Pemasukan") : Text.t("Pengeluaran");
        String amount = capture.amount == 0 ? Text.t("nominal belum ada")
                : (ParsedTransaction.TYPE_INCOME.equals(capture.type) ? "+" : "") + "Rp"
                + NumberFormat.getNumberInstance(new Locale("id", "ID")).format(capture.amount);
        String merchant = capture.merchant == null || capture.merchant.trim().isEmpty()
                ? ParserRegistry.labelFor(capture.sourcePackage) : capture.merchant.trim();
        notifyInbox(context, capture.id.hashCode(),
                transactionType + " · " + amount,
                merchant + " · " + ParserRegistry.labelFor(capture.sourcePackage)
                        + Text.t(". Menunggu konfirmasi."),
                capture.possibleDuplicate);
    }

    /** One alert for everything catch-up found, instead of one per transaction. */
    private static void showCatchUpSummary(Context context, int count) {
        notifyInbox(context, Profiles.slot(context, CATCH_UP_NOTIFICATION_ID),
                count + Text.t(" transaksi baru"),
                Text.t("Tercatat dari notifikasi yang belum sempat dibaca. Menunggu konfirmasi."),
                false);
    }

    private static void notifyInbox(Context context, int notificationId, String title,
                                    String body, boolean silent) {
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
                    CAPTURE_CHANNEL_ID, Text.t("Transaksi auto-catat"),
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(Text.t("Transaksi baru yang menunggu konfirmasimu"));
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            manager.createNotificationChannel(channel);

            NotificationChannel silentChannel = new NotificationChannel(
                    SILENT_CAPTURE_CHANNEL_ID, Text.t("Kemungkinan transaksi ganda"),
                    NotificationManager.IMPORTANCE_LOW);
            silentChannel.setDescription(Text.t("Transaksi yang mungkin tercatat dari aplikasi lain"));
            silentChannel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            silentChannel.setSound(null, null);
            silentChannel.enableVibration(false);
            manager.createNotificationChannel(silentChannel);
        }

        Intent openInbox = new Intent(Intent.ACTION_VIEW, Uri.parse("dompetjatah://inbox"));
        openInbox.setClass(context, MainActivity.class);
        openInbox.putExtra(Profiles.EXTRA, Profiles.idOf(context));
        openInbox.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, notificationId, openInbox,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, silent
                        ? SILENT_CAPTURE_CHANNEL_ID : CAPTURE_CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(Profiles.label(context, title))
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true);

        // A likely cross-source duplicate remains in the inbox but should not
        // produce a second audible alert for the same transaction.
        if (silent) {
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
        return process(context, packageName, notificationId, "adb-test", title, text, postedAt,
                Dedupe.contentHash(packageName, notificationId, "adb-test", title, text), false);
    }

    /**
     * Asks Android to bind the listener again when access is granted but the
     * connection is gone. This is only a recovery attempt: the connection counts as
     * restored when onListenerConnected() runs, never because this was called.
     */
    public static void requestRebindIfNeeded(Context context) {
        long now = SystemClock.elapsedRealtime();
        if (!ListenerHealth.shouldRebind(status(context), now, lastRebindAt)) return;
        lastRebindAt = now;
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

    /** The rows of an InboxStyle notification, newest first when the app follows the guideline. */
    private static List<String> lines(Bundle extras) {
        List<String> lines = new ArrayList<>();
        CharSequence[] values = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (values == null) return lines;
        for (CharSequence value : values) {
            if (value != null) lines.add(value.toString());
        }
        return lines;
    }

    @Override
    public void onDestroy() {
        connected = false;
        worker.shutdown();
        super.onDestroy();
    }
}
