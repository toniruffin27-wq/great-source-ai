package com.unfiltered.chat;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * v1.0.16 readable deletion audit log (pure Java + org.json, unit-tested). One JSON line per deletion in
 * files/bot-deletions.log (same file and fields as v1.0.15, so older bot-delete lines still show), now also for
 * chats and memories. The Settings > Deletion audit log page shows: when, what was deleted, how it was confirmed,
 * and the outcome.
 */
final class DeletionAudit {
    private DeletionAudit() {}

    static final String FILE = "bot-deletions.log";

    static final class Entry {
        final String timestamp, kind, item, via, outcome;
        Entry(String ts, String k, String i, String v, String o) { timestamp = ts; kind = k; item = i; via = v; outcome = o; }
    }

    static String line(String kind, String item, String id, String via, boolean ok, Date when) {
        try {
            String ts = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(when);
            JSONObject o = new JSONObject().put("kind", kind == null ? "item" : kind).put("name", item == null ? "" : item)
                    .put("timestamp", ts).put("confirmed", true).put("via", via == null ? "" : via).put("result", ok ? "deleted" : "failed");
            if (id != null) o.put("botId", id);
            return o.toString() + "\n";
        } catch (Exception e) { return ""; }
    }

    /** Newest first; unreadable lines are skipped, never fatal. */
    static List<Entry> parse(String log) {
        List<Entry> out = new ArrayList<>();
        if (log == null) return out;
        for (String l : log.split("\n")) {
            l = l.trim();
            if (l.isEmpty()) continue;
            try {
                JSONObject o = new JSONObject(l);
                String kind = o.optString("kind", o.has("botId") ? "bot" : "item");
                out.add(new Entry(o.optString("timestamp"), kind, o.optString("name", o.optString("botId")), o.optString("via"), o.optString("result", "unknown")));
            } catch (Exception ignored) {}
        }
        Collections.reverse(out);
        return out;
    }

    static String kindLabel(String kind) {
        switch (kind == null ? "" : kind) {
            case "bot": return "SourceBots bot";
            case "chat": return "Chat";
            case "memory": return "Memory";
            case "long_term_memory": return "Long-term memory";
            default: return "Item";
        }
    }

    static String viaLabel(String via) {
        switch (via == null ? "" : via) {
            case "voice": return "Spoken \u201Cyes, delete it\u201D";
            case "tap": return "Tapped \u201CYes, delete it\u201D";
            case "tap-x": return "Tapped \u2715 (deletes right away)";
            case "tap-menu": return "Tapped Delete in the chat menu (deletes right away)";
            case "assistant": return "Assistant action you asked for";
            case "": return "Not recorded";
            default: return via;
        }
    }

    static String outcomeLabel(String r) {
        if ("deleted".equals(r)) return "Deleted";
        if ("failed".equals(r)) return "Failed (nothing deleted)";
        return r == null || r.isEmpty() ? "Unknown" : r;
    }

    /** "2026-12-12T18:40:00-0500" -> "Dec 12, 2026, 6:40 PM". */
    static String when(String ts) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(ts);
            return new SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.US).format(d);
        } catch (Exception e) { return ts == null || ts.isEmpty() ? "Unknown time" : ts; }
    }

    static String readable(Entry e) {
        return when(e.timestamp) + "\n" + kindLabel(e.kind) + ": " + (e.item.isEmpty() ? "(no name)" : e.item)
                + "\nConfirmed by: " + viaLabel(e.via) + "\nOutcome: " + outcomeLabel(e.outcome);
    }
}
