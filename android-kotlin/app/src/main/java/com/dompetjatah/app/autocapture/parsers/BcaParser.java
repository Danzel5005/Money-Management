package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.CaptureReason;
import com.dompetjatah.app.autocapture.ParseResult;
import com.dompetjatah.app.autocapture.TextRules;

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
        return 2;
    }

    @Override
    protected String extraExpense() {
        return "transaksi debit|transaksi kartu debit|kartu debit|pemakaian|"
                + "transaksi kredit|tarik tunai|transfer dana|biaya transaksi|"
                + "pengeluaran sebesar|expense of";
    }

    @Override
    protected String extraIncome() {
        return "transaksi kredit masuk|dana masuk|setoran|transfer masuk|"
                + "pemasukan sebesar|income of";
    }

    /**
     * Wording of myBCA "Catatan Finansial" digests (weekly/monthly totals, budgets).
     * These carry a rupiah figure but are not a single transaction, so they are rejected.
     * The word list is a conservative guess; extend it when a real digest slips through.
     */
    private static final String[] DIGEST_WORDS = {
            "bulan ini", "minggu ini", "bulan lalu", "minggu lalu",
            "anggaran", "budget", "ringkasan", "rekap",
    };

    @Override
    public ParseResult parse(String title, String text) {
        String combined = TextRules.normalize(title) + " " + TextRules.normalize(text);
        for (String word : DIGEST_WORDS) {
            if (combined.contains(word)) return ParseResult.refused(CaptureReason.DIGEST);
        }
        return super.parse(title, text);
    }
}
