package com.dompetjatah.app.autocapture;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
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
            "(?i)(?:^|[^a-z0-9])(?:rp|idr)\\.?[\\s\\u00A0]*([0-9][0-9.,]*)");

    private static final String[] BALANCE_WORDS = {
            "saldo", "sisa saldo", "limit", "saldo akhir", "saldo saat ini", "saldo tersedia",
            "saldo kamu", "saldo anda",
    };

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
        public final boolean balanceMention;

        Amount(BigDecimal exact, int score, boolean balanceMention) {
            this.exact = exact;
            this.rupiah = exact.setScale(0, RoundingMode.HALF_UP).longValueExact();
            this.score = score;
            this.balanceMention = balanceMention;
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
        while (matcher.find()) {
            String token = trimTrailingSeparators(matcher.group(1));
            if (token.isEmpty()) continue;
            BigDecimal value = normalize(token);
            if (value == null) continue;
            if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) >= 0) continue;
            int contextStart = Math.max(0, matcher.start() - 40);
            String before = text.substring(contextStart, matcher.start()).toLowerCase();
            boolean balance = containsAny(before, BALANCE_WORDS);
            int score = balance ? 25 : 70;
            if (containsAny(before, PRIMARY_WORDS)) score += 20;
            if (before.contains("dari") || before.contains("ke ")) score += 5;
            found.add(new Amount(value, Math.min(score, 95), balance));
        }
        return found;
    }

    /**
     * Picks the single most likely transaction amount, or null when the text is
     * ambiguous. Never returns a guess: two competing non-balance amounts with
     * equal score yield null so the caller can refuse the notification.
     */
    public static Amount pickPrimary(String text) {
        List<Amount> amounts = findAll(text);
        if (amounts.isEmpty()) return null;
        if (amounts.size() == 1) {
            Amount only = amounts.get(0);
            return only.balanceMention ? null : only;
        }
        List<Amount> sorted = new ArrayList<>(amounts);
        sorted.sort(Comparator.comparingInt((Amount a) -> a.score).reversed());
        Amount best = sorted.get(0);
        if (best.balanceMention) return null;
        if (sorted.size() > 1 && sorted.get(1).score == best.score) {
            // Two equally strong amounts: refuse rather than invent.
            return null;
        }
        return best;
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
