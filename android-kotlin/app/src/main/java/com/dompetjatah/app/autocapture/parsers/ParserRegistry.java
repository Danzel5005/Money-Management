package com.dompetjatah.app.autocapture.parsers;

import com.dompetjatah.app.autocapture.ParsedTransaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps a verified package name to its parser.
 *
 * Only verified packages are registered. Adding a provider means: verify the
 * package on Google Play, write a parser, add fixtures, then add it here.
 */
public final class ParserRegistry {

    /** A supported provider as exposed to the UI. */
    public static final class Provider {
        public final String packageName;
        public final String label;
        public final int parserVersion;

        Provider(String packageName, String label, int parserVersion) {
            this.packageName = packageName;
            this.label = label;
            this.parserVersion = parserVersion;
        }
    }

    private static final Map<String, NotificationParser> BY_PACKAGE;
    private static final List<Provider> PROVIDERS;

    static {
        List<NotificationParser> parsers = new ArrayList<>();
        parsers.add(new GoPayParser());
        parsers.add(new OvoParser());
        parsers.add(new DanaParser());
        parsers.add(new ShopeePayParser());
        parsers.add(new BcaParser());
        parsers.add(new MyBcaParser());
        parsers.add(new LivinParser());
        parsers.add(new BrimoParser());
        parsers.add(new JagoParser());

        Map<String, NotificationParser> byPackage = new LinkedHashMap<>();
        List<Provider> providers = new ArrayList<>();
        for (NotificationParser parser : parsers) {
            byPackage.put(parser.packageName(), parser);
            providers.add(new Provider(parser.packageName(), parser.displayName(), parser.version()));
        }
        BY_PACKAGE = Collections.unmodifiableMap(byPackage);
        PROVIDERS = Collections.unmodifiableList(providers);
    }

    private ParserRegistry() {
    }

    /** Every verified provider, in display order. */
    public static List<Provider> providers() {
        return PROVIDERS;
    }

    public static boolean isSupported(String packageName) {
        return packageName != null && BY_PACKAGE.containsKey(packageName);
    }

    public static String labelFor(String packageName) {
        NotificationParser parser = packageName == null ? null : BY_PACKAGE.get(packageName);
        return parser == null ? (packageName == null ? "" : packageName) : parser.displayName();
    }

    /**
     * Parses with the provider parser. Its refusal is final: a second, laxer attempt
     * would undo rules such as the BCA digest check. Unknown packages are never parsed.
     */
    public static ParsedTransaction parse(String packageName, String title, String text) {
        NotificationParser parser = packageName == null ? null : BY_PACKAGE.get(packageName);
        if (parser == null) return null;
        ParsedTransaction result = parser.parse(title, text);
        return result != null && result.isValid() ? result : null;
    }
}
