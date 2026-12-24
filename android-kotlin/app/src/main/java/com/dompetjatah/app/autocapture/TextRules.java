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

    /** Money coming back. Decides on its own: the text also names the old payment. */
    private static final String[] REFUND_MARKERS = {
            "refund", "pengembalian dana", "dikembalikan",
    };

    /** Says that something was received, but not by whom: "ke X telah diterima". */
    private static final String[] RECEIVED_MARKERS = {
            "dana diterima", "pembayaran diterima", "berhasil diterima", "telah diterima",
            "payment received", "funds received",
    };

    private static final String[] INCOME_MARKERS = {
            "transfer masuk", "dana masuk", "uang masuk",
            "kamu menerima", "anda menerima", "diterima dari",
            "menerima transfer", "masuk sebesar",
            "kredit masuk", "cashback masuk",
            "top up berhasil", "isi saldo berhasil", "pengisian berhasil",
            "saldo bertambah", "berhasil ditambahkan",
            // English
            "you received", "money received", "received from",
            "incoming transfer", "transfer received", "has been credited",
            "was credited", "credited to your", "top up successful", "top-up successful",
    };

    private static final String[] EXPENSE_MARKERS = {
            "pembayaran berhasil", "pembayaran kamu", "pembayaran anda",
            "transfer keluar", "berhasil ditransfer", "berhasil dikirim",
            "transfer berhasil", "transfer dana berhasil",
            "pembelian", "berhasil dibayar", "terpotong",
            "telah dibayar", "keluar sebesar", "dana keluar", "uang keluar",
            "tarik tunai", "penarikan",
            "pembayaran ke", "pembayaran di ", "transfer ke", "dikirim ke", "dibayarkan", "pembayaran tagihan",
            // English
            "payment successful", "successful payment", "payment of", "payment to",
            "you paid", "paid to", "paid at", "purchase", "transfer successful",
            "successful transfer", "successfully transferred", "you have transferred",
            "you transferred", "you sent", "sent to", "transferred to", "withdrawal",
    };

    /** A payment method or a fee. Means expense only when nothing says income. */
    private static final String[] WEAK_EXPENSE_MARKERS = {
            "debit", "qris", "biaya admin", "biaya transfer",
            "card transaction", "admin fee", "transfer fee", "qr payment",
    };

    /** The user's own side, which says nothing about the counterparty. */
    private static final String OWN_SIDE =
            "(?!(?:saldo|kantong|dompet|akun|your|gopay|ovo|dana|shopeepay)\\b"
                    + "|(?:rekening|rek)\\s+(?:\\w+\\s+)?(?:kamu|anda)\\b)";
    private static final Pattern TO = Pattern.compile("\\b(?:ke|kepada|to)\\s+" + OWN_SIDE);
    private static final Pattern FROM = Pattern.compile("\\b(?:dari|from)\\s+" + OWN_SIDE);

    /** "Kode transaksi 123456" identifies a payment; any other code may be a secret. */
    private static final Pattern SECRET_CODE = Pattern.compile(
            "\\bkode\\b(?!\\s+(?:transaksi|referensi|ref|pembayaran|bayar|booking|pemesanan|pesanan"
                    + "|invoice|struk|resi|unik|promo|voucher)\\b)");
    private static final Pattern KEEP_SECRET = Pattern.compile(
            "\\bjangan (?:di)?(?:bagikan|berikan|beritahu|sebarkan)|\\brahasia");

    // Proof that a transaction is finished: action, figure and outcome close together.
    private static final Pattern ACTION = Pattern.compile(
            "\\b(?:pembayaran|membayar|bayar|dibayar|transfer|ditransfer|top[ -]?up|topup|isi saldo"
                    + "|pengisian|pembelian|transaksi|tarik tunai|penarikan|terpotong|didebit|dikirim"
                    + "|diterima|menerima|dana masuk|payment|paid|purchase|transferred|received)\\b");
    private static final Pattern OUTCOME = Pattern.compile(
            "(?<!tidak )(?<!belum )\\b(?:berhasil|sukses|selesai|telah|sudah|terpotong|didebit|diterima"
                    + "|kamu membayar|kamu menerima|successful|successfully|completed|received)\\b");
    /** Conditions and invitations: what follows has not happened. */
    private static final Pattern NOT_DONE = Pattern.compile(
            "\\b(?:jika|kalau|apabila|bila|setiap|setelah|minimal|minimum|min|maksimal|hingga|sampai"
                    + "|dapatkan|klaim|nikmati|ayo|yuk|if|when|every|after|get)\\b|\\?");
    private static final String FIGURE = "\u00A4";

    /** End of a sentence. The dot of "Rp. 25.000" or "PT. Maju" does not end one. */
    private static final Pattern SENTENCE_END = Pattern.compile(
            "(?i)(?<!\\brp|\\bidr|\\bno|\\bpt|\\bcv|\\bmin|\\bmax)[.!?;](?=\\s|$)|\\n");

    private static final Pattern REFERENCE = Pattern.compile(
            "(?i)(?:ref(?:erensi)?|no\\.?\\s*transaksi|nomor transaksi|trx id|id transaksi)\\s*[:#]?\\s*([A-Za-z0-9\\-]{4,32})");

    private static final Pattern MERCHANT_AFTER = Pattern.compile(
            "(?i)\\b(?:di|ke|dari|kepada|at|to|from)\\s+([A-Z0-9][\\w&.'\\- ]{2,40}?)(?=\\s*(?:,|\\.|;|\\(|\\n|$)"
                    + "|\\s+(?:rp|idr|(?:sebesar|senilai|sejumlah|tanggal|pada|dengan|berhasil|sukses|telah"
                    + "|sudah|diterima|untuk|menggunakan|ke|dari|ref|was|has|on|via|successful)\\b))");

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

        // A code-shaped number next to "kode" is an OTP even without an exact marker.
        if (combined.matches(".*\\b\\d{4,8}\\b.*") && (SECRET_CODE.matcher(combined).find()
                || (combined.contains("kode") && KEEP_SECRET.matcher(combined).find()))) {
            return Exclusion.OTP;
        }
        if (containsAny(combined, PROMO_MARKERS) && !isFinished(join(title, text))) {
            return Exclusion.PROMO;
        }
        return Exclusion.NONE;
    }

    /** Title and body as one text; the title leads into the first sentence. */
    public static String join(String title, String text) {
        String heading = title == null ? "" : title.trim().replaceAll("[.!?;]+$", "");
        return heading + " " + (text == null ? "" : text);
    }

    /**
     * Whether one sentence proves a finished transaction. Used only to let a real
     * payment through that also mentions a promotion.
     */
    private static boolean isFinished(String text) {
        for (Money.Amount amount : Money.mainAmounts(text)) {
            int from = sentenceStart(text, amount.start);
            String sentence = normalize(text.substring(from, amount.start) + FIGURE
                    + text.substring(amount.end, sentenceEnd(text, amount.end)));
            Matcher action = ACTION.matcher(sentence);
            Matcher outcome = OUTCOME.matcher(sentence);
            if (!action.find() || !outcome.find()) continue;
            int proofEnd = Math.max(sentence.indexOf(FIGURE) + 1,
                    Math.max(action.end(), outcome.end()));
            String proof = sentence.substring(0, proofEnd);
            if (!containsAny(proof, PROMO_MARKERS) && !NOT_DONE.matcher(proof).find()
                    && !sentence.endsWith("?")) {
                return true;
            }
        }
        return false;
    }

    static int sentenceStart(String text, int index) {
        int start = 0;
        Matcher matcher = SENTENCE_END.matcher(text);
        while (matcher.find() && matcher.start() < index) start = matcher.end();
        return start;
    }

    private static int sentenceEnd(String text, int index) {
        Matcher matcher = SENTENCE_END.matcher(text);
        return matcher.find(index) ? matcher.end() : text.length();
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
        if (containsAny(value, REFUND_MARKERS)) return ParsedTransaction.TYPE_INCOME;

        boolean income = containsAny(value, INCOME_MARKERS);
        boolean received = containsAny(value, RECEIVED_MARKERS);
        boolean expense = containsAny(value, EXPENSE_MARKERS);
        boolean to = TO.matcher(value).find();
        boolean from = FROM.matcher(value).find();

        if (income) {
            if (!expense || (from && !to)) return ParsedTransaction.TYPE_INCOME;
            return null;
        }
        if (received) {
            // "ke Toko Maju telah diterima" was received by the shop.
            if (to && !from) return ParsedTransaction.TYPE_EXPENSE;
            if (from && !to) return ParsedTransaction.TYPE_INCOME;
            return expense || to ? null : ParsedTransaction.TYPE_INCOME;
        }
        if (expense || containsAny(value, WEAK_EXPENSE_MARKERS)) {
            return ParsedTransaction.TYPE_EXPENSE;
        }
        return null;
    }

    /**
     * Direction of the sentence that holds the amount. Other sentences ("Refund
     * maksimal 7 hari") only count when that one says nothing about direction.
     */
    public static String classify(String text, Money.Amount amount) {
        String sentence = text.substring(sentenceStart(text, amount.start),
                sentenceEnd(text, amount.end));
        String value = stripAmounts(normalize(sentence));
        boolean decides = containsAny(value, REFUND_MARKERS) || containsAny(value, INCOME_MARKERS)
                || containsAny(value, RECEIVED_MARKERS) || containsAny(value, EXPENSE_MARKERS)
                || containsAny(value, WEAK_EXPENSE_MARKERS);
        return classify(decides ? sentence : text);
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
