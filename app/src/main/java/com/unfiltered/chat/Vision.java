package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v1.0.8: pure logic for reading screenshots and pictures. A picture goes to the model as an image_url content part,
 * but only to a free vision-capable model. When no free vision model is available, she is offline, or Sev's brain /
 * the on-device model is answering, the picture's text is read on the tablet (ML Kit text recognition) and sent as
 * text with a note that only the text was read. No Android classes here so unit tests can run on a plain JVM.
 */
public final class Vision {
    private Vision() {}

    /** Default question when a picture is sent with no words. */
    public static final String DIAGNOSE_PROMPT = "Look at this screenshot, say plainly what the problem is and the exact fix.";
    /** Longest side of a picture sent to a model (JPEG), small enough to avoid request-size 400s. */
    public static final int MAX_SIDE = 1568;
    public static final int OCR_MAX_CHARS = 4000;
    public static final String OCR_HEADER = "[Only the text in the attached picture was read, on this tablet. The picture itself was not seen.]";
    public static final String NO_TEXT_NOTE = "[A picture was attached, but no model that can see pictures was available and no text could be read from it. Say so and ask her to describe it.]";

    /** New size so the longest side is at most max (never upscales). */
    public static int[] fit(int w, int h, int max) {
        int m = Math.max(w, h);
        if (m <= max || m <= 0) return new int[]{w, h};
        float s = (float) max / m;
        return new int[]{Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s))};
    }

    /** From OpenRouter's /models data: free models (id ends with :free) whose input_modalities include image. */
    public static JSONArray filterFreeVision(JSONArray data) {
        JSONArray out = new JSONArray();
        if (data == null) return out;
        for (int i = 0; i < data.length(); i++) {
            JSONObject m = data.optJSONObject(i);
            if (m == null) continue;
            if (!m.optString("id").endsWith(":free")) continue;
            JSONObject arch = m.optJSONObject("architecture");
            JSONArray in = arch == null ? null : arch.optJSONArray("input_modalities");
            boolean image = false;
            for (int k = 0; in != null && k < in.length(); k++) if ("image".equals(in.optString(k))) image = true;
            if (!image) continue;
            JSONArray outMods = arch.optJSONArray("output_modalities");
            if (outMods != null && !String.valueOf(outMods).contains("text")) continue;   // must answer in text
            out.put(m);
        }
        return out;
    }

    /** The model to send a picture to: the chosen one when it is a known free vision model, else the best live one, else null. */
    public static String resolve(String chosen, List<String> freeVisionRanked) {
        if (freeVisionRanked == null || freeVisionRanked.isEmpty()) return null;
        if (chosen != null && freeVisionRanked.contains(chosen)) return chosen;
        return freeVisionRanked.get(0);
    }

    /** The newest user message that carries a picture, or -1. msgs is the API message array. */
    public static int lastImageMessage(JSONArray msgs) {
        for (int i = msgs.length() - 1; i >= 0; i--) {
            JSONObject m = msgs.optJSONObject(i);
            if (m != null && "user".equals(m.optString("role")) && hasImagePart(m.opt("content"))) return i;
        }
        return -1;
    }

    public static boolean hasImagePart(Object content) {
        if (!(content instanceof JSONArray)) return false;
        JSONArray a = (JSONArray) content;
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.optJSONObject(i);
            if (p != null && "image_url".equals(p.optString("type"))) return true;
        }
        return false;
    }

    /** True when the picture was sent as an image_url part to the model. */
    public static boolean anyImage(JSONArray msgs) { return lastImageMessage(msgs) >= 0; }

    /**
     * Text-only copy of the messages: image_url parts are removed (llama-server and text models reject them with 400/500).
     * The last picture message gets the recognized text (or a short note when none) appended.
     */
    public static JSONArray withOcr(JSONArray msgs, String ocr) throws Exception {
        int last = lastImageMessage(msgs);
        JSONArray out = new JSONArray();
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m == null) continue;
            Object c = m.opt("content");
            if (!(c instanceof JSONArray)) { out.put(m); continue; }
            StringBuilder sb = new StringBuilder();
            JSONArray a = (JSONArray) c;
            for (int k = 0; k < a.length(); k++) {
                JSONObject p = a.optJSONObject(k);
                if (p != null && "text".equals(p.optString("type"))) { if (sb.length() > 0) sb.append("\n"); sb.append(p.optString("text")); }
            }
            if (i == last) sb.append("\n\n").append(ocrBlock(ocr));
            else if (hasImagePart(c)) sb.append("\n\n[A picture was attached earlier.]");
            out.put(new JSONObject().put("role", m.optString("role")).put("content", sb.toString()));
        }
        return out;
    }

    public static String ocrBlock(String ocr) {
        String t = ocr == null ? "" : ocr.trim();
        if (t.isEmpty()) return NO_TEXT_NOTE;
        if (t.length() > OCR_MAX_CHARS) t = t.substring(0, OCR_MAX_CHARS) + "\n\u2026(cut)";
        return OCR_HEADER + "\n" + t;
    }

    /** Short label for the badge when a picture made the request switch model. */
    public static String switchNote(String used) {
        String s = used == null ? "" : used;
        int slash = s.lastIndexOf('/');
        String n = (slash >= 0 ? s.substring(slash + 1) : s).replace(":free", "");
        return "Reading the picture with free vision model " + n;
    }

    /** Ids from a ranked JSON list, for tests. */
    public static List<String> ids(JSONArray a) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optJSONObject(i).optString("id").toLowerCase(Locale.US).equals("") ? "" : a.optJSONObject(i).optString("id"));
        return l;
    }
}
