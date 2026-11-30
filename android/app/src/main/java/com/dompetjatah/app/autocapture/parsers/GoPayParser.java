package com.dompetjatah.app.autocapture.parsers;

/** GoPay. Package verified on Google Play 2026-11-30. */
public class GoPayParser extends BaseParser {

    @Override
    public String packageName() {
        return "com.gojek.gopay";
    }

    @Override
    public String displayName() {
        return "GoPay";
    }

    @Override
    public int version() {
        return 1;
    }
}
