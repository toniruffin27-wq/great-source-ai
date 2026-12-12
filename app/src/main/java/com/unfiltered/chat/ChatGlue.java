package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.15 glue between ChatFlow and the visible chat screen (pure Java, unit-tested): Send/Stop label,
 * accessibility announcements, honest status banner + one collapsible tool-step row, citation chips +
 * source list, combined-output Markdown sanitizing, empty-state prompt chips, and file attachments.
 */
final class ChatGlue {
    private ChatGlue() {}

    // ---------- Send / Stop ----------
    static String primaryLabel(ChatFlow.Stream s) { return s.primaryButton().toUpperCase(Locale.US); }
    static String primaryDescription(ChatFlow.Stream s) {
        return s.state() == ChatFlow.Stream.State.STREAMING ? "Stop the reply" : "Send message";
    }

    /** Polite screen-reader line for a stream state change (null = say nothing). */
    static String announcement(ChatFlow.Stream.State st) {
        switch (st) {
            case STREAMING: return "MUI is writing";
            case STOPPED: return "Reply stopped";
            case DONE: return "Reply complete";
            default: return null;
        }
    }

    // ---------- honest status + tool steps ----------
    /** Keeps the named steps of one reply; the row collapses to its newest step. */
    static final class Steps {
        private final List<String> steps = new ArrayList<>();
        void reset() { steps.clear(); }
        void add(String label) {
            if (label == null || label.trim().isEmpty()) return;
            String l = label.trim();
            if (!steps.isEmpty() && steps.get(steps.size() - 1).equals(l)) return;
            steps.add(l);
        }
        List<String> all() { return Collections.unmodifiableList(steps); }
        String current() { return steps.isEmpty() ? "" : steps.get(steps.size() - 1); }
        /** Collapsed one-line summary, e.g. "3 steps · Writing". */
        String collapsed() {
            if (steps.isEmpty()) return "";
            return steps.size() == 1 ? steps.get(0) : steps.size() + " steps \u00B7 " + current();
        }
        String expanded() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < steps.size(); i++) { if (i > 0) b.append('\n'); b.append(i + 1).append(". ").append(steps.get(i)); }
            return b.toString();
        }
    }

    /** First status label for a request: what the app is really doing, never a vague spinner. */
    static String startLabel(boolean webLookup, boolean readingFile, String fileName, boolean onDevice) {
        if (readingFile) return ChatFlow.statusLabel("read", 1, fileName);
        if (webLookup) return ChatFlow.statusLabel("search", 0, null);
        if (onDevice) return "Running the on-device model";
        return "Sending your message";
    }

    // ---------- citations ----------
    static final class Source {
        final int n; final String title, url;
        Source(int n, String title, String url) { this.n = n; this.title = title; this.url = url; }
    }
    private static final Pattern MARK = Pattern.compile("\\[(\\d{1,2})\\](?!\\()");
    private static final Pattern SRC_LINE = Pattern.compile("(?m)^\\s*\\[?(\\d{1,2})[\\].:)]\\s*(?:\\[([^\\]]+)\\]\\()?\\s*(?:(.*?)\\s*[-\u2013\u2014:]\\s*)?(https?://[^\\s)]+)\\)?\\s*$");

    /** Numbered sources listed in the reply ("[1] Title - https://…" or "1. [Title](https://…)"). */
    static List<Source> sources(String text) {
        List<Source> out = new ArrayList<>();
        if (text == null) return out;
        Matcher m = SRC_LINE.matcher(text);
        while (m.find()) {
            int n = Integer.parseInt(m.group(1));
            String title = m.group(2) != null ? m.group(2) : m.group(3);
            String url = m.group(4);
            if (title == null || title.trim().isEmpty()) title = hostOf(url);
            boolean dup = false; for (Source s : out) if (s.n == n) { dup = true; break; }
            if (!dup) out.add(new Source(n, title.trim(), url));
        }
        return out;
    }

    /** Inline markers like [2] that point at a listed source (unverified numbers are dropped). */
    static List<Integer> citations(String text, List<Source> sources) {
        List<Integer> cited = new ArrayList<>();
        if (text == null || sources == null || sources.isEmpty()) return cited;
        Matcher m = MARK.matcher(text);
        while (m.find()) cited.add(Integer.parseInt(m.group(1)));
        int max = 0; for (Source s : sources) max = Math.max(max, s.n);
        List<Integer> ok = ChatFlow.verifiedCitations(cited, max);
        List<Integer> out = new ArrayList<>();
        for (Integer c : ok) for (Source s : sources) if (s.n == c) { out.add(c); break; }
        return out;
    }

    static String hostOf(String url) {
        if (url == null) return "";
        String u = url.replaceFirst("^https?://", "");
        int s = u.indexOf('/'); if (s >= 0) u = u.substring(0, s);
        return u.replaceFirst("^www\\.", "");
    }

    // ---------- combined-output Markdown sanitizing ----------
    /**
     * Cleans the whole combined reply before it is rendered: removes script/style/iframe/object blocks and inline
     * event handlers, neutralises javascript:, vbscript: and data:text/html link targets, and closes an unbalanced
     * code fence so a cut-off stream never swallows the rest of the screen.
     */
    static String sanitizeMarkdown(String md) {
        if (md == null) return "";
        String s = md;
        s = s.replaceAll("(?is)<\\s*(script|style|iframe|object|embed)\\b.*?<\\s*/\\s*\\1\\s*>", "");
        s = s.replaceAll("(?is)<\\s*(script|style|iframe|object|embed)\\b[^>]*>", "");
        s = s.replaceAll("(?i)\\son[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "");
        s = s.replaceAll("(?i)\\]\\(\\s*(javascript|vbscript|data:text/html)[^)]*\\)", "](#)");
        s = s.replaceAll("(?i)(href|src)\\s*=\\s*([\"'])\\s*(javascript|vbscript|data:text/html)[^\"']*\\2", "$1=$2#$2");
        int fences = 0;
        Matcher f = Pattern.compile("(?m)^\\s*\u0060\u0060\u0060").matcher(s);
        while (f.find()) fences++;
        if (fences % 2 == 1) s = s + (s.endsWith("\n") ? "" : "\n") + "\u0060\u0060\u0060";
        return s;
    }

    // ---------- empty state ----------
    static final List<String> EXAMPLE_PROMPTS = Collections.unmodifiableList(Arrays.asList(
            "Plan my week around three big goals",
            "Explain this simply, like I'm new to it",
            "Write a short landing page in HTML",
            "Summarise a file I attach",
            "Draft a calm reply to a hard message",
            "Brainstorm 10 video ideas for today"));

    // ---------- files (8 non-empty x 25 MiB) ----------
    static final int MAX_TEXT_CHARS_PER_FILE = 40_000, MAX_TEXT_CHARS_TOTAL = 120_000;

    static boolean isTextLike(String name, String mime) {
        String m = mime == null ? "" : mime.toLowerCase(Locale.US);
        if (m.startsWith("text/") || m.contains("json") || m.contains("xml") || m.contains("csv") || m.contains("javascript")) return true;
        String n = name == null ? "" : name.toLowerCase(Locale.US);
        return n.matches(".*\\.(txt|md|markdown|csv|tsv|json|xml|html?|css|js|ts|java|kt|py|c|cpp|h|sh|yaml|yml|ini|log|srt)$");
    }

    static boolean isImage(String mime) { return mime != null && mime.toLowerCase(Locale.US).startsWith("image/"); }

    /** Context block for the model from the attached text files (bounded); names of other files are listed honestly. */
    static String filesContext(List<String> names, List<String> texts) {
        if (names == null || names.isEmpty()) return "";
        StringBuilder b = new StringBuilder("[Attached files]\n");
        int total = 0;
        for (int i = 0; i < names.size(); i++) {
            String t = texts != null && i < texts.size() ? texts.get(i) : null;
            if (t == null) { b.append("- ").append(names.get(i)).append(" (not a text file; contents not read)\n"); continue; }
            String body = t.length() > MAX_TEXT_CHARS_PER_FILE ? t.substring(0, MAX_TEXT_CHARS_PER_FILE) + "\n…(file shortened)" : t;
            if (total + body.length() > MAX_TEXT_CHARS_TOTAL) { b.append("- ").append(names.get(i)).append(" (left out: too much text in one message)\n"); continue; }
            total += body.length();
            b.append("--- ").append(names.get(i)).append(" ---\n").append(body).append("\n");
        }
        return b.toString().trim();
    }

    /** Chip label for the pending files row. */
    static String filesChip(int count, long totalBytes) {
        if (count <= 0) return "";
        double mb = totalBytes / (1024.0 * 1024.0);
        return count + (count == 1 ? " file" : " files") + " \u00B7 " + String.format(Locale.US, mb < 10 ? "%.1f MB" : "%.0f MB", mb);
    }
}
