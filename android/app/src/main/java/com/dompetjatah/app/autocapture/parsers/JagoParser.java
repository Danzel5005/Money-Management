package com.dompetjatah.app.autocapture.parsers;

/**
 * Bank Jago / Jago Syariah. Package verified on Google Play 2026-11-30.
 * The capital "B" in "digitalBanking" is correct and case-sensitive.
 */
public class JagoParser extends BaseParser {

    @Override
    public String packageName() {
        return "com.jago.digitalBanking";
    }

    @Override
    public String displayName() {
        return "Jago";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    protected String extraExpense() {
        return "kamu membayar|kamu transfer|kantong utama berkurang|berhasil keluar";
    }

    @Override
    protected String extraIncome() {
        return "kamu menerima|kantong utama bertambah|dana masuk ke kantong";
    }
}
