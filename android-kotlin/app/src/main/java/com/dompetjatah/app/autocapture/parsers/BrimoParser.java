package com.dompetjatah.app.autocapture.parsers;

/** BRImo. Package verified on Google Play 2026-11-30. */
public class BrimoParser extends BaseParser {

    @Override
    public String packageName() {
        return "id.co.bri.brimo";
    }

    @Override
    public String displayName() {
        return "BRImo";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    protected String extraExpense() {
        return "transaksi brimo|pemakaian kartu|transaksi kartu|transfer dana keluar";
    }
}
