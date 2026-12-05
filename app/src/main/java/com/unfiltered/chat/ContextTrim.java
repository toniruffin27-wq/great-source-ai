package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * v4.6 smarter context (pure Java, unit-tested on the host). When a chat's history is longer than the budget, the
 * newest turns are kept word for word and the older turns are compressed into a running digest ("Earlier in this
 * conversation …") that is placed in the system prompt. The digest is extractive (first sentence of each turn), so
 * it costs no extra model request.
 */
public final class ContextTrim {
    private ContextTrim() {}

    public static final class Turn {
        public final String role, text;
        public Turn(String role, String text) { this.role = role; this.text = text == null ? "" : text; }
    }

    public static final class Result {
        public final int firstKept;        // index of the first turn sent verbatim
        public final String summary;       // "" when nothing was trimmed
        Result(int f, String s) { firstKept = f; summary = s; }
    }

    /**
     * @param budgetChars  total characters allowed for verbatim turns
     * @param summaryChars cap for the digest (newest older turns are favoured when it overflows)
     * @param minKeep      always keep at least this many newest turns verbatim
     */
    public static Result trim(List<Turn> turns, int budgetChars, int summaryChars, int minKeep) {
        int n = turns.size();
        int used = 0, first = n;
        for (int i = n - 1; i >= 0; i--) {
            int len = turns.get(i).text.length() + 16;
            if (n - i > minKeep && used + len > budgetChars) break;
            used += len;
            first = i;
        }
        if (first == 0) return new Result(0, "");
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < first; i++) {
            Turn t = turns.get(i);
            String gist = gist(t.text, "user".equals(t.role) ? 140 : 180);
            if (gist.isEmpty()) continue;
            lines.add(("user".equals(t.role) ? "- User: " : "- You: ") + gist);
        }
        // keep the newest digest lines that fit
        StringBuilder sb = new StringBuilder();
        int total = 0, start = lines.size();
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (total + lines.get(i).length() + 1 > summaryChars) break;
            total += lines.get(i).length() + 1;
            start = i;
        }
        if (start > 0) sb.append("- (").append(start).append(" earlier points omitted)\n");
        for (int i = start; i < lines.size(); i++) sb.append(lines.get(i)).append('\n');
        return new Result(first, "Earlier in this conversation (compressed; older turns are not shown word for word):\n" + sb.toString().trim());
    }

    /** First sentence (or first max chars) with markdown noise removed. */
    static String gist(String text, int max) {
        String t = text.replaceAll("(?s)```.*?```", "[code]").replaceAll("[#*_>`|]+", " ").replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return "";
        int cut = -1;
        for (String end : new String[]{". ", "? ", "! "}) {
            int k = t.indexOf(end);
            if (k > 20 && (cut < 0 || k < cut)) cut = k + 1;
        }
        if (cut > 0 && cut <= max) return t.substring(0, cut).trim();
        return t.length() <= max ? t : t.substring(0, max - 1).trim() + "…";
    }
}
