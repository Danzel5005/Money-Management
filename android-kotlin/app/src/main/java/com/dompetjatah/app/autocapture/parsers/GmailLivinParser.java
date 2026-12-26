package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.CaptureReason;
import com.dompetjatah.app.autocapture.Money;
import com.dompetjatah.app.autocapture.ParseResult;
import com.dompetjatah.app.autocapture.ParsedTransaction;
import com.dompetjatah.app.autocapture.TextRules;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Livin' by Mandiri receipts that arrive by e-mail and are announced by Gmail.
 *
 * Every other e-mail is UNRELATED and leaves no trace. Gmail cuts the text off
 * before the amount, so the amount is usually 0: the user fills it in.
 */
public class GmailLivinParser implements NotificationParser {

    public static final String PACKAGE = "com.google.android.gm";

    /** The subjects of money going out. Incoming money has no known e-mail yet, so it is not guessed. */
    private static final Pattern SUBJECT = Pattern.compile(
            "(?i)^\\W*(?:pembayaran|pembelian|top[ -]?up|transfer|tarik tunai)\\b(?![^\\n]*\\b(?:masuk|diterima|tidak|gagal)\\b)"
                    + "[^\\n]{0,40}?\\bberhasil\\b");

    private static final Pattern RECIPIENT = Pattern.compile(
            "\\b(?:Penerima|Penyedia Jasa)\\s+([^\\n]{2,60}?)\\s*(?=\\n|\\s\\*{2,}|\\sTanggal\\b|\u2026|\\.{3}|$)");

    /** Always written with decimals; without them the figure itself was cut off ("Rp 50.0..."). */
    private static final String FIGURE = "\\s+((?:Rp|IDR)\\s*[0-9.]+,[0-9]{2})(?![0-9])";
    private static final Pattern TOTAL = Pattern.compile("(?i)\\bTotal Transaksi" + FIGURE);
    private static final Pattern NOMINAL = Pattern.compile(
            "(?i)\\b(?:Nominal(?: Transaksi| Top-up| Transfer| Pembayaran)?|Jumlah Transfer)" + FIGURE);

    @Override
    public String packageName() {
        return PACKAGE;
    }

    @Override
    public String displayName() {
        return "Livin' (Gmail)";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public ParseResult parse(String title, String text) {
        String body = text == null ? "" : text.trim();
        if (!TextRules.normalize(title).replace('\u2019', '\'').startsWith("livin'")
                || !SUBJECT.matcher(body).find()
                || !TextRules.normalize(body).contains("detail transaksi")) {
            return ParseResult.refused(CaptureReason.UNRELATED);
        }
        Matcher recipient = RECIPIENT.matcher(body);
        String merchant = recipient.find() ? recipient.group(1).trim() : displayName();
        long amount = amount(TOTAL, body);
        if (amount == 0) amount = amount(NOMINAL, body);
        return ParseResult.of(new ParsedTransaction(amount, ParsedTransaction.TYPE_EXPENSE, merchant,
                amount > 0 ? 90 : 50, getClass().getSimpleName(), version(), TextRules.reference(body)));
    }

    private static long amount(Pattern label, String body) {
        Matcher matcher = label.matcher(body);
        if (!matcher.find()) return 0;
        List<Money.Amount> found = Money.findAll(matcher.group(1));
        return found.isEmpty() ? 0 : found.get(0).rupiah;
    }
}
