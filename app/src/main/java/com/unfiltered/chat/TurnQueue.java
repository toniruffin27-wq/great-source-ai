package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * v1.0.16 durable turn queue (pure Java + org.json, unit-tested). Every typed / spoken chat turn is written to disk
 * (atomic temp-file + rename) the moment it is sent, marked IN_FLIGHT while its reply streams and removed once the
 * reply finished (or was stopped). If the app process dies mid-reply, {@link #recover} turns IN_FLIGHT back into
 * QUEUED (attempt counted) so the app resumes it after the restart instead of dropping it. A turn that already
 * failed {@link #MAX_ATTEMPTS} restarts is given up (returned once so the app can say so) to avoid crash loops.
 */
final class TurnQueue {
    enum State { QUEUED, IN_FLIGHT }

    static final int MAX_ATTEMPTS = 3, MAX_ENTRIES = 200;

    static final class Turn {
        final String id, chatId, text; final int source; final long createdAt;
        State state; int attempts; long updatedAt;
        Turn(String id, String chatId, String text, int source, long createdAt, State st, int attempts, long updatedAt) {
            this.id = id; this.chatId = chatId; this.text = text == null ? "" : text; this.source = source; this.createdAt = createdAt;
            state = st; this.attempts = attempts; this.updatedAt = updatedAt;
        }
    }

    private final File file;
    private final List<Turn> turns = new ArrayList<>();
    private final List<Turn> gaveUp = new ArrayList<>();
    private long seq;

    TurnQueue(File file) { this.file = file; load(); }

    synchronized Turn enqueue(String chatId, String text, int source, long now) {
        if (chatId == null) return null;
        Turn t = new Turn(now + "-" + (seq++), chatId, text, source, now, State.QUEUED, 0, now);
        turns.add(t);
        while (turns.size() > MAX_ENTRIES) turns.remove(0);
        save();
        return t;
    }

    /** A reply for this chat started: every queued turn of the chat rides with it. */
    synchronized int markInFlight(String chatId, long now) {
        int n = 0;
        for (Turn t : turns) if (t.chatId.equals(chatId) && t.state == State.QUEUED) { t.state = State.IN_FLIGHT; t.updatedAt = now; n++; }
        if (n > 0) save();
        return n;
    }

    /** The reply that started at startedAt finished (or was stopped): drop this chat's turns created up to then. */
    synchronized int complete(String chatId, long startedAt) {
        int n = 0;
        for (Iterator<Turn> it = turns.iterator(); it.hasNext(); ) {
            Turn t = it.next();
            if (t.chatId.equals(chatId) && t.createdAt <= startedAt) { it.remove(); n++; }
        }
        if (n > 0) save();
        return n;
    }

    /** The chat was deleted / the turn is already answered: forget everything for it. */
    synchronized int forget(String chatId) { return complete(chatId, Long.MAX_VALUE); }

    /** After a process restart: IN_FLIGHT -> QUEUED (attempt +1); turns past MAX_ATTEMPTS move to {@link #takeGaveUp}. */
    synchronized List<Turn> recover(long now) {
        boolean changed = false;
        for (Iterator<Turn> it = turns.iterator(); it.hasNext(); ) {
            Turn t = it.next();
            if (t.state == State.IN_FLIGHT) {
                t.attempts++; t.state = State.QUEUED; t.updatedAt = now; changed = true;
                if (t.attempts >= MAX_ATTEMPTS) { gaveUp.add(t); it.remove(); }
            }
        }
        if (changed) save();
        return pending();
    }

    synchronized List<Turn> takeGaveUp() { List<Turn> l = new ArrayList<>(gaveUp); gaveUp.clear(); return l; }

    synchronized List<Turn> pending() { return new ArrayList<>(turns); }

    synchronized List<Turn> pendingFor(String chatId) {
        List<Turn> l = new ArrayList<>();
        for (Turn t : turns) if (t.chatId.equals(chatId)) l.add(t);
        return l;
    }

    synchronized boolean hasQueued(String chatId) {
        for (Turn t : turns) if (t.chatId.equals(chatId) && t.state == State.QUEUED) return true;
        return false;
    }

    synchronized int size() { return turns.size(); }

    private void load() {
        turns.clear();
        try {
            if (file == null || !file.exists()) return;
            byte[] b;
            try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {   // API 24-safe (no java.nio.file)
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                b = bo.toByteArray();
            }
            JSONArray a = new JSONArray(new String(b, StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                State st; try { st = State.valueOf(o.optString("state", "QUEUED")); } catch (Exception e) { st = State.QUEUED; }
                turns.add(new Turn(o.getString("id"), o.getString("chatId"), o.optString("text"), o.optInt("source"), o.optLong("createdAt"), st, o.optInt("attempts"), o.optLong("updatedAt")));
            }
        } catch (Exception e) { turns.clear(); }   // a corrupt file never blocks the app; it is rewritten on the next save
    }

    private void save() {
        if (file == null) return;
        try {
            JSONArray a = new JSONArray();
            for (Turn t : turns) a.put(new JSONObject().put("id", t.id).put("chatId", t.chatId).put("text", t.text).put("source", t.source)
                    .put("createdAt", t.createdAt).put("state", t.state.name()).put("attempts", t.attempts).put("updatedAt", t.updatedAt));
            File dir = file.getAbsoluteFile().getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(a.toString().getBytes(StandardCharsets.UTF_8)); o.getFD().sync(); }
            if (!tmp.renameTo(file)) { file.delete(); if (!tmp.renameTo(file)) throw new java.io.IOException("rename failed"); }
        } catch (Exception ignored) {}
    }
}
