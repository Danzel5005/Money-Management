package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.ParseResult;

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
        return 3;
    }

    /**
     * "Dana Rp 1.000,00 didebit dari rek. ****1234. Login ke Livin' by Mandiri untuk cek
     * Mutasi Transaksi." The invitation is not a login alert, and the user's own account
     * is not a shop.
     */
    @Override
    public ParseResult parse(String title, String text) {
        return super.parse(title, text == null ? null : text
                .replaceAll("(?i)\\s*login ke livin.{0,3} by mandiri untuk cek[^.\\n]*\\.?", "")
                .replaceAll("(?i)\\s+(?:ke|dari)\\s+rek(?:ening)?\\.?\\s*\\*+\\d+", ""));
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
