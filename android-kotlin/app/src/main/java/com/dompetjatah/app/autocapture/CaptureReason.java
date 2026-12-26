package com.dompetjatah.app.autocapture;

/**
 * What happened to one watched notification. The names are stored in capture_log,
 * so they must not be renamed.
 */
public enum CaptureReason {
    CAPTURED,
    DUPLICATE,
    OTP,
    LOGIN,
    PROMO,
    /** A weekly or monthly total, not one transaction. */
    DIGEST,
    NO_AMOUNT,
    AMBIGUOUS_AMOUNT,
    NO_DIRECTION,
    EMPTY_TEXT,
    /** An app that carries more than transactions had something else. Never logged. */
    UNRELATED,
    ERROR;

    /** The coarse outcome stored next to the reason. */
    String result() {
        return this == CAPTURED ? "captured" : this == ERROR ? "error" : "skipped";
    }
}
