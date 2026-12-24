package com.dompetjatah.app.autocapture;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Indonesian currency extraction.
 *
 * Locale rules (id-ID), applied exactly as written:
 *   period  = thousands separator
 *   comma   = decimal separator
 *
 * A number is only treated as a transaction amount when it carries an explicit
 * currency marker (Rp / IDR). Bare numbers (dates, OTP codes, card and
 * reference numbers) are never guessed at.
 */
public final class Money {

    /** Upper bound that rejects reference numbers and garbage digits. */
    static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000000"); // 1 triliun

    private static final Pattern MARKED = Pattern.compile(
            "(?i)(?<![a-z0-9])(?:rp|idr)\\.?[\\s\\u00A0]*([0-9][0-9.,]*)");

    /** What a figure stands for. Only MAIN can become the transaction amount. */
    public enum Role {
        MAIN,
        BALANCE,
        FEE,
        BONUS
    }

    private static final Pattern TOP_UP = Pattern.compile(
            "\\b(?:isi(?: ulang)?|pengisian|top[ -]?up|topup|tambah|menambah) saldo\\b");

    private static final Pattern BALANCE = Pattern.compile(
            "\\b(?:saldo\\w*|sisa|limit|balance|menjadi)\\b");

    /** "Saldo kamu terpotong Rp25.000" names the change, not the balance. */
    private static final Pattern BALANCE_CHANGE = Pattern.compile(
            "\\bsaldo(?:(?!\\b(?:setelah|usai|sisa|menjadi|jadi)\\b).)*\\b(?:terpotong|dipotong|berkurang"
                    + "|bertambah|didebit|ditambah|ditambahkan|dikurangi|terisi|masuk|keluar"
                    + "|digunakan|terpakai|dipakai)\\b(?!.*\\b(?:menjadi|jadi|sisa)\\b)");

    private static final String FEE_WORDS =
            "biaya (?:admin\\w*|transfer|layanan|transaksi|penanganan)|admin fee|transfer fee"
                    + "|service fee|admin";
    private static final Pattern FEE = Pattern.compile("\\b(?:" + FEE_WORDS + ")\\b");

    private static final String BONUS_WORDS =
            "cashback|diskon|discount|potongan|voucher|kupon|hemat|bonus|poin|hadiah|promo|reward";
    private static final Pattern BONUS = Pattern.compile("\\b(?:" + BONUS_WORDS + ")\\b");

    /**
     * A label written after the figure ("Rp1.000 cashback"). When a second figure
     * follows the label, the label belongs to that one.
     */
    private static final Pattern LABEL_AFTER = Pattern.compile(
            "^\\s*(?:(tersisa)|(" + FEE_WORDS + ")|(" + BONUS_WORDS + "))\\b(?!\\s*(?:sebesar\\s*)?(?:rp|idr)\\b)");

    /** A fee is only the transaction itself when nothing else was paid. */
    private static final Pattern OTHER_TRANSACTION = Pattern.compile(
            "\\b(?:transfer|pembayaran|bayar|pembelian|top[ -]?up|topup|isi saldo|tarik|penarikan|transaksi)\\b");

    private static final String[] PRIMARY_WORDS = {
            "sebesar", "senilai", "nominal", "total", "jumlah",
            "dibayar", "pembayaran", "bayar", "transfer", "diterima", "menerima",
            "top up", "topup", "isi saldo", "tarik", "setor", "masuk", "keluar",
            "debit", "kredit", "pembelian", "transaksi",
    };

    private Money() {
    }

    /** A currency-marked amount found in free text. */
    public static final class Amount {
        public final long rupiah;
        public final BigDecimal exact;
        /** 0..100; how strongly the surrounding text supports this being the amount. */
        public final int score;
        public final Role role;
        /** Where the currency marker starts, and where the figure ends, in the text. */
        final int start;
        final int end;

        Amount(BigDecimal exact, int score, Role role, int start, int end) {
            this.exact = exact;
            this.rupiah = exact.setScale(0, RoundingMode.HALF_UP).longValueExact();
            this.score = score;
            this.role = role;
            this.start = start;
            this.end = end;
        }
    }

    /**
     * Extracts every plausible currency amount. Returns an empty list when the
     * text contains no currency marker at all.
     */
    public static List<Amount> findAll(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        List<Amount> found = new ArrayList<>();
        Matcher matcher = MARKED.matcher(text);
        Amount previous = null;
        while (matcher.find()) {
            String token = trimTrailingSeparators(matcher.group(1));
            if (token.isEmpty()) continue;
            BigDecimal value = normalize(token);
            if (value == null) continue;
            if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) >= 0) continue;
            int end = matcher.start(1) + token.length();
            int sentence = TextRules.sentenceStart(text, matcher.start());
            boolean sameSentence = previous != null && previous.end > sentence;
            String before = text.substring(sameSentence ? previous.end : sentence, matcher.start())
                    .toLowerCase(Locale.ROOT);
            String after = text.substring(end).toLowerCase(Locale.ROOT);

            Role role = roleOf(before, after);
            int score = 70;
            if (containsAny(before, PRIMARY_WORDS)) {
                score += 20;
            } else if (sameSentence && role == Role.MAIN) {
                // "Rp50.000 dan Rp75.000": the second figure continues the first.
                role = previous.role;
                score = previous.score;
            }
            if (before.contains("dari") || before.contains("ke ")) score += 5;
            previous = new Amount(value, Math.min(score, 95), role, matcher.start(), end);
            found.add(previous);
        }
        return found;
    }

    private static Role roleOf(String before, String after) {
        Matcher label = LABEL_AFTER.matcher(after);
        if (label.find()) {
            return label.group(1) != null ? Role.BALANCE
                    : label.group(2) != null ? Role.FEE : Role.BONUS;
        }
        String context = TOP_UP.matcher(before).replaceAll(" ");
        if (BALANCE.matcher(context).find() && !BALANCE_CHANGE.matcher(context).find()) {
            return Role.BALANCE;
        }
        if (BONUS.matcher(context).find()) return Role.BONUS;
        if (FEE.matcher(context).find()) return Role.FEE;
        return Role.MAIN;
    }

    /**
     * The figures that could be the transaction amount, one per distinct value: the
     * same figure in two sentences or two notification fields is one amount.
     */
    public static List<Amount> mainAmounts(String text) {
        Map<Long, Amount> main = new LinkedHashMap<>();
        Map<Long, Amount> fees = new LinkedHashMap<>();
        for (Amount amount : findAll(text)) {
            Map<Long, Amount> target = amount.role == Role.MAIN ? main
                    : amount.role == Role.FEE ? fees : null;
            if (target == null) continue;
            Amount known = target.get(amount.rupiah);
            if (known == null || amount.score > known.score) target.put(amount.rupiah, amount);
        }
        if (main.isEmpty() && fees.size() == 1) {
            String rest = FEE.matcher(text.toLowerCase(Locale.ROOT)).replaceAll(" ");
            if (!OTHER_TRANSACTION.matcher(rest).find()) return new ArrayList<>(fees.values());
        }
        return new ArrayList<>(main.values());
    }

    /**
     * Picks the transaction amount, or null when there is none or the text is
     * ambiguous. Never returns a guess: two different candidates are refused.
     */
    public static Amount pickPrimary(String text) {
        List<Amount> amounts = mainAmounts(text);
        return amounts.size() == 1 ? amounts.get(0) : null;
    }

    /**
     * Normalizes a numeric token using Indonesian conventions.
     * Returns null when the token cannot be read unambiguously.
     */
    static BigDecimal normalize(String raw) {
        String token = raw.trim();
        if (token.isEmpty()) return null;
        if (!token.matches("[0-9][0-9.,]*")) return null;

        int lastDot = token.lastIndexOf('.');
        int lastComma = token.lastIndexOf(',');
        boolean hasDot = lastDot >= 0;
        boolean hasComma = lastComma >= 0;

        try {
            if (hasDot && hasComma) {
                // Whichever separator comes last is the decimal separator.
                boolean commaIsDecimal = lastComma > lastDot;
                String integerPart;
                String decimalPart;
                if (commaIsDecimal) {
                    integerPart = token.substring(0, lastComma).replace(".", "");
                    decimalPart = token.substring(lastComma + 1);
                } else {
                    integerPart = token.substring(0, lastDot).replace(",", "");
                    decimalPart = token.substring(lastDot + 1);
                }
                if (!integerPart.matches("[0-9]+") || !decimalPart.matches("[0-9]+")) return null;
                if (decimalPart.length() > 2) return null;
                return new BigDecimal(integerPart + "." + decimalPart);
            }
            if (hasComma) {
                String[] groups = token.split(",", -1);
                int commaCount = groups.length - 1;
                if (commaCount >= 2) {
                    // Several commas can only be English thousands grouping.
                    // Reject unless every group after the first is exactly 3 digits,
                    // otherwise "25,000,50" would silently become 2500050.
                    if (!groups[0].matches("[0-9]{1,3}")) return null;
                    for (int i = 1; i < groups.length; i++) {
                        if (!groups[i].matches("[0-9]{3}")) return null;
                    }
                    return digits(token);
                }
                String afterLast = token.substring(lastComma + 1);
                String beforeLast = token.substring(0, lastComma);
                // "25,000" is English grouping; "12,75" is an Indonesian decimal.
                if (afterLast.length() == 3 && beforeLast.matches("[0-9]{1,3}")) {
                    return digits(token);
                }
                if (afterLast.isEmpty() || afterLast.length() > 2) return null;
                if (!beforeLast.matches("[0-9]+")) return null;
                return new BigDecimal(beforeLast + "." + afterLast);
            }
            if (hasDot) {
                // Indonesian: every period is a thousands separator.
                if (token.endsWith(".") || token.startsWith(".")) return null;
                return digits(token);
            }
            return new BigDecimal(token);
        } catch (ArithmeticException | NumberFormatException error) {
            return null;
        }
    }

    /** Converts an integer-rupiah amount to the app's existing storage format. */
    public static long toIntegerRupiah(BigDecimal exact) {
        return exact.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static BigDecimal digits(String token) {
        String plain = token.replace(".", "").replace(",", "");
        if (plain.isEmpty() || !plain.matches("[0-9]+")) return null;
        return new BigDecimal(plain);
    }

    private static String trimTrailingSeparators(String token) {
        int end = token.length();
        while (end > 0) {
            char c = token.charAt(end - 1);
            if (c == '.' || c == ',') {
                end--;
            } else {
                break;
            }
        }
        return token.substring(0, end);
    }

    private static boolean containsAny(String haystack, String[] needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }
}
