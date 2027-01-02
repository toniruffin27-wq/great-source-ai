package com.unfiltered.chat;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v1.0.16 single-ecosystem event model + hub (pure Java + org.json, unit-tested). SEVZ, SourceBots and Great Source AI
 * are one ecosystem: every shared-memory fact, turn update, parsed attachment and deletion is broadcast in real time to
 * the other two apps, and events from them update this app at once (memory, audit log, banner). Context hand-off
 * (conversation summary + memory cursor) moves Kate between the apps without re-explaining.
 *
 * Transport + trust are injected so the whole flow is unit-tested; {@link EcosystemBus} is the Android side
 * (explicit-package broadcasts, signature permission for same-key SEVZ, sender identity + SHA-256 cert pin check on
 * every incoming event).
 */
final class EcosystemEvents {
    private EcosystemEvents() {}

    static final String ACTION_EVENT = "com.sourceai.action.ECOSYSTEM_EVENT";
    static final String ACTION_HANDOFF = "com.sourceai.action.ECOSYSTEM_HANDOFF";
    static final String EXTRA_EVENT = "com.sourceai.extra.EVENT";
    static final String EXTRA_HANDOFF = "com.sourceai.extra.HANDOFF";
    static final int VERSION = 1, MAX_BYTES = 16 * 1024;
    static final long MAX_AGE_MS = 10 * 60_000L, MAX_SKEW_MS = 2 * 60_000L;

    enum Type { MEMORY_FACT, TURN_UPDATED, ATTACHMENT_PARSED, ITEM_DELETED, STATUS, HANDOFF, ISSUE_EVENT }

    static final List<String> APPS = Collections.unmodifiableList(Arrays.asList(EcosystemPins.SEVZ, EcosystemPins.SOURCEBOTS, EcosystemPins.GSAI, EcosystemPins.SOURCEHUB));

    static List<String> targets(String self) { List<String> l = new ArrayList<>(APPS); l.remove(self); return l; }

    static final class Event {
        final String id, from; final Type type; final long ts; final JSONObject data;
        Event(String id, String from, Type type, long ts, JSONObject data) { this.id = id; this.from = from; this.type = type; this.ts = ts; this.data = data == null ? new JSONObject() : data; }

        String encode() {
            try { return new JSONObject().put("v", VERSION).put("id", id).put("from", from).put("type", type.name()).put("ts", ts).put("data", data).toString(); }
            catch (Exception e) { return "{}"; }
        }
    }

    static Event make(String from, Type type, long now, Object... kv) {
        JSONObject d = new JSONObject();
        try { for (int i = 0; i + 1 < kv.length; i += 2) d.put(String.valueOf(kv[i]), kv[i + 1] == null ? "" : kv[i + 1]); } catch (Exception ignored) {}
        return new Event(from + ":" + now + ":" + Long.toHexString(Double.doubleToLongBits(Math.random())), from, type, now, d);
    }

    /**
     * Decodes and validates an incoming event. verifiedSender is the package Android says sent it (already
     * cert-pinned by the caller); the payload's "from" must match it. Returns null for anything off.
     */
    static Event decode(String json, String verifiedSender, long now) {
        return decodeAny(json, verifiedSender, now, false);
    }

    /** v1.1.1: accepts both the standard envelope and the SourceBots envelope + type names. */
    static Event decodeAny(String json, String verifiedSender, long now, boolean strictSender) {
        if (json == null || verifiedSender == null || json.length() > MAX_BYTES) return null;
        try {
            JSONObject o = new JSONObject(json);
            String from, rawType, id;
            long ts;
            JSONObject d;
            if (o.has("source") && o.has("payload")) {
                from = o.optString("source", "");
                rawType = mapLegacyType(o.optString("type", ""));
                id = o.optString("id", "");
                ts = o.optLong("ts", 0);
                d = o.optJSONObject("payload");
            } else {
                if (o.optInt("v") != VERSION) return null;
                from = o.optString("from", "");
                rawType = mapLegacyType(o.optString("type", ""));
                id = o.optString("id", "");
                ts = o.optLong("ts", 0);
                d = o.optJSONObject("data");
            }
            if (!from.equals(verifiedSender) || !APPS.contains(from)) return null;
            if (rawType == null) rawType = Type.STATUS.name();
            Type t = Type.valueOf(rawType);
            if (ts <= 0 || now - ts > MAX_AGE_MS || ts - now > MAX_SKEW_MS) return null;
            if (id.isEmpty()) id = from + ":" + ts;
            return new Event(id, from, t, ts, d);
        } catch (Exception e) { return null; }
    }

    /** Sender package named in either envelope format (used only after the receiver cert-pins the app). */
    static String peekSender(String json) {
        if (json == null || json.length() > MAX_BYTES) return null;
        try {
            JSONObject o = new JSONObject(json);
            if (o.has("source")) return o.optString("source", "");
            if (o.has("from")) return o.optString("from", "");
            return null;
        } catch (Exception e) { return null; }
    }

    static String mapLegacyType(String t) {
        if (t == null) return null;
        switch (t) {
            case "MEMORY_WRITTEN": return "MEMORY_FACT";
            case "TURN_COMPLETED": return "TURN_UPDATED";
            case "BOT_DELETED": return "ITEM_DELETED";
            case "CONTEXT_HANDOFF": return "HANDOFF";
            case "CI_STATUS": case "CI_HEALED": case "BOT_CREATED": case "STATE_SYNC": return "STATUS";
            default: return t;
        }
    }

    /** Remembers the last 512 event ids so a re-delivered event is applied once. */
    static final class Dedupe {
        private final Map<String, Boolean> seen = new LinkedHashMap<String, Boolean>(64, 0.75f, false) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) { return size() > 512; }
        };
        synchronized boolean first(String id) { return seen.put(id, Boolean.TRUE) == null; }
    }

    static String banner(Event e) {
        String app = LtmCore.appLabel(e.from);
        switch (e.type) {
            case MEMORY_FACT: return app + " remembered: " + clip(e.data.optString("text"), 90);
            case TURN_UPDATED: return app + ": conversation \u201C" + clip(e.data.optString("title", "chat"), 40) + "\u201D updated";
            case ATTACHMENT_PARSED: return app + " read " + clip(e.data.optString("name", "a file"), 60);
            case ITEM_DELETED: return app + " deleted " + DeletionAudit.kindLabel(e.data.optString("kind")).toLowerCase(java.util.Locale.US) + " \u201C" + clip(e.data.optString("item"), 50) + "\u201D";
            case STATUS: return app + ": " + clip(e.data.optString("text", "status changed"), 120);
            case HANDOFF: return app + " handed this conversation over";
            case ISSUE_EVENT: return app + " sent an issue to Source Hub: " + clip(e.data.optString("code", "error") + " \u2014 " + e.data.optString("message", ""), 100);
            default: return app + " update";
        }
    }

    static String clip(String s, int n) { s = s == null ? "" : s.replaceAll("\\s+", " ").trim(); return s.length() > n ? s.substring(0, n - 1) + "\u2026" : s; }

    // ------------------------------------------------------------------ hand-off
    static final class Handoff {
        final String from, chatId, title, summary; final long memoryCursor, ts;
        Handoff(String from, String chatId, String title, String summary, long cursor, long ts) { this.from = from; this.chatId = chatId; this.title = title; this.summary = summary; memoryCursor = cursor; this.ts = ts; }
        String encode() {
            try { return new JSONObject().put("v", VERSION).put("from", from).put("chatId", chatId).put("title", title).put("summary", summary).put("memoryCursor", memoryCursor).put("ts", ts).toString(); }
            catch (Exception e) { return "{}"; }
        }
    }

    static Handoff decodeHandoff(String json, String verifiedSender, long now) {
        if (json == null || verifiedSender == null || json.length() > MAX_BYTES) return null;
        try {
            JSONObject o = new JSONObject(json);
            String from = o.optString("from", o.optString("source", ""));
            if (!verifiedSender.equals(from) || !APPS.contains(verifiedSender)) return null;
            long ts = o.optLong("ts", 0);
            if (ts <= 0 || now - ts > MAX_AGE_MS || ts - now > MAX_SKEW_MS) return null;
            String cursor = o.has("memoryCursor") ? o.optString("memoryCursor", "0") : o.optString("cursor", "0");
            long mc = 0;
            try { mc = Long.parseLong(cursor.trim()); } catch (Exception ignored) {}
            return new Handoff(from, o.optString("chatId", o.optString("threadId", "")),
                    o.optString("title", ""), o.optString("summary", ""), mc, ts);
        } catch (Exception e) { return null; }
    }

    /** Compact summary of the last turns (role: text), newest last, bounded to maxChars. */
    static String summarize(List<String[]> roleText, int maxChars) {
        StringBuilder b = new StringBuilder();
        for (int i = roleText.size() - 1; i >= 0; i--) {
            String[] rt = roleText.get(i);
            String line = ("user".equals(rt[0]) ? "Kate" : "Assistant") + ": " + clip(rt[1], 300) + "\n";
            if (b.length() + line.length() > maxChars) break;
            b.insert(0, line);
        }
        return b.toString().trim();
    }

    // ------------------------------------------------------------------ hub
    interface Transport { boolean send(String pkg, String receiverPermission, String json); }
    interface Trust { boolean pinnedAndInstalled(String pkg); boolean sameKey(String pkg); }
    interface Sink {
        void memory(String fromApp, String text, long ts);
        void deleted(String fromApp, String kind, String item);
        void banner(String text);
        void handoffNotice(String fromApp, String title);
    }

    static final class Hub {
        final String self; final Transport transport; final Trust trust; final Sink sink; final Dedupe dedupe = new Dedupe();
        final Set<String> sentTo = Collections.synchronizedSet(new HashSet<>());
        Hub(String self, Transport t, Trust tr, Sink s) { this.self = self; transport = t; trust = tr; sink = s; }

        /** Broadcasts to every installed, cert-pinned peer. Same-key peers also need the signature permission. Returns deliveries. */
        int publish(Event e) {
            int n = 0;
            String json = e.encode();
            for (String pkg : targets(self)) {
                if (!trust.pinnedAndInstalled(pkg)) continue;
                String perm = trust.sameKey(pkg) ? EcosystemPins.AUTH_PERMISSION : null;
                if (transport.send(pkg, perm, json)) { n++; sentTo.add(pkg); }
            }
            return n;
        }

        /** Incoming event: sender already identified by Android; cert pin re-checked here. Returns true when applied. */
        boolean receive(String json, String sender, long now) {
            if (sender == null || sender.equals(self) || !trust.pinnedAndInstalled(sender)) return false;
            Event e = decodeAny(json, sender, now, true);
            if (e == null || !dedupe.first(e.id)) return false;
            switch (e.type) {
                case MEMORY_FACT: sink.memory(e.from, e.data.optString("text"), e.ts); break;
                case ITEM_DELETED: sink.deleted(e.from, e.data.optString("kind"), e.data.optString("item")); break;
                case HANDOFF: sink.handoffNotice(e.from, e.data.optString("title")); break;
                default: break;
            }
            sink.banner(banner(e));
            return true;
        }
    }
}
