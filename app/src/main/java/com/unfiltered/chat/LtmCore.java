package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * v1.0.16 long-term personal memory logic (pure Java + org.json, unit-tested). Shared by the on-device store
 * (SQLite FTS5 -> FTS4 -> LIKE) and the SEVZ shared-memory bridge: query terms, safe FTS MATCH strings, scoring that
 * never punishes old facts ("favourite colour" from years ago still wins on relevance), merge + de-dup of local and
 * SEVZ hits, the recall block for the model, and a secret filter so passwords / codes / keys are never stored.
 */
final class LtmCore {
    private LtmCore() {}

    static final int MAX_TEXT = 4000, BLOCK_CHARS = 2400, DEFAULT_LIMIT = 8;
    static final long DAY = 86_400_000L;

    static final class Rec {
        final long id, ts; final String app, role, text; double score;
        Rec(long id, String app, String role, String text, long ts, double score) { this.id = id; this.app = app == null ? "" : app; this.role = role == null ? "" : role; this.text = text == null ? "" : text; this.ts = ts; this.score = score; }
    }

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "the", "a", "an", "and", "or", "but", "is", "are", "was", "were", "be", "been", "am", "do", "does", "did", "of", "to", "in", "on",
            "at", "for", "with", "by", "it", "its", "this", "that", "these", "those", "me", "my", "mine", "i", "you", "your", "we", "our",
            "what", "whats", "which", "who", "when", "where", "how", "why", "can", "could", "would", "should", "will", "please", "tell",
            "remember", "recall", "about", "again", "ago", "years", "year", "back", "so", "just", "like", "know", "from", "have", "has", "had"));

    /** Lower-case content words (>= 2 letters, no stop words), British/US colour folded, at most 12. */
    static List<String> terms(String q) {
        List<String> out = new ArrayList<>();
        if (q == null) return out;
        for (String w : q.toLowerCase(Locale.US).replace("colour", "color").replace("favourite", "favorite").split("[^\\p{L}\\p{N}]+")) {
            if (w.length() < 2 || STOP.contains(w) || out.contains(w)) continue;
            out.add(w);
            if (out.size() >= 12) break;
        }
        return out;
    }

    /** FTS MATCH string: "term"* OR "term"* (quotes stripped, so user text can never inject FTS syntax). */
    static String ftsQuery(List<String> terms) {
        StringBuilder b = new StringBuilder();
        for (String t : terms) {
            String s = t.replace("\"", "").trim();
            if (s.isEmpty()) continue;
            if (b.length() > 0) b.append(" OR ");
            b.append('"').append(s).append("\"*");
        }
        return b.toString();
    }

    /** Normalised text used for storage-side matching (same folding as {@link #terms}). */
    static String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.US).replace("colour", "color").replace("favourite", "favorite"); }

    /** Relevance first (term coverage), tiny recency tie-break that never hides old facts, + preference/fact bonus. */
    static double score(Rec r, List<String> terms, long now) {
        if (terms.isEmpty()) return 0;
        String t = norm(r.text);
        int hit = 0;
        for (String q : terms) if (t.contains(q)) hit++;
        if (hit == 0) return 0;
        double s = (double) hit / terms.size();
        if (t.matches("(?s).*\\b(favorite|prefer|love|hate|allergic|birthday|always|never|my name)\\b.*")) s += 0.15;
        if ("fact".equals(r.role)) s += 0.1;
        double ageYears = Math.max(0, now - r.ts) / (365.0 * DAY);
        return s + 0.02 / (1 + ageYears);
    }

    /** Local + SEVZ hits -> one ranked list without duplicates (case/space-insensitive text). */
    static List<Rec> merge(List<Rec> local, List<Rec> remote, List<String> terms, long now, int limit) {
        Map<String, Rec> by = new LinkedHashMap<>();
        List<Rec> all = new ArrayList<>();
        if (local != null) all.addAll(local);
        if (remote != null) all.addAll(remote);
        for (Rec r : all) {
            r.score = score(r, terms, now);
            if (r.score <= 0) continue;
            String k = norm(r.text).replaceAll("\\s+", " ").trim();
            Rec prev = by.get(k);
            if (prev == null || r.score > prev.score) by.put(k, r);
        }
        List<Rec> out = new ArrayList<>(by.values());
        Collections.sort(out, (a, b) -> a.score != b.score ? Double.compare(b.score, a.score) : Long.compare(b.ts, a.ts));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** SEVZ broker MEM_SEARCH / MEM_RECENT JSON: [{id,app,role,text,ts,score}]. Bad JSON -> empty. */
    static List<Rec> parseSevz(String json) {
        List<Rec> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String text = o.optString("text");
                if (text.isEmpty()) continue;
                out.add(new Rec(o.optLong("id"), o.optString("app", EcosystemPins.SEVZ), o.optString("role"), text, o.optLong("ts"), o.optDouble("score", 0)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    static String appLabel(String app) {
        if (EcosystemPins.SEVZ.equals(app)) return "SEVZ";
        if (EcosystemPins.SOURCEBOTS.equals(app)) return "SourceBots";
        if (EcosystemPins.SOURCEHUB.equals(app)) return "SourceHub";
        if (EcosystemPins.SOURCEMUSIC.equals(app)) return "Source Music";
        if (EcosystemPins.GSAI.equals(app) || app == null || app.isEmpty()) return "Great Source AI";
        return app;
    }

    static String ago(long ts, long now) {
        long d = Math.max(0, now - ts) / DAY;
        if (d < 1) return "today";
        if (d < 2) return "yesterday";
        if (d < 60) return d + " days ago";
        if (d < 730) return (d / 30) + " months ago";
        return (d / 365) + " years ago";
    }

    /** System-prompt block of recalled memories (bounded). Empty when nothing matched. */
    static String promptBlock(List<Rec> hits, long now) {
        if (hits == null || hits.isEmpty()) return "";
        StringBuilder b = new StringBuilder("LONG-TERM MEMORY (things Kate told you or the Source apps before, newest relevance first; use them naturally, never read this list out):\n");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (Rec r : hits) {
            String t = r.text.replaceAll("\\s+", " ").trim();
            if (t.length() > 400) t = t.substring(0, 399) + "\u2026";
            String line = "- " + f.format(new Date(r.ts)) + " (" + ago(r.ts, now) + ", " + appLabel(r.app) + (r.role.isEmpty() ? "" : ", " + r.role) + "): " + t + "\n";
            if (b.length() + line.length() > BLOCK_CHARS) break;
            b.append(line);
        }
        return b.toString().trim();
    }

    private static final Pattern SECRET = Pattern.compile(
            "(?i)(password|passcode|pass code|\\bpin\\b|api[ _-]?key|secret|token|otp|one[- ]time code|verification code|security code|cvv|card number|"
                    + "\\bsk-[A-Za-z0-9_-]{8,}|\\bgh[pousr]_[A-Za-z0-9]{10,}|\\bAKIA[0-9A-Z]{12,}|\\b\\d{13,19}\\b)");

    /** Never store secrets (passwords, codes, keys, card numbers) or trivial text. */
    static boolean worthStoring(String role, String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.length() < 8) return false;
        if (SECRET.matcher(t).find()) return false;
        return "user".equals(role) || "fact".equals(role) || "assistant".equals(role);
    }

    static String clip(String text) { String t = text == null ? "" : text.trim(); return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t; }
}
