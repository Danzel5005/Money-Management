package com.dompetjatah.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@CapacitorPlugin(
    name = "DailyNotifications",
    permissions = @Permission(strings = { Manifest.permission.POST_NOTIFICATIONS }, alias = "notifications")
)
public class DailyNotificationsPlugin extends Plugin {
    private static final String DEFAULT_TIMES = "10:00,15:00,19:00,23:00";

    @PluginMethod
    public void requestPermissions(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && !hasPermission("notifications")) {
            requestPermissionForAlias("notifications", call, "notificationPermissionCallback");
            return;
        }
        openExactAlarmSettings();
        call.resolve(permissionResult());
    }

    @PermissionCallback
    private void notificationPermissionCallback(PluginCall call) {
        openExactAlarmSettings();
        call.resolve(permissionResult());
    }

    // Status izin sebenarnya; dipanggil setiap Atur dibuka dan saat app kembali aktif.
    @PluginMethod
    public void getStatus(PluginCall call) {
        JSObject result = permissionResult();
        result.put("notificationsEnabled", areNotificationsEnabled());
        call.resolve(result);
    }

    @PluginMethod
    public void openSettings(PluginCall call) {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(intent);
        call.resolve();
    }

    @PluginMethod
    public void updateSnapshot(PluginCall call) {
        StringBuilder schedule = new StringBuilder();
        for (String time : sanitizeTimes(call.getArray("times"))) {
            if (schedule.length() > 0) schedule.append(',');
            schedule.append(time);
        }
        JSONArray wallets = new JSONArray();
        JSArray raw = call.getArray("wallets");
        if (raw != null) {
            for (int index = 0; index < raw.length(); index++) {
                try {
                    JSONObject wallet = raw.getJSONObject(index);
                    if (wallet != null) wallets.put(wallet);
                } catch (JSONException ignored) {
                    // Lewati entri yang tidak valid agar jadwal tetap dapat disimpan.
                }
            }
        }
        boolean enabled = call.getBoolean("enabled", true);
        getContext().getSharedPreferences(DailyAlarmReceiver.PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString("wallets", wallets.toString())
            .putString("times", schedule.length() > 0 ? schedule.toString() : DEFAULT_TIMES)
            .putString("dateKey", call.getString("dateKey", ""))
            .putBoolean("enabled", enabled)
            .apply();
        DailyAlarmReceiver.ensureChannel(getContext());
        DailyAlarmReceiver.notifyPermissionMissing(getContext());
        if (enabled) DailyAlarmReceiver.scheduleNext(getContext());
        else DailyAlarmReceiver.cancel(getContext());
        call.resolve();
    }

    private List<String> sanitizeTimes(JSArray array) {
        List<String> slots = new ArrayList<>();
        if (array == null) return slots;
        for (int index = 0; index < array.length(); index++) {
            String time = array.optString(index, "");
            if (time.matches("([01][0-9]|2[0-3]):[0-5][0-9]") && !slots.contains(time)) slots.add(time);
        }
        Collections.sort(slots);
        return slots;
    }

    private boolean areNotificationsEnabled() {
        NotificationManager manager = (NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        return manager != null && manager.areNotificationsEnabled();
    }

    private JSObject permissionResult() {
        JSObject result = new JSObject();
        result.put("notificationsAllowed", (Build.VERSION.SDK_INT < 33 || hasPermission("notifications")) && areNotificationsEnabled());
        result.put("exactAlarmAllowed", canScheduleExactAlarms());
        return result;
    }

    private boolean canScheduleExactAlarms() {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager alarmManager = (AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
        return alarmManager != null && alarmManager.canScheduleExactAlarms();
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < 31 || canScheduleExactAlarms()) return;
        Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        intent.setData(Uri.parse("package:" + getContext().getPackageName()));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(intent);
    }
}
