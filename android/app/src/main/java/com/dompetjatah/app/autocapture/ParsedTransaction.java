package com.dompetjatah.app.autocapture;

import java.util.LinkedHashMap;
import java.util.Map;

/** Result of parsing one notification. Immutable. */
public final class ParsedTransaction {

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public final long amount;
    public final String type;
    public final String merchant;
    public final String currency;
    /** 0..100. Never treat a low-confidence parse as certain. */
    public final int confidence;
    public final String parserName;
    public final int parserVersion;
    /** Provider-supplied transaction reference when the notification includes one. */
    public final String reference;

    public ParsedTransaction(long amount, String type, String merchant, int confidence,
                             String parserName, int parserVersion, String reference) {
        this.amount = amount;
        this.type = type;
        this.merchant = merchant == null ? "" : merchant.trim();
        this.currency = "IDR";
        this.confidence = confidence;
        this.parserName = parserName;
        this.parserVersion = parserVersion;
        this.reference = reference;
    }

    public boolean isValid() {
        return amount > 0
                && (TYPE_INCOME.equals(type) || TYPE_EXPENSE.equals(type))
                && confidence > 0;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("amount", amount);
        map.put("type", type);
        map.put("merchant", merchant);
        map.put("currency", currency);
        map.put("confidence", confidence);
        map.put("parserName", parserName);
        map.put("parserVersion", parserVersion);
        map.put("reference", reference);
        return map;
    }
}
