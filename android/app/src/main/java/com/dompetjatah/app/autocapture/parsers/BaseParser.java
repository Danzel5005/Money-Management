package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.Money;
import com.dompetjatah.app.autocapture.ParsedTransaction;
import com.dompetjatah.app.autocapture.TextRules;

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
    public ParsedTransaction parse(String title, String text) {
        String body = text == null ? "" : text;
        String heading = title == null ? "" : title;
        String combined = heading + " " + body;

        if (TextRules.exclusion(heading, body) != TextRules.Exclusion.NONE) return null;

        String type = classifyWithExtras(combined);
        if (type == null) return null;

        Money.Amount amount = Money.pickPrimary(combined);
        if (amount == null) return null;

        String merchant = TextRules.merchant(body, displayName());
        int confidence = score(amount, combined, merchant);

        return new ParsedTransaction(
                amount.rupiah,
                type,
                merchant,
                confidence,
                getClass().getSimpleName(),
                version(),
                TextRules.reference(combined));
    }

    private String classifyWithExtras(String combined) {
        String base = TextRules.classify(combined);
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
     * Confidence that the parsed row is correct. A provider-specific parser that
     * matched its own vocabulary scores higher than the generic fallback.
     */
    private int score(Money.Amount amount, String combined, String merchant) {
        int confidence = amount.score;
        if (!(this instanceof GenericParser)) confidence += 10;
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
