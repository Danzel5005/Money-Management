package com.dompetjatah.app.autocapture.parsers;

/** ShopeePay. Package verified on Google Play 2026-11-30. */
public class ShopeePayParser extends BaseParser {

    @Override
    public String packageName() {
        return "com.shopeepay.id";
    }

    @Override
    public String displayName() {
        return "ShopeePay";
    }

    @Override
    public int version() {
        return 1;
    }
}
