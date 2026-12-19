package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v4.6 privacy lockdown: the single allowlist every HTTP request in the app goes through (Net.open and the model
 * download). Anything not on the list is refused before a connection is made. Blocked attempts are kept in a small
 * in-memory list (host and purpose only, never paths, queries, bodies or keys).
 */
public final class NetPolicy {
    private NetPolicy() {}

    public static class Blocked extends java.io.IOException {
        public final String host;
        public Blocked(String host, String why) { super("Blocked by privacy allowlist: " + host + " (" + why + ")"); this.host = host; }
    }

    private static Context app;
    /** True only while the user-approved on-device model download runs. */
    public static volatile boolean modelDownload = false;
    private static final ArrayDeque<String> blockedLog = new ArrayDeque<>();

    public static void init(Context c) { app = c.getApplicationContext(); }

    private static SharedPreferences prefs() { return app.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    public static boolean privateMode() { return Features.PRIVATE_MODE && app != null && prefs().getBoolean("privateMode", false); }

    public static boolean webTools() { return app != null && prefs().getBoolean("webTools", true) && !privateMode(); }

    static String host(String url) {
        try { String h = Uri.parse(url).getHost(); return h == null ? "" : h.toLowerCase(Locale.US); } catch (Exception e) { return ""; }
    }

    private static boolean hasKey(SharedPreferences p, String k) { return !p.getString(k, "").trim().isEmpty(); }

    private static boolean hasCf(SharedPreferences p) {
        String a = p.getString("cfAccountId", "");
        String tok = p.getString("cfApiToken", "");
        if (a == null || a.trim().isEmpty()) a = BuildConfig.PRESET_CF_ACCOUNT_ID;
        if (tok == null || tok.trim().isEmpty()) tok = BuildConfig.PRESET_CF_API_TOKEN;
        return a != null && a.trim().length() >= 8 && tok != null && !tok.trim().isEmpty();
    }


    static boolean isHf(String h) {
        return h.equals("huggingface.co") || h.endsWith(".huggingface.co") || h.equals("hf.co") || h.endsWith(".hf.co");
    }

    /** Hosts allowed right now (for the Privacy screen). */
    public static List<String> allowedNow() {
        List<String> l = new ArrayList<>();
        if (app == null) return l;
        SharedPreferences p = prefs();
        if (modelDownload) { l.add("huggingface.co + its download CDN (model download in progress)"); }
        if (privateMode()) {
            l.add("127.0.0.1 (Sev's brain on this tablet)");
            return l;
        }
        l.add("127.0.0.1 (Sev's brain on this tablet)");
        l.add("openrouter.ai");
        l.add(SourceCloudBridge.BRIDGE_HOST + " (Source Cloud AI Bridge, no pasting needed)");
        if (hasKey(p, SourceCloudBridge.ONEAI_PREF)) l.add(SourceCloudBridge.ONEAI_HOST + " (One AI API Key set)");
        for (String k : new String[]{"baseUrl", "imageBaseUrl"}) {
            String h = host(p.getString(k, ""));
            if (!h.isEmpty() && !l.contains(h)) l.add(h + " (your " + k + ")");
        }
        if (hasKey(p, "elevenKey")) l.add("api.elevenlabs.io (ElevenLabs key set)");
        if (hasKey(p, "gcloudKey")) l.add("texttospeech.googleapis.com (Google Cloud key set)");
        if (hasCf(p)) l.add("api.cloudflare.com (FLUX schnell pictures)");
        l.add(FreePictures.HOST + " (free no-key pictures, safe filter on)");
        if (p.getBoolean("allowWebImages", true)) l.add("any https image host + commons.wikimedia.org (web pictures turned on)");
        if (webTools()) l.add("https pages, DuckDuckGo / Brave / Bing / Mojeek search, and Wikipedia (web tools turned on)");
        return l;
    }

    /** Throws Blocked unless url may be contacted for this purpose. purpose: "api", "model", "webimage". */
    public static void check(String url, String purpose) throws Blocked {
        String h = host(url);
        String why = reason(url, h, purpose);
        if (why != null) {
            synchronized (blockedLog) {
                blockedLog.addFirst(new java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(new java.util.Date()) + "  " + h + "  (" + purpose + ": " + why + ")");
                while (blockedLog.size() > 50) blockedLog.removeLast();
            }
            Log.w("GSAI-Net", "blocked host " + h + " purpose " + purpose);   // host only: no path, query, body or key
            throw new Blocked(h, why);
        }
    }

    private static String reason(String url, String h, String purpose) {
        if (app == null) return "policy not ready";
        if (h.isEmpty()) return "no host";
        // v1.0.7: Sev's llama-server is HTTP on this tablet only
        if (SevBrain.isLoopbackCleartextUrl(url) && ("api".equals(purpose) || "sev".equals(purpose))) return null;
        if (!url.toLowerCase(Locale.US).startsWith("https://")) return "not https";
        if ("model".equals(purpose)) return modelDownload && isHf(h) ? null : "model download host only while downloading";
        if (privateMode()) return "Private mode";
        SharedPreferences p = prefs();
        if (h.equals("openrouter.ai")) return null;
        if (h.equals(SourceCloudBridge.BRIDGE_HOST)) return null;   // v1.0.19
        if (h.equals(SourceCloudBridge.ONEAI_HOST)) return hasKey(p, SourceCloudBridge.ONEAI_PREF) ? null : "no One AI API Key";
        for (String k : new String[]{"baseUrl", "imageBaseUrl"}) if (h.equals(host(p.getString(k, "")))) return null;
        if (h.equals("api.elevenlabs.io")) return hasKey(p, "elevenKey") ? null : "no ElevenLabs key";
        if (h.equals("texttospeech.googleapis.com")) return hasKey(p, "gcloudKey") ? null : "no Google Cloud key";
        if ("flux".equals(purpose)) {
            if (privateMode()) return "Private mode";
            if (h.equals("api.cloudflare.com")) return hasCf(p) ? null : "no Cloudflare FLUX credentials";
            return "flux host only";
        }
        if (h.equals("api.cloudflare.com")) return (hasCf(p) && "flux".equals(purpose)) ? null : "no Cloudflare FLUX credentials";
        if ("freepic".equals(purpose)) return h.equals(FreePictures.HOST) ? null : "free picture host only";   // v1.0.11
        if ("webimage".equals(purpose)) return p.getBoolean("allowWebImages", true) ? null : "web pictures are off";   // v1.0.11: on by default, https only
        if ("web".equals(purpose)) {
            if (privateMode()) return "Private mode";
            if (!webTools()) return "web tools are off";
            return null; // any https host, already checked
        }
        return "not on the allowlist";
    }

    public static List<String> recentBlocks() { synchronized (blockedLog) { return new ArrayList<>(blockedLog); } }
}
