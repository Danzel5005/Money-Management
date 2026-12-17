package com.dompetjatah.app.autocapture;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text rules shared by every parser: exclusion filters, income/expense
 * classification and merchant extraction.
 *
 * These run BEFORE any amount is trusted. A notification that looks like an OTP
 * or an advertisement is discarded even if it contains a rupiah figure.
 */
public final class TextRules {

    /** Reasons a notification is not a transaction. Surfaced in debug output. */
    public enum Exclusion {
        NONE,
        OTP,
        AUTH,
        PROMO,
        LOGIN,
        NO_AMOUNT
    }

    private static final String[] OTP_MARKERS = {
            "kode otp", "otp kamu", "otp anda", "otp adalah", "kode verifikasi",
            "verification code", "one time password", "one-time password",
            "jangan bagikan kode", "jangan berikan kode", "jangan bagikan otp",
            "kode rahasia", "secret code", "kode masuk", "kode akses",
            "pin kamu", "pin anda", "kode pin",
            "your otp", "otp is", "passcode", "do not share this code",
    };

    /**
     * Promotional vocabulary. Deliberately specific: a genuine transaction
     * notification never needs these words, but a marketing blast almost always
     * contains at least one.
     */
    private static final String[] PROMO_MARKERS = {
            "promo", "diskon", "cashback", "voucher", "kupon", "gratis",
            "undang teman", "referral", "bonus poin", "poin reward", "poin kamu",
            "hadiah", "undian", "kamu menang", "anda menang", "selamat kamu", "selamat anda",
            "isi survei", "penawaran", "special offer", "discount", "limited time",
            "jangan lewatkan", "syarat dan ketentuan", "s&k", "buruan",
            "khusus untukmu", "khusus untuk anda", "cashback hingga",
            "potongan hingga", "kadaluarsa", "segera klaim", "klaim sekarang",
    };

    private static final String[] LOGIN_MARKERS = {
            "login", "log in", "masuk ke akun", "perangkat baru", "new device",
            "sesi baru", "berhasil masuk", "ganti password", "ubah kata sandi",
            "reset password", "kata sandi diubah", "password diubah",
    };

    private static final String[] INCOME_MARKERS = {
            "transfer masuk", "dana masuk", "dana diterima", "uang masuk",
            "pembayaran diterima", "kamu menerima", "anda menerima",
            "berhasil diterima", "menerima transfer", "masuk sebesar",
            "kredit masuk", "dana telah diterima", "telah diterima",
            "cashback masuk", "refund", "pengembalian dana", "dikembalikan",
            "top up berhasil", "isi saldo berhasil", "pengisian berhasil",
            "saldo bertambah", "berhasil ditambahkan",
            // English
            "you received", "money received", "funds received", "payment received",
            "incoming transfer", "transfer received", "has been credited",
            "was credited", "credited to your", "top up successful", "top-up successful",
    };

    private static final String[] EXPENSE_MARKERS = {
            "pembayaran berhasil", "pembayaran kamu", "pembayaran anda",
            "transfer keluar", "berhasil ditransfer", "berhasil dikirim",
            "transfer berhasil", "transfer dana berhasil",
            "debit", "pembelian", "pembayaran qris", "qris", "berhasil dibayar",
            "telah dibayar", "keluar sebesar", "dana keluar", "uang keluar",
            "tarik tunai", "penarikan", "biaya admin", "biaya transfer",
            "pembayaran ke", "transfer ke", "dikirim ke", "dibayarkan", "pembayaran tagihan",
            // English
            "payment successful", "successful payment", "payment of", "payment to",
            "you paid", "paid to", "paid at", "purchase", "transfer successful",
            "successful transfer", "successfully transferred", "you have transferred",
            "you transferred", "you sent", "sent to", "transferred to", "withdrawal",
            "debited", "debit card", "card transaction", "admin fee", "transfer fee",
            "qr payment",
    };

    private static final Pattern REFERENCE = Pattern.compile(
            "(?i)(?:ref(?:erensi)?|no\\.?\\s*transaksi|nomor transaksi|trx id|id transaksi)\\s*[:#]?\\s*([A-Za-z0-9\\-]{4,32})");

    private static final Pattern MERCHANT_AFTER = Pattern.compile(
            "(?i)\\b(?:di|ke|dari|kepada|at|to|from)\\s+([A-Z0-9][\\w&.'\\- ]{2,40}?)(?=\\s*(?:,|\\.|;|\\n|$|sebesar|senilai|sejumlah|tanggal|pada|dengan|berhasil|ref|was|has|on|via|successful))");

    private static final Pattern MERCHANT_QUOTED = Pattern.compile("\"([^\"]{2,40})\"");

    private TextRules() {
    }

    public static String normalize(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT)
                .replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** Classifies exclusion before parsing. Never returns null. */
    public static Exclusion exclusion(String title, String text) {
        String combined = normalize(title) + " " + normalize(text);

        if (containsAny(combined, OTP_MARKERS)) return Exclusion.OTP;
        if (containsAny(combined, LOGIN_MARKERS)) return Exclusion.LOGIN;
        if (containsAny(combined, PROMO_MARKERS)) return Exclusion.PROMO;

        // A code-shaped number next to "kode" is an OTP even without an exact marker.
        if (combined.contains("kode") && combined.matches(".*\\b\\d{4,8}\\b.*")) {
            return Exclusion.OTP;
        }
        return Exclusion.NONE;
    }

    private static final Pattern AMOUNT_TOKEN = Pattern.compile(
            "(?i)(?:rp|idr)\\.?[\\s\\u00A0]*[0-9][0-9.,]*");

    /** Bare long digit runs (amounts written without a currency marker). */
    private static final Pattern BARE_DIGITS = Pattern.compile("\\b[0-9][0-9.,]{2,}\\b");

    /**
     * Decides income vs expense. Returns null when the text gives no direction,
     * which makes the parser refuse the notification instead of defaulting to
     * expense and silently corrupting the user's balance.
     */
    public static String classify(String text) {
        // Providers interleave the amount between the verb and "berhasil"
        // ("Pembayaran Rp75.500 berhasil"), so amounts are removed before the
        // phrase match. Otherwise contiguous phrase rules silently never fire.
        String value = stripAmounts(normalize(text));
        boolean income = containsAny(value, INCOME_MARKERS);
        boolean expense = containsAny(value, EXPENSE_MARKERS);

        if (income && expense) {
            // "Pembayaran diterima" is income even though it contains "pembayaran".
            return income ? ParsedTransaction.TYPE_INCOME : null;
        }
        if (income) return ParsedTransaction.TYPE_INCOME;
        if (expense) return ParsedTransaction.TYPE_EXPENSE;
        return null;
    }

    /** Removes currency figures so surrounding words become adjacent. */
    public static String stripAmounts(String value) {
        if (value == null || value.isEmpty()) return "";
        String stripped = AMOUNT_TOKEN.matcher(value).replaceAll(" ");
        stripped = BARE_DIGITS.matcher(stripped).replaceAll(" ");
        return stripped.replaceAll("\\s+", " ").trim();
    }

    /** Best-effort merchant/counterparty. Empty string when nothing reliable is found. */
    public static String merchant(String text, String fallback) {
        if (text == null) return fallback == null ? "" : fallback;
        String candidate = null;

        Matcher quoted = MERCHANT_QUOTED.matcher(text);
        if (quoted.find()) candidate = quoted.group(1);

        if (candidate == null) {
            Matcher after = MERCHANT_AFTER.matcher(text);
            if (after.find()) candidate = after.group(1);
        }
        if (candidate == null || candidate.trim().length() < 2) {
            return fallback == null ? "" : fallback;
        }
        String cleaned = candidate.trim().replaceAll("\\s+", " ");
        // Strip trailing punctuation that the regex may have swallowed.
        cleaned = cleaned.replaceAll("[,.;:\\-\\s]+$", "");
        if (cleaned.length() < 2 || cleaned.length() > 48) {
            return fallback == null ? "" : fallback;
        }
        String lowered = cleaned.toLowerCase(Locale.ROOT);
        if (lowered.startsWith("kategori ") || lowered.startsWith("category ")) {
            // "di kategori Belanja" names a category, not a merchant.
            return fallback == null ? "" : fallback;
        }
        if (Money.normalize(cleaned) != null) {
            // A number is not a merchant name.
            return fallback == null ? "" : fallback;
        }
        return cleaned;
    }

    public static String reference(String text) {
        if (text == null) return null;
        Matcher matcher = REFERENCE.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static boolean containsAny(String haystack, String[] needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }
}
