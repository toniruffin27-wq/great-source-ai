package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.0.8: makes a request fit llama-server's context window (Sev runs with -c 2048). It estimates tokens with a
 * cautious 3 characters per token, drops the oldest chat turns first, then shortens the big system notes, and last of
 * all the newest question. The first system message (her owner rules) is never cut. Pure Java (org.json only).
 */
public final class SevFit {
    private SevFit() {}

    static final String CUT_NOTE = "\n\u2026(shortened to fit)";
    static final int CHARS_PER_TOKEN = 3, PER_MESSAGE = 8, MARGIN = 96, KEEP_MIN = 240;

    public static int tokens(String s) { return s == null ? 0 : (s.length() + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN; }

    private static String text(JSONObject m) {
        Object c = m.opt("content");
        return c instanceof String ? (String) c : String.valueOf(c);
    }

    public static int promptTokens(JSONArray msgs) {
        int n = 0;
        for (int i = 0; i < msgs.length(); i++) n += tokens(text(msgs.optJSONObject(i))) + PER_MESSAGE;
        return n;
    }

    /** Budget for the prompt: the window minus the reply and a safety margin. */
    public static int budget(int nCtx, int maxTokens) { return Math.max(256, nCtx - maxTokens - MARGIN); }

    /** Returns a copy of msgs (string contents only) whose estimated size fits nCtx with maxTokens left for the reply. */
    public static JSONArray fit(JSONArray msgs, int nCtx, int maxTokens) throws Exception {
        int budget = budget(nCtx, maxTokens);
        List<String[]> l = new ArrayList<>();   // {role, content}
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m != null) l.add(new String[]{m.optString("role"), text(m)});
        }
        int lastUser = -1;
        for (int i = l.size() - 1; i >= 0; i--) if ("user".equals(l.get(i)[0])) { lastUser = i; break; }
        // 1) drop the oldest chat turns (never system messages, never the newest user message)
        while (total(l) > budget) {
            int drop = -1;
            for (int i = 0; i < l.size(); i++) if (!"system".equals(l.get(i)[0]) && i != lastUser) { drop = i; break; }
            if (drop < 0) break;
            l.remove(drop);
            if (drop < lastUser) lastUser--;
        }
        // 2) shorten system notes after the first one, biggest first
        int guard = 0;
        while (total(l) > budget && guard++ < 8) {
            int big = -1, bigLen = KEEP_MIN;
            for (int i = 1; i < l.size(); i++) if ("system".equals(l.get(i)[0]) && l.get(i)[1].length() > bigLen) { big = i; bigLen = l.get(i)[1].length(); }
            if (big < 0) break;
            int excessChars = (total(l) - budget) * CHARS_PER_TOKEN;
            int keep = Math.max(KEEP_MIN, l.get(big)[1].length() - excessChars - CUT_NOTE.length());
            l.get(big)[1] = l.get(big)[1].substring(0, keep) + CUT_NOTE;
        }
        // 3) the newest question: keep its end
        if (total(l) > budget && lastUser >= 0) {
            String u = l.get(lastUser)[1];
            int excessChars = (total(l) - budget) * CHARS_PER_TOKEN;
            int keep = Math.max(KEEP_MIN, u.length() - excessChars);
            if (keep < u.length()) l.get(lastUser)[1] = "\u2026" + u.substring(u.length() - keep);
        }
        JSONArray out = new JSONArray();
        for (String[] m : l) out.put(new JSONObject().put("role", m[0]).put("content", m[1]));
        return out;
    }

    private static int total(List<String[]> l) {
        int n = 0;
        for (String[] m : l) n += tokens(m[1]) + PER_MESSAGE;
        return n;
    }
}
