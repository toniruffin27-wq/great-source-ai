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

    /** v1.0.8: Sev's llama-server is started with -c 2048 (SEV_CTX). Requests must fit it, with room for the reply. */
    public static final int DEFAULT_N_CTX = 2048;
    public static final int MAX_TOKENS = 256;
    public static final String PROPS_URL = "http://127.0.0.1:8081/props";

    /** n_ctx from llama-server's GET /props JSON, or 0 when it is not in there. */
    public static int parseNCtx(String propsJson) {
        if (propsJson == null) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"n_ctx\"\\s*:\\s*(\\d+)").matcher(propsJson);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    // v1.0.8: the one-tap brain pill on the chat screen maps onto the two existing switches.
    public static final String MODE_AUTO = "auto", MODE_ONLINE = "online", MODE_SEV = "sev";

    /** Always-use-Sev wins; else fallback on = Auto (online with Sev backup); else Online only. */
    public static String modeOf(boolean always, boolean fallback) {
        return always ? MODE_SEV : (fallback ? MODE_AUTO : MODE_ONLINE);
    }
    public static String nextMode(String mode) {
        return MODE_AUTO.equals(mode) ? MODE_ONLINE : (MODE_ONLINE.equals(mode) ? MODE_SEV : MODE_AUTO);
    }
    /** {always, fallback} switch values for a mode. Online only turns the backup off; Sev only keeps the backup switch as it was. */
    public static boolean[] switchesFor(String mode, boolean currentFallback) {
        if (MODE_SEV.equals(mode)) return new boolean[]{true, currentFallback};
        if (MODE_ONLINE.equals(mode)) return new boolean[]{false, false};
        return new boolean[]{false, true};
    }
    public static String pillLabel(String mode) { return MODE_SEV.equals(mode) ? "Sev only" : (MODE_ONLINE.equals(mode) ? "Online only" : "Auto"); }
    public static String pillExplain(String mode) {
        return MODE_SEV.equals(mode) ? "Sev only: every answer comes from Sev's brain on this tablet."
                : MODE_ONLINE.equals(mode) ? "Online only: the free online model answers; no switch to Sev."
                : "Auto: the free online model answers, and Sev's brain takes over when the limit runs out or you are offline.";
    }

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
        return decide(alwaysSev, fallbackOn, offline, privateMode, afterOnlineFailure, httpCode, errorMessage,
                sevReachable, localAvailable, alreadyTriedSev, alreadyTriedLocal, false);
    }

    /**
     * v1.0.8: same as above plus freeRetryDone: the one automatic retry on another free online model has already been
     * made (or there is none). An HTTP 400 is not a limit, so it only goes to Sev after that retry, and only when the
     * fallback switch is on. No decision ever answers Source.ONLINE once the online model was already tried.
     */
    public static Decision decide(boolean alwaysSev, boolean fallbackOn, boolean offline, boolean privateMode,
            boolean afterOnlineFailure, Integer httpCode, String errorMessage,
            boolean sevReachable, boolean localAvailable,
            boolean alreadyTriedSev, boolean alreadyTriedLocal, boolean freeRetryDone) {
        boolean limit = isOnlineLimit(httpCode, errorMessage, offline);
        boolean badRequestSpent = afterOnlineFailure && httpCode != null && httpCode == 400 && freeRetryDone;

        // Sev already failed this turn: the on-device engine is the only other brain; after that the caller shows the error.
        if (alreadyTriedSev && (alwaysSev || fallbackOn || privateMode)) {
            if (!alreadyTriedLocal && localAvailable) return Decision.of(Source.LOCAL);
            return Decision.none(START_SEV_MESSAGE);
        }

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
        } else if (offline || (afterOnlineFailure && (limit || badRequestSpent))) {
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
