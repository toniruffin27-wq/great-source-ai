package com.unfiltered.chat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Streamline SSO contract shared with Sevz and SourceBots: one unlock per process session, then
 * scoped HMAC trust tokens for routine cross-app calls (no re-prompt). Destructive or external-send
 * scopes still need exactly one confirm. Tokens live as long as the unlocked session; lock or a new
 * process invalidates them (new session key).
 * Format: appId|scopes(comma)|sessionId|hexHmac
 */
public final class TrustTokens {
    public static final Set<String> ROUTINE = new HashSet<>(Arrays.asList(
            "bots:read", "bots:invoke", "chat:stream", "memory:read", "memory:write", "files:read", "smart_home:read", "status:read"));
    public static final Set<String> CONFIRM_ONCE = new HashSet<>(Arrays.asList(
            "send:external", "data:delete", "smart_home:act", "money:spend", "bots:create"));
    public static final Set<String> TRUSTED_APPS = new HashSet<>(Arrays.asList("sevz", "sourcebots", "greatsourceai"));

    private final byte[] key;
    private final String sessionId;
    public TrustTokens(byte[] sessionKey, String sessionId) { this.key = sessionKey.clone(); this.sessionId = sessionId; }

    public String mint(String appId, Set<String> scopes, boolean sessionUnlocked) {
        if (!sessionUnlocked) throw new IllegalStateException("locked");
        if (!TRUSTED_APPS.contains(appId)) throw new IllegalArgumentException("unknown app");
        String sc = String.join(",", new java.util.TreeSet<>(scopes));
        String body = appId + "|" + sc + "|" + sessionId;
        return body + "|" + hmac(body);
    }

    /** OK = run now; CONFIRM = ask Kate once; DENY = bad token, wrong session, or scope not granted. */
    public enum Verdict { OK, CONFIRM, DENY }

    public Verdict check(String token, String scope, boolean sessionUnlocked) {
        if (!sessionUnlocked || token == null) return Verdict.DENY;
        String[] p = token.split("\\|", -1);
        if (p.length != 4) return Verdict.DENY;
        String body = p[0] + "|" + p[1] + "|" + p[2];
        if (!constEq(hmac(body), p[3])) return Verdict.DENY;
        if (!sessionId.equals(p[2])) return Verdict.DENY;
        if (!Arrays.asList(p[1].split(",")).contains(scope)) return Verdict.DENY;
        if (CONFIRM_ONCE.contains(scope)) return Verdict.CONFIRM;
        return ROUTINE.contains(scope) ? Verdict.OK : Verdict.DENY;
    }

    private String hmac(String s) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] d = m.doFinal(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    private static boolean constEq(String a, String b) {
        if (a.length() != b.length()) return false;
        int r = 0; for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }
}
