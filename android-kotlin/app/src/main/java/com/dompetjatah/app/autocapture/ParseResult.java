package com.dompetjatah.app.autocapture;

/** A transaction, or the reason there is none. Exactly one of the two. */
public final class ParseResult {

    /** Null when the notification was refused. */
    public final ParsedTransaction transaction;
    public final CaptureReason reason;

    private ParseResult(ParsedTransaction transaction, CaptureReason reason) {
        this.transaction = transaction;
        this.reason = reason;
    }

    public static ParseResult of(ParsedTransaction transaction) {
        return new ParseResult(transaction, CaptureReason.CAPTURED);
    }

    public static ParseResult refused(CaptureReason reason) {
        return new ParseResult(null, reason);
    }
}
