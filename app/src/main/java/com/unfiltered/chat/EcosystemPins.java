package com.unfiltered.chat;

import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * v1.0.16 Source ecosystem signing-certificate pins (pure Java, unit-tested). Same table as SEVZ's
 * EcosystemAuthBroker.PINNED: SEVZ and Great Source AI share the release key 74e8ddb4...0683 (so the signature-level
 * com.sourceai.permission.ECOSYSTEM_AUTH is granted between them), SourceBots keeps its own key f449f737...cc18 and is
 * trusted by exact pin. Great Source AI checks SEVZ's pin BEFORE binding its auth broker, so a look-alike app with the
 * same package name but another key is never handed memories.
 */
final class EcosystemPins {
    private EcosystemPins() {}

    static final String CERT_SHARED = "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683";
    static final String CERT_SOURCEBOTS = "f449f737e0f64ec420e78c5b722640538e6855b3f8656b5958669f987cefcc18";
    static final String SEVZ = "com.sourceai.sevz", GSAI = "com.unfiltered.chat", SOURCEBOTS = "com.sourcebots.app", SOURCEHUB = "com.source.hub", SOURCEMUSIC = "com.sourcemusic.app";
    static final String AUTH_ACTION = "com.sourceai.action.ECOSYSTEM_AUTH";
    static final String AUTH_DESCRIPTOR = "com.sourceai.sevz.IEcosystemAuth";
    static final String AUTH_PERMISSION = "com.sourceai.permission.ECOSYSTEM_AUTH";

    static final Map<String, String> PINNED;
    static {
        Map<String, String> m = new HashMap<>();
        m.put(SEVZ, CERT_SHARED); m.put(GSAI, CERT_SHARED); m.put(SOURCEHUB, CERT_SHARED); m.put(SOURCEBOTS, CERT_SHARED); m.put(SOURCEMUSIC, CERT_SHARED);
        PINNED = Collections.unmodifiableMap(m);
    }

    static boolean pinned(String pkg, String sha256Hex) {
        if (pkg == null || sha256Hex == null) return false;
        String got = sha256Hex.toLowerCase(Locale.US).replace(":", "");
        String want = PINNED.get(pkg);
        if (want != null && want.equals(got)) return true;
        return SOURCEBOTS.equals(pkg) && (CERT_SHARED.equals(got) || CERT_SOURCEBOTS.equals(got));
    }

    /** True when the signature-level permission is grantable between the two packages (same key). */
    static boolean sameKey(String a, String b) { String x = PINNED.get(a), y = PINNED.get(b); return x != null && x.equals(y); }

    static String sha256Hex(byte[] der) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(der);
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(Locale.US, "%02x", x));
            return b.toString();
        } catch (Exception e) { return ""; }
    }
}
