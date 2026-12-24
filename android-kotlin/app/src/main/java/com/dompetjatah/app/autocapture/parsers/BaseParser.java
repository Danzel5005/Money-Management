package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.CaptureReason;
import com.dompetjatah.app.autocapture.Money;
import com.dompetjatah.app.autocapture.ParseResult;
import com.dompetjatah.app.autocapture.ParsedTransaction;
import com.dompetjatah.app.autocapture.TextRules;

import java.util.List;

/**
 * Shared parsing pipeline. Provider parsers only supply their package, label and
 * any extra vocabulary, so the currency / classification / exclusion rules exist
 * in exactly one place.
 */
public abstract class BaseParser implements NotificationParser {

    /** Extra phrases that imply money coming in, on top of the shared list. */
    protected String extraIncome() {
        return "";
    }

    /** Extra phrases that imply money going out, on top of the shared list. */
    protected String extraExpense() {
        return "";
    }

    @Override
    public ParseResult parse(String title, String text) {
        String body = text == null ? "" : text;
        String heading = title == null ? "" : title;
        String combined = TextRules.join(heading, body);

        if (combined.trim().isEmpty()) return ParseResult.refused(CaptureReason.EMPTY_TEXT);
        CaptureReason exclusion = TextRules.exclusion(heading, body);
        if (exclusion != null) return ParseResult.refused(exclusion);

        List<Money.Amount> amounts = Money.mainAmounts(combined);
        if (amounts.isEmpty()) return ParseResult.refused(CaptureReason.NO_AMOUNT);
        if (amounts.size() > 1) return ParseResult.refused(CaptureReason.AMBIGUOUS_AMOUNT);
        Money.Amount amount = amounts.get(0);

        String type = classifyWithExtras(combined, amount);
        if (type == null) return ParseResult.refused(CaptureReason.NO_DIRECTION);

        String merchant = TextRules.merchant(body, displayName());
        int confidence = score(amount, combined, merchant);

        return ParseResult.of(new ParsedTransaction(
                amount.rupiah,
                type,
                merchant,
                confidence,
                getClass().getSimpleName(),
                version(),
                TextRules.reference(combined)));
    }

    private String classifyWithExtras(String combined, Money.Amount amount) {
        String base = TextRules.classify(combined, amount);
        if (base != null) return base;

        String lower = TextRules.normalize(combined);
        String income = TextRules.normalize(extraIncome());
        String expense = TextRules.normalize(extraExpense());
        boolean matchesIncome = !income.isEmpty() && containsAny(lower, income);
        boolean matchesExpense = !expense.isEmpty() && containsAny(lower, expense);
        if (matchesIncome && !matchesExpense) return ParsedTransaction.TYPE_INCOME;
        if (matchesExpense && !matchesIncome) return ParsedTransaction.TYPE_EXPENSE;
        return null;
    }

    /**
     * Confidence that the parsed row is correct.
     */
    private int score(Money.Amount amount, String combined, String merchant) {
        int confidence = amount.score + 10;
        if (merchant != null && !merchant.isEmpty() && !merchant.equals(displayName())) {
            confidence += 5;
        }
        if (TextRules.reference(combined) != null) confidence += 5;
        return Math.max(1, Math.min(confidence, 99));
    }

    private static boolean containsAny(String haystack, String commaSeparated) {
        for (String needle : commaSeparated.split("\\|")) {
            String trimmed = needle.trim();
            if (!trimmed.isEmpty() && haystack.contains(trimmed)) return true;
        }
        return false;
    }
}
