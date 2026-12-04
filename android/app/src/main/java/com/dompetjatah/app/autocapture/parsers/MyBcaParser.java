package com.dompetjatah.app.autocapture.parsers;

/**
 * myBCA. A separate app from BCA mobile with its own package, so it needs its own
 * registry entry. Package listed as verified in docs/AUTO_CAPTURE_TECHNICAL_AUDIT.md.
 * Shares the BCA vocabulary.
 */
public class MyBcaParser extends BcaParser {

    @Override
    public String packageName() {
        return "com.bca.mybca.omni.android";
    }

    @Override
    public String displayName() {
        return "myBCA";
    }
}
