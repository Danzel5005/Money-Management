package com.dompetjatah.app.autocapture.parsers;

/**
 * BCA mobile. Package verified on Google Play 2026-11-30.
 *
 * Known limitation: some BCA notification variants mask the amount. Those
 * produce no match by design — the parser must never guess a figure.
 */
public class BcaParser extends BaseParser {

    @Override
    public String packageName() {
        return "com.bca";
    }

    @Override
    public String displayName() {
        return "BCA mobile";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    protected String extraExpense() {
        return "transaksi debit|transaksi kartu debit|kartu debit|pemakaian|"
                + "transaksi kredit|tarik tunai|transfer dana|biaya transaksi";
    }

    @Override
    protected String extraIncome() {
        return "transaksi kredit masuk|dana masuk|setoran|transfer masuk";
    }
}
