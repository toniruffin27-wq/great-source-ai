package com.unfiltered.chat;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.13 Source Voice (ported from Sevz 0.1.24, commit 467f409): one shared, free, human-sounding neural voice for
 * Sevz, Great Source AI and SourceBots. It runs in Termux on Kate's tablet (source_voice.py, loopback only) with
 * Kokoro-82M (Apache-2.0) and falls back to Piper if Kokoro isn't installed. Same protocol in every app:
 *   GET  http://127.0.0.1:8096/health  -> {"ok": true, "engine": "kokoro", "model": "kokoro-v1.0-int8", "sample_rate": 24000, "voices": [...]}
 *   GET  http://127.0.0.1:8096/voices  -> {"voices": [...]}
 *   POST http://127.0.0.1:8096/tts     {"text": "...", "voice": "am_michael", "speed": 1.0}  -> audio/wav (16-bit mono PCM, 24 kHz)
 * When it isn't running, Great Source AI speaks with the phone's (Android) voice as before. Pure Java (unit-tested on the JVM).
 */
final class SourceVoice {
    private SourceVoice() {}

    static final String HOST = "127.0.0.1";
    static volatile int port = 8096;           // tests may point this at a test port; always loopback
    static final int HEALTH_MS = 600, SYNTH_MS = 20000;

    /** Kokoro-82M voices for the shared presets (the same IDs work in every app). */
    static final String VOICE_SOFT = "am_michael", VOICE_GENT = "bm_george", VOICE_LADY = "af_heart";
    static final String DEFAULT_VOICE = VOICE_SOFT;
    static String voiceFor(String preset) {
        if ("lady".equals(preset)) return VOICE_LADY;
        if ("gentleman".equals(preset)) return VOICE_GENT;
        return VOICE_SOFT;
    }

    /** All 54 Kokoro-82M v1.0 voices (used when the server can't be asked; the server's own list wins when it answers). */
    static final String[] KOKORO_VOICES = {
            "af_alloy", "af_aoede", "af_bella", "af_heart", "af_jessica", "af_kore", "af_nicole", "af_nova", "af_river", "af_sarah", "af_sky",
            "am_adam", "am_echo", "am_eric", "am_fenrir", "am_liam", "am_michael", "am_onyx", "am_puck", "am_santa",
            "bf_alice", "bf_emma", "bf_isabella", "bf_lily", "bm_daniel", "bm_fable", "bm_george", "bm_lewis",
            "ef_dora", "em_alex", "em_santa", "ff_siwis", "hf_alpha", "hf_beta", "hm_omega", "hm_psi", "if_sara", "im_nicola",
            "jf_alpha", "jf_gongitsune", "jf_nezumi", "jf_tebukuro", "jm_kumo", "pf_dora", "pm_alex", "pm_santa",
            "zf_xiaobei", "zf_xiaoni", "zf_xiaoxiao", "zf_xiaoyi", "zm_yunjian", "zm_yunxi", "zm_yunxia", "zm_yunyang"};

    /** "Heart (American English, female) - af_heart". */
    static String label(String id) {
        if (id == null || id.length() < 4 || id.charAt(2) != '_') return String.valueOf(id);
        String lang;
        switch (id.charAt(0)) {
            case 'a': lang = "American English"; break;
            case 'b': lang = "British English"; break;
            case 'e': lang = "Spanish"; break;
            case 'f': lang = "French"; break;
            case 'h': lang = "Hindi"; break;
            case 'i': lang = "Italian"; break;
            case 'j': lang = "Japanese"; break;
            case 'p': lang = "Brazilian Portuguese"; break;
            case 'z': lang = "Mandarin Chinese"; break;
            default: lang = "other";
        }
        String g = id.charAt(1) == 'f' ? "female" : id.charAt(1) == 'm' ? "male" : "voice";
        String n = id.substring(3);
        n = n.isEmpty() ? id : Character.toUpperCase(n.charAt(0)) + n.substring(1);
        return n + " (" + lang + ", " + g + ") \u2013 " + id;
    }

    /** English voices first (American, then British), the rest after; stable alphabetical inside each group. */
    static List<String> pickerOrder(List<String> ids) {
        List<String> out = new ArrayList<>();
        for (char c : new char[]{'a', 'b'}) for (String v : ids) if (v.length() > 0 && v.charAt(0) == c) out.add(v);
        for (String v : ids) if (!out.contains(v)) out.add(v);
        return out;
    }

    /** The "voices" array from a /health or /voices answer (no JSON library needed). Empty if none. */
    static List<String> parseVoices(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        Matcher a = Pattern.compile("\"voices\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(json);
        if (!a.find()) return out;
        Matcher s = Pattern.compile("\"([A-Za-z0-9_.\\-]{1,64})\"").matcher(a.group(1));
        while (s.find()) out.add(s.group(1));
        return out;
    }

    /** Kokoro speed from the phone-voice rate slider (0.95 = normal): 0.8 .. 1.25. */
    static float speedFromRate(float rate) {
        if (Float.isNaN(rate) || rate <= 0) return 1.0f;
        return Math.max(0.8f, Math.min(1.25f, rate / 0.95f));
    }

    static String base() { return "http://" + HOST + ":" + port; }

    private static volatile long checkedAt; private static volatile boolean up; private static volatile String engine = "";
    private static volatile List<String> serverVoices = new ArrayList<>();
    /** Is Source Voice answering? Cached 20 s when up / 8 s when down so it never slows a reply. Call off the UI thread. */
    static boolean available() {
        long now = System.currentTimeMillis();
        if (checkedAt != 0 && now - checkedAt < (up ? 20000 : 8000)) return up;
        String h = health();
        up = h != null && h.replace(" ", "").contains("\"ok\":true");
        if (up) {
            Matcher m = Pattern.compile("\"engine\"\\s*:\\s*\"([^\"]+)\"").matcher(h); engine = m.find() ? m.group(1) : "?";
            serverVoices = parseVoices(h);
        }
        checkedAt = now;
        return up;
    }
    static void forget() { checkedAt = 0; }
    static String engine() { return engine; }
    /** The voices the running server reported (empty until available() saw it up). */
    static List<String> serverVoices() { return serverVoices; }

    static String health() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(base() + "/health").openConnection();
            c.setConnectTimeout(HEALTH_MS); c.setReadTimeout(HEALTH_MS * 2); c.setUseCaches(false); c.setInstanceFollowRedirects(false);
            if (c.getResponseCode() != 200) return null;
            return new String(read(c.getInputStream(), 65536), "UTF-8");
        } catch (Exception e) { return null; }
        finally { if (c != null) c.disconnect(); }
    }

    static String json(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') sb.append('\\').append(ch);
            else if (ch < 0x20) sb.append(String.format(Locale.US, "\\u%04x", (int) ch));
            else sb.append(ch);
        }
        return sb.append('"').toString();
    }

    /** Request body for POST /tts. */
    static String body(String text, String voice, float speed) {
        return "{\"text\":" + json(text == null ? "" : text) + ",\"voice\":" + json(voice == null || voice.isEmpty() ? VOICE_SOFT : voice) + ",\"speed\":" + String.format(Locale.US, "%.2f", speed) + "}";
    }

    /** Speaks text into a WAV (bytes). Throws if the server isn't there or answers with something else. */
    static byte[] synth(String text, String voice, float speed) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base() + "/tts").openConnection();
        try {
            c.setConnectTimeout(HEALTH_MS * 2); c.setReadTimeout(SYNTH_MS); c.setUseCaches(false); c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            byte[] b = body(text, voice, speed).getBytes("UTF-8");
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("Source Voice answered " + code);
            byte[] wav = read(c.getInputStream(), 32 * 1024 * 1024);
            if (VoiceText.parseWav(wav) == null) throw new Exception("Source Voice didn't send a WAV");
            return wav;
        } finally { c.disconnect(); }
    }

    static byte[] read(InputStream in, int max) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
            while ((n = i.read(b)) > 0) { bo.write(b, 0, n); if (bo.size() > max) throw new Exception("too big"); }
            return bo.toByteArray();
        }
    }

    /** The one-line Termux setup (also shown in Settings, Voice). source_voice.py is saved to Downloads by the app. */
    static final String TERMUX_SETUP = "cp /sdcard/Download/source_voice.py ~/ && python ~/source_voice.py --setup && python ~/source_voice.py";
}
