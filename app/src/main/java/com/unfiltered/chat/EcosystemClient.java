package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v1.0.15 Streamline interop client for SourceBots' local bot runtime on 127.0.0.1:8097 (Bearer token from
 * SourceBots Settings > Bot runtime). Bot deletion is double-gated: the TrustTokens scope data:delete answers
 * CONFIRM, and this client refuses to send DELETE unless Kate's single confirmation was given. SourceBots itself
 * also answers 409 without confirmed=true. Pure Java with an injectable transport so it is unit-tested.
 */
final class EcosystemClient {
    static final String SOURCEBOTS_BASE = "http://127.0.0.1:8097";
    static final String SEVZ_PACKAGE = "com.sourceai.sevz";
    static final String SOURCEBOTS_PACKAGE = "com.sourcebots.app";
    static final String AUTH_PERMISSION = "com.sourceai.permission.ECOSYSTEM_AUTH";
    static final String DELETE_SCOPE = "data:delete";

    static final class Response { final int code; final String body; Response(int c, String b) { code = c; body = b == null ? "" : b; } }
    interface Transport { Response call(String method, String url, String bearer, String body) throws Exception; }

    static final class Bot { final String id, name, status; final long lastActive; Bot(String i, String n, String s, long l) { id = i; name = n; status = s; lastActive = l; } }

    private final String base, token; private final Transport t;
    EcosystemClient(String base, String token, Transport t) { this.base = base.replaceAll("/+$", ""); this.token = token == null ? "" : token.trim(); this.t = t; }

    boolean health() { try { return t.call("GET", base + "/health", null, null).code == 200; } catch (Exception e) { return false; } }

    List<Bot> listBots() throws Exception {
        Response r = t.call("GET", base + "/bots", token, null);
        if (r.code == 401) throw new Exception("SourceBots refused the token. Copy it from SourceBots \u203A Settings \u203A Bot runtime.");
        if (r.code != 200) throw new Exception("SourceBots answered " + r.code);
        JSONArray a = new JSONObject(r.body).optJSONArray("bots");
        List<Bot> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            out.add(new Bot(o.optString("id"), o.optString("name"), o.optString("status", "idle"), o.optLong("lastActive")));
        }
        return out;
    }

    /** Deletes only with Kate's confirmation; returns SourceBots' JSON summary. Never auto-deletes. */
    String deleteBot(String id, boolean confirmedByKate) throws Exception {
        if (!confirmedByKate) throw new IllegalStateException("Delete needs Kate's confirmation first");
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("No bot id");
        Response r = t.call("DELETE", base + "/bots/" + URLEncoder.encode(id, "UTF-8") + "?confirmed=true", token, "{\"confirmed\":true}");
        if (r.code == 401) throw new Exception("SourceBots refused the token.");
        if (r.code == 409) throw new Exception("SourceBots refused the delete (no confirmation).");
        if (r.code < 200 || r.code >= 300) throw new Exception("SourceBots answered " + r.code + ": " + r.body);
        return r.body;
    }

    /** Kate's spoken confirmation: "yes, delete it" (case, punctuation and spacing ignored). */
    static boolean isDeleteConfirmation(String said) {
        if (said == null) return false;
        String s = said.toLowerCase(Locale.US).replaceAll("[^a-z ]", " ").replaceAll("\\s+", " ").trim();
        return s.equals("yes delete it") || s.endsWith(" yes delete it") || s.equals("yes delete it now");
    }

    /** "delete bot Robert" / "delete the bot named Robert" -> "Robert", else null. */
    static String deleteRequestName(String said) {
        if (said == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)^\\s*(?:please\\s+)?delete\\s+(?:the\\s+|my\\s+)?bot\\s+(?:named\\s+|called\\s+)?([\\w' -]{1,40}?)[.!?]*\\s*$").matcher(said);
        return m.matches() ? m.group(1).trim() : null;
    }

    static Bot findByName(List<Bot> bots, String name) {
        if (bots == null || name == null) return null;
        for (Bot b : bots) if (b.name.equalsIgnoreCase(name.trim())) return b;
        return null;
    }

    /** Real HTTP transport (loopback only). */
    static final Transport HTTP = (method, url, bearer, body) -> {
        if (!url.startsWith("http://127.0.0.1:")) throw new SecurityException("loopback only");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(3000); c.setReadTimeout(15000); c.setRequestMethod(method);
        if (bearer != null && !bearer.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + bearer);
        if (body != null && !"GET".equals(method)) {
            c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        if (in != null) { byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) > 0) b.write(buf, 0, n); in.close(); }
        c.disconnect();
        return new Response(code, b.toString("UTF-8"));
    };
}
