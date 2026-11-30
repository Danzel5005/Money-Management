package com.dompetjatah.app.autocapture.parsers;

/** Livin' by Mandiri. Package verified on Google Play 2026-11-30. */
public class LivinParser extends BaseParser {

    @Override
    public String packageName() {
        return "id.bmri.livin";
    }

    @Override
    public String displayName() {
        return "Livin' by Mandiri";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    protected String extraExpense() {
        return "transaksi kartu debit|kartu debit|pemakaian kartu|transaksi keluar|"
                + "transfer dana keluar";
    }

    @Override
    protected String extraIncome() {
        return "transaksi kartu kredit masuk|dana masuk|setoran masuk";
    }
}
