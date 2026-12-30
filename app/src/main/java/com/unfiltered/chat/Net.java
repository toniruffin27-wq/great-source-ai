package com.unfiltered.chat;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * HTTP helpers. Connections are NOT disconnect()ed after normal use, so Android's connection pool keeps the
 * TLS connection alive and reuses it (keep-alive). Only a cancelled stream is torn down.
 */
public final class Net {
    static {
        System.setProperty("http.keepAlive", "true");
        System.setProperty("http.maxConnections", "8");
    }
    private Net() {}

    public static class HttpError extends Exception {
        public final int code;
        public HttpError(int code, String msg) { super("HTTP " + code + ": " + msg); this.code = code; }
    }

    /** Purpose for the next request on this thread ("api" unless a caller marks web pictures). */
    static final ThreadLocal<String> PURPOSE = new ThreadLocal<>();

    static HttpURLConnection open(String method, String url, String key, int readTimeoutMs) throws Exception {
        String purpose = PURPOSE.get();
        NetPolicy.check(url, purpose == null ? "api" : purpose);   // v4.6: every request passes the privacy allowlist
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);   // a redirect could leave the allowlist; callers see 3xx as an error
        c.setRequestMethod(method);
        c.setConnectTimeout(20000);
        c.setReadTimeout(readTimeoutMs);
        c.setRequestProperty("Connection", "keep-alive");
        c.setRequestProperty("User-Agent", "GreatSourceAI/1.0.7 (Android; personal)");
        if (SourceCloudBridge.isBridgeUrl(url)) {   // v1.0.19: zero-paste Source Cloud AI Bridge
            c.setRequestProperty(SourceCloudBridge.CLIENT_HEADER, SourceCloudBridge.CLIENT_VALUE);
        } else if (key != null && !key.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + key);
        if (url.contains("openrouter.ai")) {
            c.setRequestProperty("X-Title", "Great Source AI");
        }
        return c;
    }

    static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            char[] buf = new char[8192]; int n;
            while ((n = br.read(buf)) > 0) sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    static String errorMessage(String resp) {
        String msg = resp;
        try {
            JSONObject j = new JSONObject(resp);
            Object err = j.opt("error");
            if (err instanceof JSONObject) msg = ((JSONObject) err).optString("message", resp);
            else if (err != null) msg = err.toString();
        } catch (Exception ignored) {}
        msg = msg == null ? "" : msg.trim();
        return msg.length() > 400 ? msg.substring(0, 400) + "…" : msg;
    }

    /** Request returning the body as text. body == null means no request body. */
    public static String text(String method, String url, String key, JSONObject body) throws Exception {
        HttpURLConnection c = open(method, url, key, 300000);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = c.getOutputStream()) { os.write(body.toString().getBytes("UTF-8")); }
        }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new HttpError(code, errorMessage(readAll(c.getErrorStream())));
        return readAll(c.getInputStream());
    }

    public static JSONObject json(String method, String url, String key, JSONObject body) throws Exception {
        return new JSONObject(text(method, url, key, body));
    }

    /** POST returning raw bytes (e.g. audio). */
    public static byte[] bytes(String url, String key, JSONObject body) throws Exception {
        HttpURLConnection c = open("POST", url, key, 120000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream os = c.getOutputStream()) { os.write(body.toString().getBytes("UTF-8")); }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new HttpError(code, errorMessage(readAll(c.getErrorStream())));
        try (InputStream is = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[32768]; int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    /** ElevenLabs text-to-speech: returns MP3 bytes. The key goes in the xi-api-key header (never logged). */
    public static byte[] elevenTts(String voiceId, String key, String text, String model) throws Exception {
        String url = "https://api.elevenlabs.io/v1/text-to-speech/" + java.net.URLEncoder.encode(voiceId, "UTF-8")
                + "?output_format=mp3_44100_128";
        HttpURLConnection c = open("POST", url, null, 120000);
        c.setRequestProperty("xi-api-key", key);
        c.setRequestProperty("Accept", "audio/mpeg");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        JSONObject body = new JSONObject().put("text", text).put("model_id", model);
        try (OutputStream os = c.getOutputStream()) { os.write(body.toString().getBytes("UTF-8")); }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            String resp = readAll(c.getErrorStream());
            String msg = resp;
            try {
                JSONObject j = new JSONObject(resp);
                JSONObject d = j.optJSONObject("detail");
                if (d != null) msg = d.optString("message", resp);
                else if (j.has("detail")) msg = j.optString("detail");
            } catch (Exception ignored) {}
            if (msg.length() > 300) msg = msg.substring(0, 300) + "…";
            throw new HttpError(code, msg);
        }
        try (InputStream is = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[32768]; int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    public static void download(String url, String key, File out, long maxBytes) throws Exception {
        HttpURLConnection c = open("GET", url, key, 300000);
        int code = c.getResponseCode();
        // v4.6: follow up to 5 redirects by hand. The first URL passed the allowlist; a redirect it issues (e.g. the
        // provider's own storage for a finished video) is followed without sending the key.
        for (int hop = 0; hop < 5 && code >= 300 && code < 400; hop++) {
            String loc = c.getHeaderField("Location");
            c.disconnect();
            if (loc == null) throw new HttpError(code, "redirect without a location");
            String next = new URL(new URL(url), loc).toString();
            if (!next.toLowerCase(java.util.Locale.US).startsWith("https://")) throw new NetPolicy.Blocked(NetPolicy.host(next), "not https");
            url = next;
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(300000);
            c.setRequestProperty("User-Agent", "GreatSourceAI/1.0.7 (Android; personal)");
            code = c.getResponseCode();
        }
        if (code < 200 || code >= 300) { readAll(c.getErrorStream()); throw new HttpError(code, "download failed"); }
        long total = 0;
        try (InputStream is = c.getInputStream(); FileOutputStream fo = new FileOutputStream(out)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = is.read(buf)) > 0) {
                total += n;
                if (maxBytes > 0 && total > maxBytes) { c.disconnect(); throw new Exception("File too large"); }
                fo.write(buf, 0, n);
            }
        }
    }

    /** Streaming chat completion (SSE). */
    public interface StreamListener { void onDelta(String text); }

    public static class Stream {
        /** A silent stream fails after this long without the first model token. */
        public static final int FIRST_TOKEN_TIMEOUT_MS = 45000;
        private volatile HttpURLConnection conn;
        private volatile boolean cancelled;
        private volatile boolean timedOut;
        public boolean isCancelled() { return cancelled; }
        public void cancel() {
            cancelled = true;
            HttpURLConnection c = conn;
            if (c != null) new Thread(c::disconnect).start();
        }

        /** Returns the full text. Throws on HTTP/network errors (unless cancelled, then returns what arrived). */
        public String run(String endpoint, String key, JSONObject body, StreamListener l) throws Exception {
            StringBuilder out = new StringBuilder();
            boolean inThink = false;
            HttpURLConnection c = open("POST", endpoint, key, 120000);
            conn = c;
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "text/event-stream");
            final boolean[] sawFirst = {false};
            final java.util.concurrent.ScheduledExecutorService watchdog = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "net-first-token");
                t.setDaemon(true);
                return t;
            });
            final java.util.concurrent.ScheduledFuture<?> timer = watchdog.schedule(() -> {
                if (!sawFirst[0] && !cancelled) {
                    timedOut = true;
                    try { c.disconnect(); } catch (Exception ignored) {}
                }
            }, FIRST_TOKEN_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
            try {
                try (OutputStream os = c.getOutputStream()) { os.write(body.toString().getBytes("UTF-8")); }
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) throw new HttpError(code, errorMessage(readAll(c.getErrorStream())));
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                String line;
                while (!cancelled && (line = br.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith(":")) continue;
                    if (!line.startsWith("data:")) continue;
                    if (!sawFirst[0]) { sawFirst[0] = true; timer.cancel(false); }
                    String data = line.substring(5).trim();
                    if (data.equals("[DONE]")) { while (br.readLine() != null) { /* drain so the connection can be reused */ } break; }
                    JSONObject j;
                    try { j = new JSONObject(data); } catch (Exception e) { continue; }
                    if (j.has("error")) {
                        JSONObject e = j.optJSONObject("error");
                        int ec = e != null ? e.optInt("code", 500) : 500;
                        throw new HttpError(ec, e != null ? e.optString("message", "stream error") : "stream error");
                    }
                    org.json.JSONArray ch = j.optJSONArray("choices");
                    if (ch == null || ch.length() == 0) continue;
                    JSONObject delta = ch.getJSONObject(0).optJSONObject("delta");
                    if (delta == null) continue;
                    // v4.6: reasoning streamed in a separate field is wrapped in <think> so the app shows it as Thoughts
                    String reasoning = delta.optString("reasoning", "");
                    if (reasoning.isEmpty() || "null".equals(reasoning)) reasoning = delta.optString("reasoning_content", "");
                    if (!reasoning.isEmpty() && !"null".equals(reasoning)) {
                        String r = (inThink ? "" : "<think>") + reasoning;
                        inThink = true;
                        out.append(r);
                        l.onDelta(r);
                    }
                    String piece = delta.optString("content", "");
                    if (!piece.isEmpty() && !"null".equals(piece) && inThink) { out.append("</think>"); l.onDelta("</think>"); inThink = false; }
                    if (!piece.isEmpty() && !"null".equals(piece)) {
                        out.append(piece);
                        l.onDelta(piece);
                    }
                }
                br.close();
            } catch (Exception e) {
                if (timedOut) throw new java.net.SocketTimeoutException("No reply from the model within " + (FIRST_TOKEN_TIMEOUT_MS / 1000) + " seconds");
                if (cancelled) return out.toString();
                throw e;
            } finally {
                timer.cancel(false);
                watchdog.shutdownNow();
                conn = null;
            }
            if (timedOut) throw new java.net.SocketTimeoutException("No reply from the model within " + (FIRST_TOKEN_TIMEOUT_MS / 1000) + " seconds");
            return out.toString();
        }
    }

    /** Browser-like UA so public search pages are less likely to block this app. Never includes keys. */
    public static final String WEB_UA = "Mozilla/5.0 (Linux; Android 14; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    /** GET/POST an https page for web tools. Follows https redirects (allowlist re-checked each hop). */
    public static String webText(String method, String url, String contentType, byte[] body) throws Exception {
        PURPOSE.set("web");
        try {
            String cur = url;
            String meth = method;
            byte[] payload = body;
            String ctype = contentType;
            for (int hop = 0; hop < 6; hop++) {
                NetPolicy.check(cur, "web");
                HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setRequestMethod(meth);
                c.setConnectTimeout(20000);
                c.setReadTimeout(25000);
                c.setRequestProperty("User-Agent", WEB_UA);
                c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
                c.setRequestProperty("Accept-Language", "en-US,en;q=0.8");
                if (payload != null) {
                    c.setDoOutput(true);
                    if (ctype != null) c.setRequestProperty("Content-Type", ctype);
                    try (OutputStream os = c.getOutputStream()) { os.write(payload); }
                }
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null) throw new HttpError(code, "redirect without a location");
                    cur = new URL(new URL(cur), loc).toString();
                    meth = "GET";
                    payload = null;
                    ctype = null;
                    continue;
                }
                if (code < 200 || code >= 300) throw new HttpError(code, errorMessage(readAll(c.getErrorStream())));
                return readAll(c.getInputStream());
            }
            throw new Exception("Too many redirects");
        } finally {
            PURPOSE.remove();
        }
    }
}
