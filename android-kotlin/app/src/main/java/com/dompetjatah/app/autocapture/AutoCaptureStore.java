package com.dompetjatah.app.autocapture;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Read/write operations for pending captures.
 *
 * All state transitions run inside a transaction so a crash can never leave a row
 * half-accepted.
 */
public class AutoCaptureStore {

    /** Candidate window for cross-source duplicate detection. */
    private static final long DUPLICATE_WINDOW_MS = 2 * 60 * 1000L;

    /** Diagnostics are for recent problems, not an archive. */
    private static final int MAX_LOG_ROWS = 200;
    private static final long MAX_LOG_AGE_MS = 14L * 24 * 60 * 60 * 1000;

    /** Row cap so a runaway list can never make the inbox unrenderable. */
    private static final int MAX_PENDING = 500;

    private final AutoCaptureDb helper;

    public AutoCaptureStore(AutoCaptureDb helper) {
        this.helper = helper;
    }

    /** Access to monitored apps and merchant rules, which live on the helper. */
    public AutoCaptureDb helper() {
        return helper;
    }

    /**
     * Persists a parsed transaction.
     *
     * The duplicate check and the insert share one database transaction. The check
     * covers every status, so an accepted or ignored capture does not come back.
     *
     * @return the stored row, or null when it was an exact duplicate.
     */
    public PendingTransaction insert(ParsedTransaction parsed, String sourcePackage,
                                     long postedAt, String contentHash,
                                     String legacyHash, String rawText) {
        AutoCaptureDb dbHelper = helper;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (Dedupe.isDuplicate(rowsNear(db, contentHash, legacyHash, postedAt),
                    contentHash, legacyHash, postedAt)) {
                return null;
            }
            PendingTransaction stored = insertNew(
                    dbHelper, db, parsed, sourcePackage, postedAt, contentHash, rawText);
            db.setTransactionSuccessful();
            return stored;
        } finally {
            db.endTransaction();
        }
    }

    private static List<Dedupe.Row> rowsNear(SQLiteDatabase db, String contentHash,
                                             String legacyHash, long postedAt) {
        List<Dedupe.Row> rows = new ArrayList<>();
        try (Cursor cursor = db.query(AutoCaptureDb.TABLE_PENDING,
                new String[]{"content_hash", "posted_at"},
                "content_hash IN (?, ?) AND posted_at BETWEEN ? AND ?",
                new String[]{contentHash, legacyHash,
                        String.valueOf(postedAt - Dedupe.REPOST_WINDOW_MS),
                        String.valueOf(postedAt + Dedupe.REPOST_WINDOW_MS)},
                null, null, null)) {
            while (cursor.moveToNext()) {
                rows.add(new Dedupe.Row(cursor.getString(0), cursor.getLong(1)));
            }
        }
        return rows;
    }

    private PendingTransaction insertNew(AutoCaptureDb dbHelper, SQLiteDatabase db,
                                         ParsedTransaction parsed, String sourcePackage,
                                         long postedAt, String contentHash, String rawText) {
        long now = System.currentTimeMillis();

        PendingTransaction duplicate = findCrossSourceCandidate(parsed, sourcePackage, postedAt);
        // A group id is minted here when the candidate has none yet, so both rows
        // share a real identifier instead of inheriting null.
        String groupId = duplicate != null
                ? (duplicate.duplicateGroupId != null
                    ? duplicate.duplicateGroupId
                    : UUID.randomUUID().toString())
                : null;

        ContentValues values = new ContentValues();
        values.put("id", UUID.randomUUID().toString());
        values.put("source_package", sourcePackage);
        values.put("amount", parsed.amount);
        values.put("type", parsed.type);
        values.put("merchant", parsed.merchant);
        values.put("suggested_category", dbHelper.merchantCategory(normalizeMerchant(parsed.merchant)));
        values.put("posted_at", postedAt);
        values.put("status", AutoCaptureDb.STATUS_PENDING);
        values.put("dedupe_key", Dedupe.rowKey(contentHash, postedAt));
        values.put("content_hash", contentHash);
        values.put("confidence", parsed.confidence);
        values.put("parser_name", parsed.parserName);
        values.put("parser_version", parsed.parserVersion);
        values.put("possible_duplicate", duplicate != null ? 1 : 0);
        values.put("duplicate_group_id", groupId);
        values.put("created_at", now);
        values.put("updated_at", now);
        values.put("raw_text", rawText);

        long rowId = db.insertWithOnConflict(
                AutoCaptureDb.TABLE_PENDING, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        if (rowId == -1) return null;

        if (duplicate != null) {
            // Mark the existing row too, so both sides show the flag.
            ContentValues flag = new ContentValues();
            flag.put("possible_duplicate", 1);
            flag.put("duplicate_group_id", groupId);
            flag.put("updated_at", now);
            db.update(AutoCaptureDb.TABLE_PENDING, flag,
                    "id = ?", new String[]{duplicate.id});
        }

        return byId(values.getAsString("id"));
    }

    /**
     * Cross-source duplicate detection.
     *
     * Matching amount+type+time is only a *suspicion*. The new row is always kept
     * and merely flagged, because two genuine purchases can share an amount within
     * two minutes. An unknown amount (0) matches any. Nothing is ever auto-discarded.
     */
    private PendingTransaction findCrossSourceCandidate(ParsedTransaction parsed,
                                                        String sourcePackage, long postedAt) {
        String selection = "status = ? AND (amount = ? OR amount = 0 OR ? = 0) AND type = ?"
                + " AND posted_at BETWEEN ? AND ? AND source_package != ?";
        String[] args = {
                AutoCaptureDb.STATUS_PENDING,
                String.valueOf(parsed.amount),
                String.valueOf(parsed.amount),
                parsed.type,
                String.valueOf(postedAt - DUPLICATE_WINDOW_MS),
                String.valueOf(postedAt + DUPLICATE_WINDOW_MS),
                sourcePackage,
        };
        try (Cursor cursor = helper.getReadableDatabase().query(
                AutoCaptureDb.TABLE_PENDING, null, selection, args,
                null, null, "posted_at DESC", "1")) {
            if (cursor.moveToFirst()) return read(cursor);
        }
        return null;
    }

    /**
     * Notes what happened to a watched notification: when, which app and why. The
     * content, amount and merchant are deliberately not parameters.
     */
    public void log(String sourcePackage, long postedAt, CaptureReason reason) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("posted_at", postedAt);
            values.put("source_package", sourcePackage);
            values.put("result", reason.result());
            values.put("reason", reason.name());
            db.insertOrThrow(AutoCaptureDb.TABLE_LOG, null, values);
            db.delete(AutoCaptureDb.TABLE_LOG, "posted_at < ? OR id NOT IN (SELECT id FROM "
                            + AutoCaptureDb.TABLE_LOG + " ORDER BY posted_at DESC, id DESC LIMIT "
                            + MAX_LOG_ROWS + ")",
                    new String[]{String.valueOf(System.currentTimeMillis() - MAX_LOG_AGE_MS)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Whether this notification already has a note, so catch-up does not repeat it. */
    public boolean isLogged(String sourcePackage, long postedAt) {
        try (Cursor cursor = helper.getReadableDatabase().query(
                AutoCaptureDb.TABLE_LOG, new String[]{"id"},
                "source_package = ? AND posted_at = ?",
                new String[]{sourcePackage, String.valueOf(postedAt)}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    /** One line of the diagnostics list. */
    public static final class LogEntry {
        public final long id;
        public final String sourcePackage;
        public final long postedAt;
        public final String reason;

        LogEntry(long id, String sourcePackage, long postedAt, String reason) {
            this.id = id;
            this.sourcePackage = sourcePackage;
            this.postedAt = postedAt;
            this.reason = reason;
        }
    }

    public List<LogEntry> recentLog(int limit) {
        List<LogEntry> entries = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query(
                AutoCaptureDb.TABLE_LOG,
                new String[]{"id", "source_package", "posted_at", "reason"},
                null, null, null, null, "posted_at DESC, id DESC", String.valueOf(limit))) {
            while (cursor.moveToNext()) {
                entries.add(new LogEntry(cursor.getLong(0), cursor.getString(1),
                        cursor.getLong(2), cursor.getString(3)));
            }
        }
        return entries;
    }

    /** Every shop named by spending the user accepted. */
    public List<String> acceptedMerchants() {
        List<String> names = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query(true, AutoCaptureDb.TABLE_PENDING,
                new String[]{"merchant"}, "status = ? AND type = 'expense' AND merchant IS NOT NULL",
                new String[]{AutoCaptureDb.STATUS_ACCEPTED}, null, null, null, null)) {
            while (cursor.moveToNext()) names.add(cursor.getString(0));
        }
        return names;
    }

    public PendingTransaction byId(String id) {
        try (Cursor cursor = helper.getReadableDatabase().query(
                AutoCaptureDb.TABLE_PENDING, null, "id = ?", new String[]{id},
                null, null, null, "1")) {
            return cursor.moveToFirst() ? read(cursor) : null;
        }
    }

    public List<PendingTransaction> pending() {
        List<PendingTransaction> rows = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query(
                AutoCaptureDb.TABLE_PENDING, null, "status = ?",
                new String[]{AutoCaptureDb.STATUS_PENDING},
                null, null, "posted_at DESC", String.valueOf(MAX_PENDING))) {
            while (cursor.moveToNext()) rows.add(read(cursor));
        }
        return rows;
    }

    public int pendingCount() {
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + AutoCaptureDb.TABLE_PENDING + " WHERE status = ?",
                new String[]{AutoCaptureDb.STATUS_PENDING})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    /**
     * Claims a pending row for acceptance.
     *
     * Returns the row exactly once. A second call returns null because the row is
     * no longer pending, which is what makes repeated acceptance safe: the caller
     * can only create the final transaction on the first successful claim.
     */
    public PendingTransaction claimForAccept(String id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("status", AutoCaptureDb.STATUS_ACCEPTED);
            values.put("confirmed_at", System.currentTimeMillis());
            values.put("updated_at", System.currentTimeMillis());
            int updated = db.update(AutoCaptureDb.TABLE_PENDING, values,
                    "id = ? AND status = ?",
                    new String[]{id, AutoCaptureDb.STATUS_PENDING});
            if (updated != 1) {
                db.setTransactionSuccessful();
                return null;
            }
            try (Cursor cursor = db.query(AutoCaptureDb.TABLE_PENDING, null,
                    "id = ?", new String[]{id}, null, null, null, "1")) {
                PendingTransaction row = cursor.moveToFirst() ? read(cursor) : null;
                db.setTransactionSuccessful();
                return row;
            }
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Copies a row into another profile's queue as waiting. Replaces the copy left there
     * when the same capture was moved away earlier. The caller claims the row here afterwards.
     */
    public boolean copyTo(AutoCaptureStore target, String id) {
        ContentValues values = new ContentValues();
        try (Cursor cursor = helper.getReadableDatabase().query(AutoCaptureDb.TABLE_PENDING, null,
                "id = ? AND status = ?", new String[]{id, AutoCaptureDb.STATUS_PENDING},
                null, null, null, "1")) {
            if (!cursor.moveToFirst()) return false;
            DatabaseUtils.cursorRowToContentValues(cursor, values);
        }
        values.put("possible_duplicate", 0);
        values.putNull("duplicate_group_id");
        return target.helper.getWritableDatabase().insertWithOnConflict(AutoCaptureDb.TABLE_PENDING,
                null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1;
    }

    /** Takes back {@link #copyTo}; a copy that was already handled there stays. */
    public boolean removePending(String id) {
        return helper.getWritableDatabase().delete(AutoCaptureDb.TABLE_PENDING, "id = ? AND status = ?",
                new String[]{id, AutoCaptureDb.STATUS_PENDING}) == 1;
    }

    /** Reverts an accept that could not be completed downstream, so nothing is lost. */
    public void revertAccept(String id) {
        ContentValues values = new ContentValues();
        values.put("status", AutoCaptureDb.STATUS_PENDING);
        values.putNull("confirmed_at");
        values.put("updated_at", System.currentTimeMillis());
        helper.getWritableDatabase().update(AutoCaptureDb.TABLE_PENDING, values,
                "id = ? AND status = ?",
                new String[]{id, AutoCaptureDb.STATUS_ACCEPTED});
    }

    public boolean ignore(String id) {
        ContentValues values = new ContentValues();
        values.put("status", AutoCaptureDb.STATUS_IGNORED);
        values.put("updated_at", System.currentTimeMillis());
        return helper.getWritableDatabase().update(AutoCaptureDb.TABLE_PENDING, values,
                "id = ? AND status = ?",
                new String[]{id, AutoCaptureDb.STATUS_PENDING}) == 1;
    }

    public boolean restore(String id) {
        ContentValues values = new ContentValues();
        values.put("status", AutoCaptureDb.STATUS_PENDING);
        values.putNull("confirmed_at");
        values.put("updated_at", System.currentTimeMillis());
        return helper.getWritableDatabase().update(AutoCaptureDb.TABLE_PENDING, values,
                "id = ?", new String[]{id}) == 1;
    }

    /** Edits a still-pending capture. Accepted rows are immutable history. */
    public boolean updatePending(String id, Long amount, String type, String merchant,
                                 String category, Long postedAt) {
        ContentValues values = new ContentValues();
        if (amount != null && amount > 0) values.put("amount", amount);
        if (type != null) values.put("type", type);
        if (merchant != null) values.put("merchant", merchant);
        if (category != null) values.put("suggested_category", category);
        if (postedAt != null) values.put("posted_at", postedAt);
        if (values.size() == 0) return false;
        values.put("updated_at", System.currentTimeMillis());
        return helper.getWritableDatabase().update(AutoCaptureDb.TABLE_PENDING, values,
                "id = ? AND status = ?",
                new String[]{id, AutoCaptureDb.STATUS_PENDING}) == 1;
    }

    /** Deletes every pending capture. Rows already accepted or ignored are untouched. */
    public int deleteAllPending() {
        return helper.getWritableDatabase().delete(AutoCaptureDb.TABLE_PENDING,
                "status = ?", new String[]{AutoCaptureDb.STATUS_PENDING});
    }

    /** Deletes only ignored rows; used by the privacy purge and manual cleanup. */
    public int deleteIgnored() {
        return helper.getWritableDatabase().delete(AutoCaptureDb.TABLE_PENDING,
                "status = ?", new String[]{AutoCaptureDb.STATUS_IGNORED});
    }

    /**
     * Clears stored raw notification text. Called at startup so the 30-day rule
     * holds even if the user never opens the settings screen.
     */
    public int purgeRawTextOlderThan(long cutoffMillis) {
        ContentValues values = new ContentValues();
        values.putNull("raw_text");
        return helper.getWritableDatabase().update(AutoCaptureDb.TABLE_PENDING, values,
                "raw_text IS NOT NULL AND created_at < ?",
                new String[]{String.valueOf(cutoffMillis)});
    }

    public static String normalizeMerchant(String merchant) {
        if (merchant == null) return "";
        return merchant.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static PendingTransaction read(Cursor cursor) {
        return new PendingTransaction(
                cursor.getString(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("source_package")),
                cursor.getLong(cursor.getColumnIndexOrThrow("amount")),
                cursor.getString(cursor.getColumnIndexOrThrow("type")),
                cursor.getString(cursor.getColumnIndexOrThrow("merchant")),
                cursor.getString(cursor.getColumnIndexOrThrow("suggested_category")),
                cursor.getLong(cursor.getColumnIndexOrThrow("posted_at")),
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                cursor.getInt(cursor.getColumnIndexOrThrow("confidence")),
                cursor.getString(cursor.getColumnIndexOrThrow("parser_name")),
                cursor.getInt(cursor.getColumnIndexOrThrow("parser_version")),
                cursor.getInt(cursor.getColumnIndexOrThrow("possible_duplicate")) == 1,
                cursor.getString(cursor.getColumnIndexOrThrow("duplicate_group_id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")));
    }
}
