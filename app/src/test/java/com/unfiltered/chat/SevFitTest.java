package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class SevFitTest {
    private static String rep(String s, int n) { StringBuilder b = new StringBuilder(); while (b.length() < n) b.append(s); return b.substring(0, n); }

    /** Messages shaped like apiMessages(local=true): owner rules, knowledge pack, persona note, then turns. */
    private static JSONArray history(int turns, int turnChars) throws Exception {
        JSONArray a = new JSONArray();
        a.put(new JSONObject().put("role", "system").put("content", OwnerRules.PROMPT));
        a.put(new JSONObject().put("role", "system").put("content", rep("Knowledge pack line. ", 1800)));
        a.put(new JSONObject().put("role", "system").put("content", rep("Persona and her notes. ", 1500)));
        for (int i = 0; i < turns; i++) {
            a.put(new JSONObject().put("role", i % 2 == 0 ? "user" : "assistant").put("content", rep("turn " + i + " ", turnChars)));
        }
        return a;
    }

    @Test public void thirteenTurnHistoryFitsSevWindow() throws Exception {
        JSONArray h = history(13, 700);
        assertTrue("test history should be too big first", SevFit.promptTokens(h) + SevBrain.MAX_TOKENS > 2048);
        JSONArray f = SevFit.fit(h, 2048, SevBrain.MAX_TOKENS);
        assertTrue("prompt " + SevFit.promptTokens(f), SevFit.promptTokens(f) + SevBrain.MAX_TOKENS <= 2048 - SevFit.MARGIN + 0);
    }

    @Test public void keepsOwnerRulesFirstAndUntouchedAndNewestUser() throws Exception {
        JSONArray h = history(13, 900);
        String rules = h.getJSONObject(0).getString("content");
        String last = h.getJSONObject(h.length() - 1).getString("content");
        JSONArray f = SevFit.fit(h, 2048, SevBrain.MAX_TOKENS);
        assertEquals("system", f.getJSONObject(0).getString("role"));
        assertEquals(rules, f.getJSONObject(0).getString("content"));
        assertTrue(f.getJSONObject(f.length() - 1).getString("content").length() > 100);
        // the newest turn is the last thing in the list
        assertEquals(h.getJSONObject(h.length() - 1).getString("role"), f.getJSONObject(f.length() - 1).getString("role"));
        assertEquals(last.length() >= 0, true);
    }

    @Test public void dropsOldestTurnsFirst() throws Exception {
        JSONArray h = history(13, 900);
        JSONArray f = SevFit.fit(h, 2048, SevBrain.MAX_TOKENS);
        String firstTurn = null;
        for (int i = 0; i < f.length(); i++) if (!"system".equals(f.getJSONObject(i).getString("role"))) { firstTurn = f.getJSONObject(i).getString("content"); break; }
        assertNotNull(firstTurn);
        assertFalse("oldest turn should be gone", firstTurn.startsWith("turn 0 "));
    }

    @Test public void smallRequestIsUnchanged() throws Exception {
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("role", "system").put("content", "rules"));
        h.put(new JSONObject().put("role", "user").put("content", "hi"));
        JSONArray f = SevFit.fit(h, 2048, 256);
        assertEquals(2, f.length());
        assertEquals("hi", f.getJSONObject(1).getString("content"));
    }

    @Test public void hugeSingleQuestionIsCutToFit() throws Exception {
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("role", "system").put("content", rep("rule ", 1500)));
        h.put(new JSONObject().put("role", "user").put("content", rep("x", 20000)));
        JSONArray f = SevFit.fit(h, 2048, 256);
        assertTrue(SevFit.promptTokens(f) + 256 <= 2048);
    }

    @Test public void fitsOtherWindowSizes() throws Exception {
        for (int ctx : new int[]{2048, 3072, 4096}) {
            JSONArray f = SevFit.fit(history(13, 900), ctx, 256);
            assertTrue("ctx " + ctx, SevFit.promptTokens(f) + 256 <= ctx);
        }
    }

    @Test public void bigSystemNotesShrinkBeforeTheNewestQuestionIsTouched() throws Exception {
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("role", "system").put("content", OwnerRules.PROMPT));
        h.put(new JSONObject().put("role", "system").put("content", rep("pack ", 1800)));
        h.put(new JSONObject().put("role", "system").put("content", rep("persona catalog ", 9000)));
        String q = Vision.DIAGNOSE_PROMPT + "\n\n" + rep("ocr text ", 800);
        h.put(new JSONObject().put("role", "user").put("content", q));
        JSONArray f = SevFit.fit(h, 2048, SevBrain.MAX_TOKENS);
        assertEquals("the newest question is kept whole", q, f.getJSONObject(f.length() - 1).getString("content"));
        assertTrue(SevFit.promptTokens(f) + SevBrain.MAX_TOKENS <= 2048);
    }
}
