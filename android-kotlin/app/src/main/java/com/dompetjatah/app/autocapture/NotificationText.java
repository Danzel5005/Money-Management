package com.dompetjatah.app.autocapture;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Joins the text fields of one notification, which usually repeat each other. */
final class NotificationText {

    private NotificationText() {
    }

    static String title(String title, String titleBig) {
        List<String> parts = new ArrayList<>();
        add(parts, title, new HashSet<>());
        add(parts, titleBig, amounts(title));
        return String.join(" ", parts);
    }

    static String body(String bigText, String text, List<String> lines) {
        List<String> parts = new ArrayList<>();
        add(parts, bigText, new HashSet<>());
        add(parts, text, amounts(bigText));
        // Compared with the main text only: when the lines are all there is, several
        // amounts must stay visible so the parser refuses instead of picking one.
        Set<Long> main = amounts(String.join("\n", parts));
        for (String line : lines) add(parts, line, main);
        return String.join("\n", parts);
    }

    /**
     * Another amount than the main text has is another transaction (InboxStyle keeps
     * earlier ones as lines), so joining it would make the current one ambiguous.
     */
    private static void add(List<String> parts, String value, Set<Long> mainAmounts) {
        String part = value == null ? "" : value.trim();
        if (part.isEmpty()) return;
        String normalized = TextRules.normalize(part);
        for (int i = 0; i < parts.size(); i++) {
            String existing = TextRules.normalize(parts.get(i));
            if (existing.contains(normalized)) return;
            if (normalized.contains(existing)) {
                parts.set(i, part);
                return;
            }
        }
        if (!mainAmounts.isEmpty() && !mainAmounts.containsAll(amounts(part))) return;
        parts.add(part);
    }

    private static Set<Long> amounts(String text) {
        Set<Long> found = new HashSet<>();
        for (Money.Amount amount : Money.findAll(text)) found.add(amount.rupiah);
        return found;
    }
}
