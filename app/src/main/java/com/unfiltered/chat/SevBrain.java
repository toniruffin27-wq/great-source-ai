package com.unfiltered.chat;

import java.util.Locale;

/**
 * v1.0.7: decision logic for answering with Sev's brain on the tablet (llama-server in Termux)
 * when the online model hits its limit or the tablet is offline. Pure Java so unit tests can
 * cover it without Android. Great Source AI talks to Sev over HTTP only; the two apps share no code.
 */
public final class SevBrain {
    private SevBrain() {}

    public static final String HOST = "127.0.0.1";
    public static final int PORT = 8081;
    public static final String COMPLETIONS_URL = "http://127.0.0.1:8081/v1/chat/completions";
    public static final String HEALTH_URL = "http://127.0.0.1:8081/health";
    /** Model id sent to llama-server (it typically ignores this when one model is loaded). */
    public static final String WIRE_MODEL = "sev";
    /** Stored on the chat message and used as a forced-model token. */
    public static final String MODEL_ID = "sev/on-tablet";
    public static final String LABEL = "Sev on tablet";
    public static final String PREF_FALLBACK = "sevFallback";
    public static final String PREF_ALWAYS = "sevAlways";
    public static final boolean DEFAULT_FALLBACK = true;
    public static final boolean DEFAULT_ALWAYS = false;
    public static final String START_SEV_MESSAGE =
            "Sev's brain isn't running on this tablet. In Termux, run: sh ~/sev/sev-start";

    public enum Source { ONLINE, SEV, LOCAL, NONE }

    public static final class Decision {
        public final Source source;
        public final String message;
        public Decision(Source source, String message) {
            this.source = source;
            this.message = message;
        }
        public static Decision of(Source s) { return new Decision(s, null); }
        public static Decision none(String msg) { return new Decision(Source.NONE, msg); }
    }

    public static boolean isSevModel(String model) {
        if (model == null) return false;
        String m = model.trim();
        return MODEL_ID.equalsIgnoreCase(m) || LABEL.equalsIgnoreCase(m) || "sev".equalsIgnoreCase(m);
    }

    /**
     * True when the online model is unusable because of a limit, quota, payment requirement,
     * a free model being unavailable, or the tablet being offline.
     */
    public static boolean isOnlineLimit(Integer httpCode, String message, boolean offline) {
        if (offline) return true;
        if (httpCode != null && (httpCode == 429 || httpCode == 402)) return true;
        String m = message == null ? "" : message.toLowerCase(Locale.US);
        if (m.isEmpty()) return false;
        if (m.contains("rate limit") || m.contains("rate-limit") || m.contains("ratelimit")) return true;
        if (m.contains("quota")) return true;
        if (m.contains("payment required") || m.contains("payment-required") || m.contains("payment_required")) return true;
        if (m.contains("free-models-per-day") || m.contains("free models per day")) return true;
        if (m.contains("free model") && (m.contains("unavailable") || m.contains("not available")
                || m.contains("no endpoints") || m.contains("no endpoint") || m.contains("exhausted")))
            return true;
        if (m.contains("free models are unavailable") || m.contains("free model is unavailable")) return true;
        return false;
    }

    /**
     * Which brain should answer next.
     *
     * @param alwaysSev        Settings: "Always use Sev's brain"
     * @param fallbackOn       Settings: "Use Sev's brain when the online limit runs out" (default true)
     * @param offline          no internet
     * @param privateMode      Private mode (no cloud)
     * @param afterOnlineFailure the online model was already tried on this turn
     * @param httpCode         error code from that failure, or null
     * @param errorMessage     error text from that failure, or null
     * @param sevReachable     Sev's llama-server on 127.0.0.1:8081 accepted a connection
     * @param localAvailable   a downloaded on-device GSAI model is ready
     * @param alreadyTriedSev  this turn already attempted Sev
     * @param alreadyTriedLocal this turn already attempted the on-device engine
     */
    public static Decision decide(boolean alwaysSev, boolean fallbackOn, boolean offline, boolean privateMode,
            boolean afterOnlineFailure, Integer httpCode, String errorMessage,
            boolean sevReachable, boolean localAvailable,
            boolean alreadyTriedSev, boolean alreadyTriedLocal) {
        boolean limit = isOnlineLimit(httpCode, errorMessage, offline);

        boolean useTablet;
        if (alwaysSev) {
            useTablet = true;
        } else if (privateMode && !fallbackOn) {
            if (!alreadyTriedLocal && localAvailable) return Decision.of(Source.LOCAL);
            return Decision.none("Private mode is on: only the on-device model can answer.");
        } else if (privateMode) {
            useTablet = true;
        } else if (!fallbackOn) {
            useTablet = false;
        } else if (offline || (afterOnlineFailure && limit)) {
            useTablet = true;
        } else {
            useTablet = false;
        }

        if (!useTablet) {
            if (!afterOnlineFailure) return Decision.of(Source.ONLINE);
            return Decision.none(null); // caller shows the usual online error / other free-model fallback
        }

        if (!alreadyTriedSev && sevReachable) return Decision.of(Source.SEV);
        if (!alreadyTriedLocal && localAvailable) return Decision.of(Source.LOCAL);
        return Decision.none(START_SEV_MESSAGE);
    }

    /** Cleartext to 127.0.0.1 only (no localhost hostname, no other IPs). */
    public static boolean isLoopbackCleartextUrl(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.US);
        if (u.startsWith("http://127.0.0.1/") || u.equals("http://127.0.0.1")) return true;
        if (u.startsWith("http://127.0.0.1:")) return true;
        return false;
    }
}
