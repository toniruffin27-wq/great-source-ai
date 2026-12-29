package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure-Java chat-service rules: streaming state, scroll discipline, attachments, honest status labels. */
public final class ChatFlow {
    private ChatFlow() {}

    public static final int MAX_FILES = 8;
    public static final long MAX_FILE_BYTES = 25L * 1024 * 1024;
    public static final int READABLE_WIDTH_DP = 720;

    /** Returns null when the set is fine, otherwise a plain reason. */
    public static String checkAttachments(List<Long> sizes) {
        if (sizes == null || sizes.isEmpty()) return null;
        if (sizes.size() > MAX_FILES) return "Up to " + MAX_FILES + " files per message";
        for (int i = 0; i < sizes.size(); i++) {
            Long s = sizes.get(i);
            if (s == null || s <= 0) return "File " + (i + 1) + " is empty";
            if (s > MAX_FILE_BYTES) return "File " + (i + 1) + " is over 25 MB";
        }
        return null;
    }

    /** Streaming controller: chunk reveal, one-tap Stop (no confirm), final actions. */
    public static final class Stream {
        public enum State { IDLE, STREAMING, STOPPED, DONE }
        private final StringBuilder text = new StringBuilder();
        private State state = State.IDLE;
        private String status = "";
        public synchronized void start(String statusLabel) { text.setLength(0); state = State.STREAMING; status = statusLabel; }
        public synchronized boolean append(String chunk) {
            if (state != State.STREAMING || chunk == null) return false;
            text.append(chunk); status = "Writing"; return true;
        }
        public synchronized void stop() { if (state == State.STREAMING) { state = State.STOPPED; status = "Stopped"; } }
        public synchronized void finish() { if (state == State.STREAMING) { state = State.DONE; status = "Complete"; } }
        public synchronized State state() { return state; }
        public synchronized String text() { return text.toString(); }
        public synchronized String status() { return status; }
        /** Send button becomes Stop while streaming. */
        public synchronized String primaryButton() { return state == State.STREAMING ? "Stop" : "Send"; }
        public synchronized List<String> actions() {
            if (state == State.DONE || state == State.STOPPED)
                return Collections.unmodifiableList(java.util.Arrays.asList("Copy", "Edit", "Retry", "Feedback", "Regenerate"));
            return Collections.emptyList();
        }
    }

    /** Auto-scroll only when the reader is already at the bottom; otherwise show Jump to latest. */
    public static final class Scroll {
        private boolean atBottom = true;
        private boolean jumpVisible = false;
        public void onUserScrolled(boolean nowAtBottom) { atBottom = nowAtBottom; if (atBottom) jumpVisible = false; }
        /** Returns true when the list should auto-scroll for new content. */
        public boolean onNewContent() { if (atBottom) return true; jumpVisible = true; return false; }
        public void jumpToLatest() { atBottom = true; jumpVisible = false; }
        public boolean jumpVisible() { return jumpVisible; }
    }

    /** Named in-flight labels; never a vague spinner. */
    public static String statusLabel(String tool, int count, String target) {
        if (tool == null) return "Writing";
        switch (tool) {
            case "search": { int n = Math.max(1, count); return "Searching " + n + (n == 1 ? " source" : " sources"); }
            case "read": return "Reading " + (target == null || target.isEmpty() ? "file" : target);
            case "picture": return "Making picture";
            default: return "Running " + tool;
        }
    }

    /** Citation chips: keep only indexes that match a source returned this turn. */
    public static List<Integer> verifiedCitations(List<Integer> cited, int sourceCount) {
        List<Integer> out = new ArrayList<>();
        if (cited == null) return out;
        for (Integer c : cited) if (c != null && c >= 1 && c <= sourceCount && !out.contains(c)) out.add(c);
        return out;
    }

    /** Auto-title from the first user message. */
    public static String autoTitle(String firstMessage) {
        if (firstMessage == null) return "New chat";
        String t = firstMessage.replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return "New chat";
        return t.length() <= 40 ? t : t.substring(0, 40).trim() + "…";
    }

    /** Recency group for the left rail. Groups by calendar day (local time), not by 24-hour blocks. */
    public static String recencyGroup(long thenMs, long nowMs) {
        java.util.Calendar a = java.util.Calendar.getInstance(); a.setTimeInMillis(thenMs);
        a.set(java.util.Calendar.HOUR_OF_DAY, 0); a.set(java.util.Calendar.MINUTE, 0);
        a.set(java.util.Calendar.SECOND, 0); a.set(java.util.Calendar.MILLISECOND, 0);
        java.util.Calendar b = java.util.Calendar.getInstance(); b.setTimeInMillis(nowMs);
        b.set(java.util.Calendar.HOUR_OF_DAY, 0); b.set(java.util.Calendar.MINUTE, 0);
        b.set(java.util.Calendar.SECOND, 0); b.set(java.util.Calendar.MILLISECOND, 0);
        long d = Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86_400_000.0);   // round: DST days are 23 or 25 h
        if (d < 1) return "Today";
        if (d < 2) return "Yesterday";
        if (d < 7) return "Previous 7 days";
        if (d < 30) return "Previous 30 days";
        return "Older";
    }
}
