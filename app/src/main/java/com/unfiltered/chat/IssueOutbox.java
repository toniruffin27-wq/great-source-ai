package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Durable IssueEvent outbox. A failed send retries after 1m, 5m, 15m, then 1h. Events are deduplicated by
 * fingerprint + dedupe_key. Pure Java so scheduling and persistence are JVM-tested.
 */
public final class IssueOutbox {
    public static final long MINUTE = 60_000L;
    private static final long[] BACKOFF_MS = {MINUTE, 5 * MINUTE, 15 * MINUTE, 60 * MINUTE};

    public interface Transport { boolean send(JSONObject event) throws Exception; }

    private final File file;
    private final List<Entry> entries = new ArrayList<>();

    private static final class Entry {
        JSONObject event;
        int attempts;
        long nextAttemptMs;
        Entry(JSONObject e, int a, long n) { event = e; attempts = a; nextAttemptMs = n; }
        JSONObject toJson() throws Exception {
            return new JSONObject().put("event", event).put("attempts", attempts).put("next_attempt_ms", nextAttemptMs);
        }
        static Entry fromJson(JSONObject o) {
            JSONObject e = o.optJSONObject("event");
            if (e == null) return null;
            return new Entry(e, Math.max(0, o.optInt("attempts", 0)), Math.max(0L, o.optLong("next_attempt_ms", 0L)));
        }
    }

    public IssueOutbox(File file) {
        this.file = file;
        load();
    }

    public static long backoffMs(int attempts) {
        int idx = Math.max(0, Math.min(BACKOFF_MS.length - 1, attempts - 1));
        return BACKOFF_MS[idx];
    }

    private synchronized void load() {
        entries.clear();
        if (file == null || !file.isFile()) return;
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONArray a = new JSONArray(new String(bo.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                Entry e = o == null ? null : Entry.fromJson(o);
                if (e != null) entries.add(e);
            }
        } catch (Exception ignored) {
            entries.clear();
        }
    }

    private synchronized void save() {
        if (file == null) return;
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            JSONArray a = new JSONArray();
            for (Entry e : entries) a.put(e.toJson());
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream fo = new FileOutputStream(tmp)) {
                fo.write(a.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file)) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
                //noinspection ResultOfMethodCallIgnored
                tmp.renameTo(file);
            }
        } catch (Exception ignored) {}
    }

    private static boolean same(Entry e, JSONObject event) {
        String fp = event.optString("fingerprint", "");
        String dk = event.optString("dedupe_key", "");
        return fp.equals(e.event.optString("fingerprint", "")) && dk.equals(e.event.optString("dedupe_key", ""));
    }

    /** Adds an event unless the same fingerprint + dedupe_key is already waiting. Returns true when added. */
    public synchronized boolean add(JSONObject event) {
        if (event == null) return false;
        for (Entry e : entries) if (same(e, event)) return false;
        entries.add(new Entry(event, 0, 0L));
        save();
        return true;
    }

    public synchronized int size() { return entries.size(); }

    public synchronized List<JSONObject> pending() {
        List<JSONObject> out = new ArrayList<>();
        for (Entry e : entries) out.add(e.event);
        return out;
    }

    public synchronized List<JSONObject> due(long nowMs) {
        List<JSONObject> out = new ArrayList<>();
        for (Entry e : entries) if (e.nextAttemptMs <= nowMs) out.add(e.event);
        return out;
    }

    public synchronized boolean markSent(JSONObject event) {
        if (event == null) return false;
        String id = event.optString("id", "");
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (!id.isEmpty() && id.equals(e.event.optString("id", ""))) {
                entries.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized EntryView markFailed(JSONObject event, long nowMs) {
        if (event == null) return null;
        String id = event.optString("id", "");
        for (Entry e : entries) {
            if (!id.isEmpty() && id.equals(e.event.optString("id", ""))) {
                e.attempts++;
                e.nextAttemptMs = nowMs + backoffMs(e.attempts);
                save();
                return new EntryView(e.attempts, e.nextAttemptMs);
            }
        }
        return null;
    }

    public static final class EntryView {
        public final int attempts;
        public final long nextAttemptMs;
        EntryView(int a, long n) { attempts = a; nextAttemptMs = n; }
    }

    /** Tries every due event once. Returns the number sent; failed events get a backoff deadline. */
    public synchronized int flush(Transport transport, long nowMs) {
        if (transport == null) return 0;
        int sent = 0;
        List<JSONObject> due = due(nowMs);
        for (JSONObject ev : due) {
            boolean ok = false;
            try { ok = transport.send(ev); } catch (Exception ignored) {}
            if (ok) { markSent(ev); sent++; }
            else markFailed(ev, nowMs);
        }
        return sent;
    }
}
