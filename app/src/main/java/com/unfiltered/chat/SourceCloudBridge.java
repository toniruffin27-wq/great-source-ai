package com.unfiltered.chat;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * v1.0.19: zero-paste Source Cloud AI Bridge. Kate's OpenRouter access lives only as an encrypted Cloudflare
 * Workers secret on the bridge; the app sends the same app-scoped bridge client header SourceHub v2.1.1 uses.
 * No personal API key is stored in this app. A key Kate types in Settings still overrides the bridge.
 */
public final class SourceCloudBridge {
    private SourceCloudBridge() {}

    public static final String BRIDGE_URL = "https://sourcehub-bridge.sourcehub-kate.workers.dev";
    public static final String BRIDGE_HOST = "sourcehub-bridge.sourcehub-kate.workers.dev";
    public static final String CHAT_URL = BRIDGE_URL + "/ai/chat";
    public static final String IMAGINE_URL = BRIDGE_URL + "/ai/imagine";
    public static final String VOICE_URL = BRIDGE_URL + "/ai/voice-turn";
    public static final String CLIENT_HEADER = "X-SourceHub-Client";
    static final String CLIENT_VALUE = "shb_c54c5d6f17cd78983d25ba82678f6a8256f99bec02e2dd24";

    public static final String CONNECTED = "Connected automatically via Source Cloud AI Bridge (no pasting needed)";

    public static final String ONEAI_BASE = "https://api.oneaiapikey.com/v1";
    public static final String ONEAI_HOST = "api.oneaiapikey.com";
    public static final String ONEAI_PREF = "oneAiKey";
    public static final String ONEAI_NOT_CONNECTED =
            "This One AI API Key model isn't connected yet: no One AI API Key is set up on the Source Cloud AI Bridge. "
            + "Pick any model under \"Source Cloud\" and it answers right away, with no pasting.";

    /** Bridge models live-verified (HTTP 200, streaming) on the bridge on Dec 19, 2026. */
    public static final String DEFAULT_MODEL = "openai/gpt-4o-mini";
    /** v1.0.21: frontier option Kate asked for. Live-verified Dec 19, 2026 on the bridge (HTTP 200, streaming).
     *  the older frontier ids are deprecated (404), so 4.7 is the frontier id that answers. */
    public static final String FRONTIER_MODEL = "x-ai/grok-4.7";
    public static final String[] BRIDGE_MODELS = {
            "openai/gpt-4o-mini",
            "cognitivecomputations/dolphin-mistral-24b-venice-edition",
            "anthropic/claude-haiku-4.5",
            "google/gemini-2.5-flash-lite",
            "deepseek/deepseek-chat",
            "meta-llama/llama-3.3-70b-instruct",
            "qwen/qwen-2.5-72b-instruct",
            FRONTIER_MODEL};
    public static final String[] BRIDGE_LABELS = {
            "Source Cloud \u2014 GPT-4o Mini (Live Default)",
            "Source Cloud \u2014 Dolphin Mistral 24B Venice (Uncensored \u00b7 Live)",
            "Source Cloud \u2014 Claude Haiku 4.5 (Live)",
            "Source Cloud \u2014 Gemini 2.5 Flash Lite (Live)",
            "Source Cloud \u2014 DeepSeek Chat (Live)",
            "Source Cloud \u2014 Llama 3.3 70B (Live)",
            "Source Cloud \u2014 Qwen 2.5 72B (Live)",
            "Source Cloud \u2014 Grok 4.7 (Frontier \u00b7 Bridged \u00b7 Live)"};

    public static final String[] ONEAI_UNCENSORED = {
            "deepseek-v4.1-flash-1214-uncensored:free",
            "deepseek-v4.1-flash-uncensored:free",
            "dealignai/glm-5.3-flash-uncensored:free",
            "dealignai/glm-5.3-uncensored:free",
            "qwen4-35b-uncensored:free"};
    public static final String[] ONEAI_ALL = {
            "deepseek-v4.1-flash-1017-ultrafast:free",
            "step-5:free",
            "amazon-ergo-1.0:free",
            "agnes-3.0-flash:free",
            "deepseek-v4-flash-0731-1:free",
            "gpt-6-luna:free",
            "nemotron-3-5-lightning-1:free",
            "nemotron-3-nano-omni-30b-a3b-reasoning-1:free",
            "nemotron-3.5-super-vl-2:free",
            "nemotron-3.5-super-vl:free",
            "nvidia-nemotron-3-ultra-550b-a55b-1:free",
            "nvidia-nemotron-3-ultra-550b-a55b-3:free",
            "qwen/qwen3.8-27b:free",
            "qwen/qwen4-35b-a3b:free"};

    /** Old v1.0.18 built-ins that no longer answer (broken / retired / rate-limited on Dec 19, 2026). */
    static final Set<String> RETIRED_DEFAULTS = new LinkedHashSet<>(Arrays.asList(
            "auto/smartest-free",
            "nvidia/nemotron-3-ultra-550b-a55b:free",
            "google/gemma-4-31b-it:free",
            "thinkingmachines/inkling-2-small:free"));

    /** Output cap sent on bridge requests: without it some models reserve their full output and fail with 402 on a low balance. */
    public static final int BRIDGE_MAX_TOKENS = 4000;

    public static boolean isOneAiModel(String m) {
        if (m == null) return false;
        for (String s : ONEAI_UNCENSORED) if (s.equals(m)) return true;
        for (String s : ONEAI_ALL) if (s.equals(m)) return true;
        return false;
    }

    public static boolean isBridgeModel(String m) {
        if (m == null) return false;
        for (String s : BRIDGE_MODELS) if (s.equals(m)) return true;
        return false;
    }

    public static boolean isBridgeUrl(String url) {
        return url != null && url.toLowerCase(java.util.Locale.US).startsWith("https://" + BRIDGE_HOST);
    }

    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    /** Saved choice after the v1.0.19 upgrade: empty or a retired v1.0.18 default becomes GPT-4o Mini. */
    public static String migrateChoice(String saved) {
        if (blank(saved) || RETIRED_DEFAULTS.contains(saved.trim())) return DEFAULT_MODEL;
        return saved.trim();
    }

    /** Where one chat request goes. */
    public static final class Route {
        public final String url;
        /** Bearer key to send, or null (bridge requests send the bridge header instead). */
        public final String bearer;
        public final boolean bridge;
        public final boolean oneAiDirect;
        Route(String url, String bearer, boolean bridge, boolean oneAiDirect) {
            this.url = url; this.bearer = bearer; this.bridge = bridge; this.oneAiDirect = oneAiDirect;
        }
    }

    static String completions(String base) {
        String b = base == null ? "" : base.trim().replaceAll("/+$", "");
        return b.endsWith("/chat/completions") ? b : b + "/chat/completions";
    }

    /**
     * @param model     the concrete model id
     * @param savedBase Settings "Base URL"
     * @param savedKey  Settings "API key" (custom override; blank = use the bridge)
     * @param oneAiKey  Settings "One AI API Key" (optional)
     */
    public static Route route(String model, String savedBase, String savedKey, String oneAiKey) {
        if (isOneAiModel(model)) {
            if (!blank(oneAiKey)) return new Route(completions(ONEAI_BASE), oneAiKey.trim(), false, true);
            return new Route(CHAT_URL, null, true, false);
        }
        boolean customKey = !blank(savedKey);
        String base = blank(savedBase) ? "https://openrouter.ai/api/v1" : savedBase.trim();
        if (!customKey && (isOpenRouterBase(base) || isBridgeUrl(base))) return new Route(CHAT_URL, null, true, false);
        return new Route(completions(base), customKey ? savedKey.trim() : null, false, false);
    }

    /** True only when the URL host is openrouter.ai (a proxy URL with "openrouter.ai" in its path is not the default). */
    public static boolean isOpenRouterBase(String base) {
        String b = base == null ? "" : base.trim().toLowerCase(java.util.Locale.US);
        int i = b.indexOf("://");
        if (i < 0) return false;
        String rest = b.substring(i + 3);
        int slash = rest.indexOf('/'); if (slash >= 0) rest = rest.substring(0, slash);
        int at = rest.indexOf('@'); if (at >= 0) rest = rest.substring(at + 1);
        int colon = rest.indexOf(':'); if (colon >= 0) rest = rest.substring(0, colon);
        return rest.equals("openrouter.ai") || rest.endsWith(".openrouter.ai");
    }

    /** Adds the bridge output cap when the request has none. */
    public static void tuneBridgeBody(JSONObject body) {
        try { if (body != null && !body.has("max_tokens")) body.put("max_tokens", BRIDGE_MAX_TOKENS); } catch (Exception ignored) {}
    }

    /** Friendly text for a failed One AI model request that went through the bridge, or null. */
    public static String friendlyOneAiError(String model, boolean viaBridge, String error) {
        if (!viaBridge || !isOneAiModel(model)) return null;
        String e = error == null ? "" : error.toLowerCase(java.util.Locale.US);
        if (e.contains("not a valid model") || e.contains("one_ai") || e.contains("one ai") || e.contains("404") || e.contains("400"))
            return ONEAI_NOT_CONNECTED;
        return null;
    }

    public static JSONObject imagineBody(String prompt) throws Exception {
        return new JSONObject().put("prompt", prompt == null ? "" : prompt.trim());
    }

    /** Pulls the picture bytes out of the bridge /ai/imagine reply. */
    public static byte[] imagineBytes(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        if (!o.optBoolean("ok", false)) throw new Exception(o.optString("error", "picture service said no"));
        String b64 = o.optString("imageBase64", "");
        if (b64.isEmpty()) {
            String u = o.optString("imageUrl", "");
            int comma = u.indexOf(",");
            if (u.startsWith("data:") && comma > 0) b64 = u.substring(comma + 1);
        }
        if (b64.isEmpty()) throw new Exception("no picture returned");
        return decode(b64);
    }

    /** Studio read-aloud: the bridge repeats the text word for word in a studio voice. */
    public static JSONObject voiceBody(String text, String voice) throws Exception {
        String sys = "You are a text-to-speech reader. Repeat the user's message exactly, word for word, with no additions, no answers, and no commentary.";
        // v1.0.21: strip markdown (**, #, code fences, raw URLs) so the studio voice speaks naturally
        return new JSONObject().put("prompt", VoiceText.clean(text))
                .put("systemPrompt", sys)
                .put("voice", voice == null || voice.isEmpty() ? "coral" : voice);
    }

    public static byte[] voiceBytes(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        if (!o.optBoolean("ok", false)) throw new Exception(o.optString("error", "voice service said no"));
        String b64 = o.optString("audioBase64", "");
        if (b64.isEmpty()) throw new Exception("no audio returned");
        return decode(b64);
    }

    static byte[] decode(String b64) {
        try { return android.util.Base64.decode(b64, android.util.Base64.DEFAULT); }
        catch (Throwable t) {
            try { return decodeJava(b64); }
            catch (Throwable missing) { throw new IllegalArgumentException("Bad base64 data"); }   // API 24/25 has no java.util.Base64
        }
    }

    @android.annotation.TargetApi(26)
    private static byte[] decodeJava(String b64) { return java.util.Base64.getMimeDecoder().decode(b64); }
}
