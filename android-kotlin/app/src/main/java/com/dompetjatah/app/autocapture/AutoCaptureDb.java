package com.dompetjatah.app.autocapture;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.dompetjatah.app.autocapture.parsers.ParserRegistry;

import java.util.ArrayList;
import java.util.List;

/**
 * The pending-capture store.
 *
 * This database holds ONLY unconfirmed proposals. It is never the source of
 * truth for financial records: final transactions stay in the web layer, and are
 * created there through the existing validated path when the user accepts.
 */
public class AutoCaptureDb extends SQLiteOpenHelper {

    public static final String DB_NAME = "auto_capture.db";
    public static final int DB_VERSION = 4;

    public static final String TABLE_PENDING = "pending_transactions";
    public static final String TABLE_MERCHANT = "merchant_rules";
    public static final String TABLE_APPS = "monitored_apps";
    public static final String TABLE_LOG = "capture_log";

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_IGNORED = "ignored";

    public AutoCaptureDb(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createPending(db);
        createCaptureLog(db);

        db.execSQL("CREATE TABLE " + TABLE_MERCHANT + " ("
                + "merchant_normalized TEXT PRIMARY KEY,"
                + "category TEXT NOT NULL,"
                + "confirm_count INTEGER NOT NULL DEFAULT 1,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "last_used_at INTEGER NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE " + TABLE_APPS + " ("
                + "package_name TEXT PRIMARY KEY,"
                + "label TEXT NOT NULL,"
                + "enabled INTEGER NOT NULL DEFAULT 0,"
                + "updated_at INTEGER NOT NULL"
                + ")");

        seedMonitoredApps(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // One step per version, never a destructive drop of pending rows.
        if (oldVersion < 2) {
            // v2 adds myBCA. Seeding is CONFLICT_IGNORE, so existing rows and the
            // user's enabled choices are untouched; only missing providers are added.
            seedMonitoredApps(db);
        }
        if (oldVersion < 3) {
            // The service and the UI open their own helper, and SQLiteOpenHelper reads
            // the version before it takes the lock. Both can therefore run this step,
            // so every statement must be safe to repeat.
            if (!hasColumn(db, TABLE_PENDING, "content_hash")) {
                db.execSQL("ALTER TABLE " + TABLE_PENDING + " ADD COLUMN content_hash TEXT");
            }
            db.execSQL("UPDATE " + TABLE_PENDING
                    + " SET content_hash = dedupe_key WHERE content_hash IS NULL");
            createContentHashIndex(db);
            createCaptureLog(db);
        }
        if (oldVersion < 4) {
            // v4 allows amount 0, "not in the notification". SQLite cannot change a CHECK, so
            // the table is copied; doing that twice is harmless. Also adds Livin' through Gmail.
            String old = TABLE_PENDING + "_v3";
            db.execSQL("ALTER TABLE " + TABLE_PENDING + " RENAME TO " + old);
            db.execSQL("DROP INDEX IF EXISTS idx_pending_status");
            db.execSQL("DROP INDEX IF EXISTS idx_pending_dupe_window");
            db.execSQL("DROP INDEX IF EXISTS idx_pending_content");
            createPending(db);
            db.execSQL("INSERT INTO " + TABLE_PENDING + " (" + PENDING_COLUMNS + ") SELECT "
                    + PENDING_COLUMNS + " FROM " + old);
            db.execSQL("DROP TABLE " + old);
            seedMonitoredApps(db);
        }
    }

    private static final String PENDING_COLUMNS = "id,source_package,amount,type,merchant,"
            + "suggested_category,posted_at,status,dedupe_key,content_hash,confidence,parser_name,"
            + "parser_version,possible_duplicate,duplicate_group_id,created_at,updated_at,"
            + "confirmed_at,raw_text";

    /** An amount of 0 means the notification did not show it; the user has to fill it in. */
    private static void createPending(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_PENDING + " ("
                + "id TEXT PRIMARY KEY,"
                + "source_package TEXT NOT NULL,"
                + "amount INTEGER NOT NULL CHECK (amount >= 0),"
                + "type TEXT NOT NULL CHECK (type IN ('income','expense')),"
                + "merchant TEXT,"
                + "suggested_category TEXT,"
                + "posted_at INTEGER NOT NULL,"
                + "status TEXT NOT NULL DEFAULT 'pending'"
                + " CHECK (status IN ('pending','accepted','ignored')),"
                + "dedupe_key TEXT NOT NULL UNIQUE,"
                + "content_hash TEXT,"
                + "confidence INTEGER NOT NULL DEFAULT 0,"
                + "parser_name TEXT,"
                + "parser_version INTEGER NOT NULL DEFAULT 0,"
                + "possible_duplicate INTEGER NOT NULL DEFAULT 0,"
                + "duplicate_group_id TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "confirmed_at INTEGER,"
                + "raw_text TEXT"
                + ")");
        db.execSQL("CREATE INDEX idx_pending_status ON " + TABLE_PENDING
                + "(status, posted_at DESC)");
        db.execSQL("CREATE INDEX idx_pending_dupe_window ON " + TABLE_PENDING
                + "(status, amount, type, posted_at)");
        createContentHashIndex(db);
    }

    private static void createContentHashIndex(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_content ON " + TABLE_PENDING
                + "(content_hash, posted_at)");
    }

    /** Why each watched notification was kept or skipped. Never holds its content. */
    private static void createCaptureLog(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_LOG + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "posted_at INTEGER NOT NULL,"
                + "source_package TEXT NOT NULL,"
                + "result TEXT NOT NULL,"
                + "reason TEXT NOT NULL"
                + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_log_posted ON " + TABLE_LOG
                + "(posted_at DESC)");
    }

    private static boolean hasColumn(SQLiteDatabase db, String table, String column) {
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int name = cursor.getColumnIndexOrThrow("name");
            while (cursor.moveToNext()) {
                if (column.equals(cursor.getString(name))) return true;
            }
        }
        return false;
    }

    /**
     * Inserts the verified providers once, disabled by default. The user opts in
     * per application; nothing is monitored until they do.
     */
    private void seedMonitoredApps(SQLiteDatabase db) {
        long now = System.currentTimeMillis();
        for (ParserRegistry.Provider provider : ParserRegistry.providers()) {
            ContentValues values = new ContentValues();
            values.put("package_name", provider.packageName);
            values.put("label", provider.label);
            values.put("enabled", 0);
            values.put("updated_at", now);
            db.insertWithOnConflict(TABLE_APPS, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    // Monitored apps

    /** A monitored-app row as sent to the UI. */
    public static final class MonitoredApp {
        public final String packageName;
        public final String label;
        public final boolean enabled;

        MonitoredApp(String packageName, String label, boolean enabled) {
            this.packageName = packageName;
            this.label = label;
            this.enabled = enabled;
        }
    }

    public List<MonitoredApp> monitoredApps() {
        List<MonitoredApp> apps = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_APPS, new String[]{"package_name", "label", "enabled"},
                null, null, null, null, "label COLLATE NOCASE")) {
            while (cursor.moveToNext()) {
                apps.add(new MonitoredApp(
                        cursor.getString(0), cursor.getString(1), cursor.getInt(2) == 1));
            }
        }
        return apps;
    }

    public void setMonitoredApp(String packageName, boolean enabled) {
        if (!ParserRegistry.isSupported(packageName)) return;
        ContentValues values = new ContentValues();
        values.put("enabled", enabled ? 1 : 0);
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update(TABLE_APPS, values,
                "package_name = ?", new String[]{packageName});
    }

    /** Used by the service on every notification, so it must stay cheap. */
    public boolean isMonitoring(String packageName) {
        if (packageName == null) return false;
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_APPS, new String[]{"enabled"},
                "package_name = ?", new String[]{packageName},
                null, null, null, "1")) {
            return cursor.moveToFirst() && cursor.getInt(0) == 1;
        }
    }

    // Merchant rules

    public String merchantCategory(String merchantNormalized) {
        if (merchantNormalized == null || merchantNormalized.isEmpty()) return null;
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_MERCHANT, new String[]{"category"},
                "merchant_normalized = ?", new String[]{merchantNormalized},
                null, null, "confirm_count DESC", "1")) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    /**
     * Records that the user confirmed this merchant under this category.
     *
     * Re-confirming the same category strengthens the rule. Choosing a different
     * category weakens the incumbent by one; the new category only takes over once
     * the incumbent has decayed to zero, so a single uncertain correction cannot
     * silently rewrite an established rule.
     */
    public void learnMerchant(String merchantNormalized, String category) {
        if (merchantNormalized == null || merchantNormalized.isEmpty()
                || category == null || category.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String incumbent = null;
            int count = 0;
            try (Cursor cursor = db.query(
                    TABLE_MERCHANT, new String[]{"category", "confirm_count"},
                    "merchant_normalized = ?", new String[]{merchantNormalized},
                    null, null, null, "1")) {
                if (cursor.moveToFirst()) {
                    incumbent = cursor.getString(0);
                    count = cursor.getInt(1);
                }
            }

            ContentValues values = new ContentValues();
            if (incumbent == null) {
                values.put("merchant_normalized", merchantNormalized);
                values.put("category", category);
                values.put("confirm_count", 1);
                values.put("created_at", now);
            } else if (incumbent.equals(category)) {
                values.put("confirm_count", count + 1);
            } else if (count > 1) {
                values.put("confirm_count", count - 1);
            } else {
                values.put("category", category);
                values.put("confirm_count", 1);
            }
            values.put("updated_at", now);
            values.put("last_used_at", now);
            db.insertWithOnConflict(TABLE_MERCHANT, null, values, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
