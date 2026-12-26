package com.dompetjatah.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import com.dompetjatah.app.data.Profiles;
import com.dompetjatah.app.domain.BudgetKt;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DailyAlarmReceiver extends BroadcastReceiver {
    public static final String PREFERENCES = "dompet-jatah-notifications";
    private static final String CHANNEL_ID = "jatah-harian";
    private static final String DEFAULT_TIMES = "10:00,15:00,19:00,23:00";
    private static final int MAX_SLOTS = 24;

    @Override
    public void onReceive(Context received, Intent intent) {
        Context context = Profiles.ofIntent(received, intent);
        if (context == null) return;
        ensureChannel(context);
        SharedPreferences preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        NotificationContent content = buildContent(preferences);
        int id = intent.getIntExtra("notificationId", 10);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL_ID)
            : new Notification.Builder(context);
        Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launchIntent != null) launchIntent.putExtra(Profiles.EXTRA, Profiles.idOf(context));
        PendingIntent contentIntent = launchIntent == null ? null : PendingIntent.getActivity(
            context, id, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        builder.setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(Profiles.label(context, content.title))
            .setContentText(content.summary)
            .setStyle(new Notification.BigTextStyle().bigText(content.summary + "\n" + content.details))
            .setAutoCancel(true);
        if (contentIntent != null) builder.setContentIntent(contentIntent);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null && notificationsAllowed(context)) manager.notify(id, builder.build());
        scheduleNext(context);
    }

    public static boolean notificationsAllowed(Context context) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager == null || manager.areNotificationsEnabled();
    }

    // Status per dompet dihitung saat alarm berbunyi, memakai ATURAN STATUS yang sama dengan UI.
    // shortcut: pengeluaran hari ini memakai snapshot terakhir saat app dibuka (offline, tanpa proses latar),
    // perbarui bila nanti ada worker yang bisa membaca data saat app tertutup.
    public static NotificationContent buildContent(SharedPreferences preferences) {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        JSONArray wallets = new JSONArray();
        try {
            wallets = new JSONArray(preferences.getString("wallets", "[]"));
        } catch (Exception ignored) {
            // Snapshot lama/tidak terbaca: notifikasi tetap dikirim dengan data seadanya.
        }
        return content(wallets, today.equals(preferences.getString("dateKey", "")));
    }

    /** Judul santai menurut status terburuk, lalu angka gabungan, lalu angka tiap dompet. */
    static NotificationContent content(JSONArray wallets, boolean sameDay) {
        List<String> details = new ArrayList<>();
        long total = 0;
        boolean over = false;
        boolean empty = false;
        boolean near = false;
        for (int index = 0; index < wallets.length(); index++) {
            JSONObject wallet = wallets.optJSONObject(index);
            if (wallet == null) continue;
            String name = wallet.optString("name", Text.t("Dompet"));
            long balance = Math.round(wallet.optDouble("balance", 0));
            long allowance = Math.max(0, Math.round(wallet.optDouble("dailyAllowance", 0)));
            // Tambahan jatah dan pengeluaran hanya berlaku di hari snapshot dibuat.
            if (sameDay) allowance += Math.max(0, Math.round(wallet.optDouble("extra", 0)));
            long spentToday = sameDay ? Math.max(0, Math.round(wallet.optDouble("spentToday", 0))) : 0;
            long remaining = allowance - spentToday;
            total += remaining;
            // Saldo lebih kecil dari sisa jatah: tampilkan saldo dan tandai Habis (biru di UI).
            if (balance < remaining) {
                empty = true;
                details.add(name + " " + (balance < 0 ? "-" : "") + rupiah(balance) + Text.t(" (Habis)"));
            } else if (remaining < 0) {
                over = true;
                details.add(Text.t("{0} lewat {1}", name, rupiah(remaining)));
            } else {
                if (BudgetKt.getStatus(spentToday, allowance).equals(BudgetKt.STATUS_NEAR)) near = true;
                details.add(name + " " + rupiah(remaining));
            }
        }
        if (details.isEmpty()) return new NotificationContent(Text.t("Dompetmu masih kosong"), Text.t("Belum ada dompet"), "");
        String title = over ? Text.t("Dompetmu minta istirahat")
            : empty ? Text.t("Dompetmu lagi puasa")
            : near ? Text.t("Dompetmu mulai deg-degan")
            : Text.t("Dompetmu masih senyum");
        return new NotificationContent(
            title,
            total < 0 ? Text.t("Keluar jatah {0} hari ini", rupiah(total)) : Text.t("Sisa jatah {0}", rupiah(total)),
            String.join(" \u00B7 ", details)
        );
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, Text.t("Pengingat jatah harian"), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(Text.t("Status jatah harian dompet"));
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.createNotificationChannel(channel);
    }

    public static void notifyPermissionMissing(Context context) {
        if (notificationsAllowed(context)) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancelAll();
    }

    public static List<String> readTimes(Context context) {
        String raw = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString("times", DEFAULT_TIMES);
        List<String> times = new ArrayList<>();
        for (String part : raw.split(",")) {
            String time = part.trim();
            if (time.matches("([01][0-9]|2[0-3]):[0-5][0-9]") && !times.contains(time)) times.add(time);
        }
        if (times.isEmpty()) Collections.addAll(times, DEFAULT_TIMES.split(","));
        Collections.sort(times);
        return times.subList(0, Math.min(times.size(), MAX_SLOTS));
    }

    public static void scheduleNext(Context context) {
        if (!context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean("enabled", false)) return;
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        cancel(context);
        List<String> times = readTimes(context);
        for (int index = 0; index < times.size(); index++) {
            String[] parts = times.get(index).split(":");
            Calendar next = Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            next.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
            next.set(Calendar.SECOND, 0);
            next.set(Calendar.MILLISECOND, 0);
            if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR, 1);

            Intent alarmIntent = new Intent(context, DailyAlarmReceiver.class);
            alarmIntent.setAction(context.getPackageName() + ".DAILY_NOTIFICATION_" + index);
            alarmIntent.putExtra("notificationId", Profiles.slot(context, 10 + index));
            alarmIntent.putExtra(Profiles.EXTRA, Profiles.idOf(context));
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, Profiles.slot(context, index), alarmIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pendingIntent);
            } else {
                try {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pendingIntent);
                } catch (SecurityException exception) {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pendingIntent);
                }
            }
        }
    }

    public static void cancel(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        for (int index = 0; index < MAX_SLOTS; index++) {
            Intent alarmIntent = new Intent(context, DailyAlarmReceiver.class);
            alarmIntent.setAction(context.getPackageName() + ".DAILY_NOTIFICATION_" + index);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, Profiles.slot(context, index), alarmIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            manager.cancel(pendingIntent);
        }
    }

    private static String rupiah(long amount) {
        return "Rp" + NumberFormat.getNumberInstance(new Locale("id", "ID")).format(Math.abs(amount));
    }

    static class NotificationContent {
        final String title;
        final String summary;
        final String details;

        NotificationContent(String title, String summary, String details) {
            this.title = title;
            this.summary = summary;
            this.details = details;
        }
    }
}
