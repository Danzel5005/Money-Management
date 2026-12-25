package com.dompetjatah.app.native

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.dompetjatah.app.DailyAlarmReceiver

/**
 * Daily reminders: permission state plus the snapshot the alarm reads.
 *
 * The scheduling, the channel and the wording of the notification stay in
 * `DailyAlarmReceiver` — the class the Capacitor build used — so alarms already
 * pending on the device keep working after the update.
 */
object Reminders {

    data class Permission(
        val notificationsAllowed: Boolean,
        val exactAlarmAllowed: Boolean,
    )

    fun hasPostNotifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    fun areNotificationsEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return manager != null && manager.areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        return manager != null && manager.canScheduleExactAlarms()
    }

    fun permission(context: Context): Permission = Permission(
        notificationsAllowed = hasPostNotifications(context) && areNotificationsEnabled(context),
        exactAlarmAllowed = canScheduleExactAlarms(context),
    )

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < 31 || canScheduleExactAlarms(context)) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** Writes the snapshot the alarm formats at ring time, then re-arms the schedule. */
    fun updateSnapshot(
        context: Context,
        wallets: List<com.dompetjatah.app.domain.NotificationWalletSnapshot>,
        dateKey: String,
        times: List<String>,
        enabled: Boolean,
    ) {
        val array = org.json.JSONArray()
        for (wallet in wallets) {
            array.put(
                org.json.JSONObject()
                    .put("name", wallet.name)
                    .put("balance", wallet.balance)
                    .put("spentToday", wallet.spentToday)
                    .put("dailyAllowance", wallet.dailyAllowance)
                    .put("extra", wallet.extra),
            )
        }
        val safeTimes = times.filter { it.matches(Regex("([01][0-9]|2[0-3]):[0-5][0-9]")) }.distinct().sorted()
        context.getSharedPreferences(DailyAlarmReceiver.PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString("wallets", array.toString())
            .putString("times", if (safeTimes.isEmpty()) "10:00,15:00,19:00,23:00" else safeTimes.joinToString(","))
            .putString("dateKey", dateKey)
            .putBoolean("enabled", enabled)
            .apply()
        DailyAlarmReceiver.ensureChannel(context)
        DailyAlarmReceiver.notifyPermissionMissing(context)
        if (enabled) DailyAlarmReceiver.scheduleNext(context) else DailyAlarmReceiver.cancel(context)
    }
}
