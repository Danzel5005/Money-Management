package com.dompetjatah.app.autocapture;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Settings that the service reads without the WebView.
 *
 * SharedPreferences (not the web layer's localStorage) because these values must
 * be available to the notification listener while no activity exists.
 */
public final class AutoCapturePrefs {

    private static final String FILE = "auto_capture_prefs";
    private static final String KEY_RAW_LOGGING = "raw_logging";
    private static final String KEY_DEBUG_TEST = "debug_test_enabled";

    private AutoCapturePrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /**
     * Raw notification text storage. OFF by default: the text is the most
     * sensitive thing this feature touches.
     */
    public static boolean rawLoggingEnabled(Context context) {
        return prefs(context).getBoolean(KEY_RAW_LOGGING, false);
    }

    public static void setRawLoggingEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_RAW_LOGGING, enabled).apply();
    }

    /**
     * Debug-only parser test switch. Release builds always read false regardless
     * of what is stored, so a stale flag cannot leak the bypass.
     */
    public static boolean debugTestEnabled(Context context) {
        return BuildConfigGuard.isDebug() && prefs(context).getBoolean(KEY_DEBUG_TEST, false);
    }

    public static void setDebugTestEnabled(Context context, boolean enabled) {
        if (!BuildConfigGuard.isDebug()) return;
        prefs(context).edit().putBoolean(KEY_DEBUG_TEST, enabled).apply();
    }

    /** Single place that knows whether this is a debug build. */
    static final class BuildConfigGuard {
        private BuildConfigGuard() {
        }

        static boolean isDebug() {
            return com.dompetjatah.app.BuildConfig.DEBUG;
        }
    }
}
