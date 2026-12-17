package com.dompetjatah.app.autocapture.parsers;

/**
 * Fallback for supported packages that have no dedicated parser yet.
 *
 * It uses only the shared rules, so it is deliberately conservative: the
 * confidence score is lower than a provider parser and the registry keeps it
 * available for every monitored package.
 */
public class GenericParser extends BaseParser {

    @Override
    public String packageName() {
        return "";
    }

    @Override
    public String displayName() {
        return "Notifikasi";
    }

    @Override
    public int version() {
        return 1;
    }
}
