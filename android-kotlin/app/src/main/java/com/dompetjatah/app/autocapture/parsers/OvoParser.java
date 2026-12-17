package com.dompetjatah.app.autocapture.parsers;

/** OVO. Package verified on Google Play 2026-11-30 (note: "ovo.id", not "id.co.ovo"). */
public class OvoParser extends BaseParser {

    @Override
    public String packageName() {
        return "ovo.id";
    }

    @Override
    public String displayName() {
        return "OVO";
    }

    @Override
    public int version() {
        return 1;
    }
}
