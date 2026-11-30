package com.dompetjatah.app.autocapture;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.core.app.NotificationManagerCompat;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.List;

/**
 * Bridge between the web inbox and the native pending store.
 *
 * The web layer only ever sends commands and reads results; it does not keep an
 * independent copy of pending captures.
 */
@CapacitorPlugin(name = "AutoCapture")
public class AutoCapturePlugin extends Plugin {

    private AutoCaptureStore store() {
        return new AutoCaptureStore(new AutoCaptureDb(getContext()));
    }

    /** JSObject has no Map constructor; copy entries so nested maps stay objects. */
    private static JSObject toJsObject(java.util.Map<String, Object> values) {
        JSObject object = new JSObject();
        for (java.util.Map.Entry<String, Object> entry : values.entrySet()) {
            object.put(entry.getKey(), entry.getValue());
        }
        return object;
    }

    // ------------------------------------------------------------------
    // Permission
    // ------------------------------------------------------------------

    @PluginMethod
    public void getPermissionStatus(PluginCall call) {
        JSObject result = new JSObject();
        result.put("granted", isNotificationAccessGranted());
        result.put("serviceConnected", TransactionNotificationListener.isConnected());
        result.put("rawLoggingEnabled", AutoCapturePrefs.rawLoggingEnabled(getContext()));
        call.resolve(result);
    }

    /**
     * Notification Access is a special system permission. It can only be granted
     * by the user in system settings; there is no runtime request dialog.
     */
    @PluginMethod
    public void openNotificationAccessSettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (RuntimeException error) {
            // Some OEM builds lack the activity; fall back to app settings.
            try {
                Intent fallback = new Intent(Settings.ACTION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(fallback);
                call.resolve();
            } catch (RuntimeException secondError) {
                call.reject("Pengaturan akses notifikasi tidak dapat dibuka.", secondError);
            }
        }
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getContext().getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (RuntimeException error) {
            call.reject("Pengaturan aplikasi tidak dapat dibuka.", error);
        }
    }

    @PluginMethod
    public void openBatterySettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (RuntimeException error) {
            call.reject("Pengaturan baterai tidak dapat dibuka.", error);
        }
    }

    private boolean isNotificationAccessGranted() {
        Context context = getContext();
        if (TransactionNotificationListener.isConnected()) return true;
        String flat = Settings.Secure.getString(context.getContentResolver(),
                "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        ComponentName expected = new ComponentName(context,
                TransactionNotificationListener.class);
        String flattened = expected.flattenToString();
        for (String entry : flat.split(":")) {
            if (entry.equalsIgnoreCase(flattened)) return true;
        }
        // Also accept the shorthand without the full class path.
        return flat.contains(context.getPackageName() + "/" );
    }

    /** Exposed so the UI can show the standard Android notification permission too. */
    @PluginMethod
    public void getNotificationPermission(PluginCall call) {
        JSObject result = new JSObject();
        result.put("granted", NotificationManagerCompat.from(getContext()).areNotificationsEnabled());
        call.resolve(result);
    }

    // ------------------------------------------------------------------
    // Monitored apps
    // ------------------------------------------------------------------

    @PluginMethod
    public void getMonitoredApps(PluginCall call) {
        JSArray apps = new JSArray();
        for (AutoCaptureDb.MonitoredApp app : store().helper().monitoredApps()) {
            JSObject item = new JSObject();
            item.put("packageName", app.packageName);
            item.put("label", app.label);
            item.put("enabled", app.enabled);
            apps.put(item);
        }
        JSObject result = new JSObject();
        result.put("apps", apps);
        call.resolve(result);
    }

    @PluginMethod
    public void setMonitoredApp(PluginCall call) {
        String packageName = call.getString("packageName");
        Boolean enabled = call.getBoolean("enabled");
        if (packageName == null || enabled == null) {
            call.reject("packageName dan enabled wajib diisi.");
            return;
        }
        if (!ParserRegistry.isSupported(packageName)) {
            call.reject("Aplikasi tidak didukung.");
            return;
        }
        store().helper().setMonitoredApp(packageName, enabled);
        call.resolve();
    }

    // ------------------------------------------------------------------
    // Pending transactions
    // ------------------------------------------------------------------

    @PluginMethod
    public void getPendingTransactions(PluginCall call) {
        JSArray rows = new JSArray();
        List<PendingTransaction> pending = store().pending();
        for (PendingTransaction row : pending) rows.put(toJsObject(row.toMap()));
        JSObject result = new JSObject();
        result.put("transactions", rows);
        result.put("count", pending.size());
        call.resolve(result);
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    /**
     * Claims a pending row. The row is returned once, so the web layer can only
     * create the final transaction on the first successful call. A repeat call
     * resolves with accepted=false and creates nothing.
     */
    @PluginMethod
    public void acceptTransaction(PluginCall call) {
        String id = call.getString("id");
        if (id == null || id.isEmpty()) {
            call.reject("id wajib diisi.");
            return;
        }
        AutoCaptureStore store = store();
        PendingTransaction claimed = store.claimForAccept(id);
        JSObject result = new JSObject();
        if (claimed == null) {
            result.put("accepted", false);
            result.put("reason", "already-handled");
            call.resolve(result);
            return;
        }
        result.put("accepted", true);
        result.put("transaction", toJsObject(claimed.toMap()));
        call.resolve(result);
    }

    /**
     * Called by the web layer when it could not persist the final transaction, so
     * the capture is not lost. Restores the row to pending.
     */
    @PluginMethod
    public void revertAccept(PluginCall call) {
        String id = call.getString("id");
        if (id == null || id.isEmpty()) {
            call.reject("id wajib diisi.");
            return;
        }
        store().revertAccept(id);
        call.resolve();
    }

    @PluginMethod
    public void ignoreTransaction(PluginCall call) {
        String id = call.getString("id");
        if (id == null || id.isEmpty()) {
            call.reject("id wajib diisi.");
            return;
        }
        boolean changed = store().ignore(id);
        JSObject result = new JSObject();
        result.put("ignored", changed);
        call.resolve(result);
    }

    /** Undo for ignore and for a just-accepted row. */
    @PluginMethod
    public void restoreTransaction(PluginCall call) {
        String id = call.getString("id");
        if (id == null || id.isEmpty()) {
            call.reject("id wajib diisi.");
            return;
        }
        JSObject result = new JSObject();
        result.put("restored", store().restore(id));
        call.resolve(result);
    }

    @PluginMethod
    public void updateTransaction(PluginCall call) {
        String id = call.getString("id");
        if (id == null || id.isEmpty()) {
            call.reject("id wajib diisi.");
            return;
        }
        Double amount = call.getDouble("amount");
        JSObject result = new JSObject();
        result.put("updated", store().updatePending(
                id,
                amount == null ? null : Math.round(amount),
                call.getString("type"),
                call.getString("merchant"),
                call.getString("category"),
                call.getLong("postedAt")));
        call.resolve(result);
    }

    @PluginMethod
    public void deleteAllPendingTransactions(PluginCall call) {
        JSObject result = new JSObject();
        result.put("deleted", store().deleteAllPending());
        call.resolve(result);
    }

    @PluginMethod
    public void deleteIgnoredTransactions(PluginCall call) {
        JSObject result = new JSObject();
        result.put("deleted", store().deleteIgnored());
        call.resolve(result);
    }

    @PluginMethod
    public void setRawLogging(PluginCall call) {
        Boolean enabled = call.getBoolean("enabled");
        if (enabled == null) {
            call.reject("enabled wajib diisi.");
            return;
        }
        AutoCapturePrefs.setRawLoggingEnabled(getContext(), enabled);
        if (!enabled) store().purgeRawTextOlderThan(Long.MAX_VALUE);
        call.resolve();
    }

    /** Records the merchant->category choice the user confirmed. */
    @PluginMethod
    public void learnMerchantRule(PluginCall call) {
        String merchant = call.getString("merchant");
        String category = call.getString("category");
        if (merchant == null || category == null) {
            call.reject("merchant dan category wajib diisi.");
            return;
        }
        store().helper().learnMerchant(AutoCaptureStore.normalizeMerchant(merchant), category);
        call.resolve();
    }

    // ------------------------------------------------------------------
    // Debug-only parser test
    // ------------------------------------------------------------------

    /**
     * Parses arbitrary text with a chosen package parser.
     *
     * Debug builds only. In release this rejects, so the bypass cannot be invoked
     * from a shipped app.
     */
    @PluginMethod
    public void runParserTest(PluginCall call) {
        if (!com.dompetjatah.app.BuildConfig.DEBUG) {
            call.reject("Hanya tersedia di build debug.");
            return;
        }
        String packageName = call.getString("packageName");
        String title = call.getString("title", "");
        String text = call.getString("text", "");
        if (packageName == null) {
            call.reject("packageName wajib diisi.");
            return;
        }
        if (!ParserRegistry.isSupported(packageName)) {
            call.reject("Aplikasi tidak didukung.");
            return;
        }
        JSObject result = new JSObject();
        TextRules.Exclusion exclusion = TextRules.exclusion(title, text);
        result.put("exclusion", exclusion.name());
        ParsedTransaction parsed = exclusion == TextRules.Exclusion.NONE
                ? NotificationProcessor.parse(packageName, title, text)
                : null;
        result.put("matched", parsed != null);
        if (parsed != null) result.put("transaction", toJsObject(parsed.toMap()));
        call.resolve(result);
    }

    /**
     * Debug-only injection so the full pipeline can be exercised over ADB. The
     * system notification shell cannot spoof a provider package, so the pipeline
     * is invoked directly with an explicit package name.
     */
    @PluginMethod
    public void injectTestNotification(PluginCall call) {
        if (!com.dompetjatah.app.BuildConfig.DEBUG) {
            call.reject("Hanya tersedia di build debug.");
            return;
        }
        String packageName = call.getString("packageName");
        String title = call.getString("title", "");
        String text = call.getString("text", "");
        if (packageName == null) {
            call.reject("packageName wajib diisi.");
            return;
        }
        PendingTransaction stored = TransactionNotificationListener.injectForTest(
                getContext(), packageName,
                Math.abs((title + text).hashCode()),
                title, text, System.currentTimeMillis());
        JSObject result = new JSObject();
        result.put("stored", stored != null);
        if (stored != null) result.put("transaction", toJsObject(stored.toMap()));
        call.resolve(result);
    }

    @PluginMethod
    public void setDebugTestEnabled(PluginCall call) {
        if (!com.dompetjatah.app.BuildConfig.DEBUG) {
            call.reject("Hanya tersedia di build debug.");
            return;
        }
        Boolean enabled = call.getBoolean("enabled");
        AutoCapturePrefs.setDebugTestEnabled(getContext(), enabled != null && enabled);
        call.resolve();
    }

    // ------------------------------------------------------------------
    // Change notification
    // ------------------------------------------------------------------

    /**
     * Tells the web layer that pending data changed. The service calls this
     * indirectly by the UI refreshing on resume; this method exists so the web
     * layer can register a listener without polling.
     */
    @PluginMethod
    public void addListener(PluginCall call) {
        call.resolve();
    }
}
