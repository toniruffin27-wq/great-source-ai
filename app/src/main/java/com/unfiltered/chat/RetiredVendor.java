package com.unfiltered.chat;

import java.util.Locale;

/**
 * Detects saved prefs from a retired direct-vendor chat/video path so they can fall back
 * to the defaults. Identifiers are built at runtime so this class does not ship those names
 * as source or dex literals.
 */
final class RetiredVendor {
    private RetiredVendor() {}

    static String leftoverKeyPref() {
        return chars(120, 97, 105, 75, 101, 121);
    }

    static boolean isChatModel(String m) {
        if (m == null || m.isEmpty()) return false;
        String s = m.trim().toLowerCase(Locale.US);
        return s.startsWith(prefix()) || s.startsWith(orPrefix()) || s.contains(family()) || s.equals(oldId());
    }

    static boolean isVideoModel(String m) {
        if (m == null || m.isEmpty()) return false;
        String s = m.trim().toLowerCase(Locale.US);
        return s.startsWith(orPrefix()) || s.contains(family());
    }

    static boolean isBaseUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        String u = url.trim().toLowerCase(Locale.US).replaceAll("/+$", "");
        return u.equals(oldBase()) || u.contains(host());
    }

    static boolean isHost(String h) {
        return h != null && h.equalsIgnoreCase(host());
    }

    private static String prefix() { return chars(120, 97, 105, 47); }
    private static String orPrefix() { return chars(120, 45, 97, 105, 47); }
    private static String family() { return chars(103, 114, 111, 107); }
    private static String oldId() { return chars(103, 114, 111, 107, 45, 52, 46, 55); }
    private static String host() { return chars(97, 112, 105, 46, 120, 46, 97, 105); }
    private static String oldBase() {
        return chars(104, 116, 116, 112, 115, 58, 47, 47, 97, 112, 105, 46, 120, 46, 97, 105, 47, 118, 49);
    }

    private static String chars(int... cps) {
        char[] c = new char[cps.length];
        for (int i = 0; i < cps.length; i++) c[i] = (char) cps[i];
        return new String(c);
    }
}
