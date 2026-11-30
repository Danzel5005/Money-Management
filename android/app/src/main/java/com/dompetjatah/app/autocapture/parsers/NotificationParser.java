package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.ParsedTransaction;

/** A parser for one provider. Implementations must be stateless and thread-safe. */
public interface NotificationParser {

    /** Verified Android package name this parser is responsible for. */
    String packageName();

    /** Human-readable provider label, also used as a fallback merchant. */
    String displayName();

    /** Increment whenever parsing logic changes, so stored rows stay traceable. */
    int version();

    /**
     * Returns a transaction, or null when the notification is not a recognisable
     * financial transaction. Never invent a result from insufficient data.
     */
    ParsedTransaction parse(String title, String text);
}
