package com.dompetjatah.app.autocapture;

import java.util.LinkedHashMap;
import java.util.Map;

/** One unconfirmed capture. Not a financial record until the user accepts it. */
public final class PendingTransaction {

    public final String id;
    public final String sourcePackage;
    public final long amount;
    public final String type;
    public final String merchant;
    public final String suggestedCategory;
    public final long postedAt;
    public final String status;
    public final int confidence;
    public final String parserName;
    public final int parserVersion;
    public final boolean possibleDuplicate;
    public final String duplicateGroupId;
    public final long createdAt;

    public PendingTransaction(String id, String sourcePackage, long amount, String type,
                              String merchant, String suggestedCategory, long postedAt,
                              String status, int confidence, String parserName,
                              int parserVersion, boolean possibleDuplicate,
                              String duplicateGroupId, long createdAt) {
        this.id = id;
        this.sourcePackage = sourcePackage;
        this.amount = amount;
        this.type = type;
        this.merchant = merchant;
        this.suggestedCategory = suggestedCategory;
        this.postedAt = postedAt;
        this.status = status;
        this.confidence = confidence;
        this.parserName = parserName;
        this.parserVersion = parserVersion;
        this.possibleDuplicate = possibleDuplicate;
        this.duplicateGroupId = duplicateGroupId;
        this.createdAt = createdAt;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("sourcePackage", sourcePackage);
        map.put("sourceLabel", com.dompetjatah.app.autocapture.parsers.ParserRegistry.labelFor(sourcePackage));
        map.put("amount", amount);
        map.put("type", type);
        map.put("merchant", merchant);
        map.put("suggestedCategory", suggestedCategory);
        map.put("postedAt", postedAt);
        map.put("status", status);
        map.put("confidence", confidence);
        map.put("parserName", parserName);
        map.put("parserVersion", parserVersion);
        map.put("possibleDuplicate", possibleDuplicate);
        map.put("duplicateGroupId", duplicateGroupId);
        map.put("createdAt", createdAt);
        return map;
    }
}
