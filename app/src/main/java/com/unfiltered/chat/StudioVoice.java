package com.unfiltered.chat;

import org.json.JSONObject;

/**
 * v1.0.20: Studio Cloud Voice is the ONLY speaking voice in Great Source AI.
 * Replies are read aloud by the Source Cloud AI Bridge (/ai/voice-turn) in one of six studio voices that Kate
 * picks with one tap in Settings > Voices. No phone / Android TextToSpeech voice, no Google Cloud voice,
 * no ElevenLabs, and no Termux / local Kokoro voice is used anywhere.
 * Pure Java (no Android classes) so plain JUnit tests can check it.
 */
final class StudioVoice {
    private StudioVoice() {}

    static final String PREF = "studioVoice";
    static final String DEFAULT = "coral";   // Eve

    /** Bridge voice IDs, in picker order. */
    static final String[] IDS = {"coral", "shimmer", "ash", "sage", "ballad", "verse"};
    /** Display names shown to Kate (same order as IDS). */
    static final String[] NAMES = {"Eve", "Ara", "Rex", "Sal", "Leo", "Una"};
    static final String[] DESCRIPTIONS = {
            "warm, balanced (default)",
            "bright, clear",
            "calm, deeper",
            "gentle, soft",
            "confident, smooth",
            "light, expressive",
    };

    static final String PREVIEW_TEXT = "Hello, I'm the Great Source. How can I help you today?";

    static boolean isValid(String id) {
        if (id == null) return false;
        for (String s : IDS) if (s.equals(id)) return true;
        return false;
    }

    /** Saved selection, or Eve (coral) when nothing valid is saved. Accepts display names too ("Eve" -> coral). */
    static String normalize(String saved) {
        if (saved == null) return DEFAULT;
        String s = saved.trim().toLowerCase(java.util.Locale.US);
        if (isValid(s)) return s;
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].toLowerCase(java.util.Locale.US).equals(s)) return IDS[i];
        return DEFAULT;
    }

    static int indexOf(String id) {
        String n = normalize(id);
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(n)) return i;
        return 0;
    }

    static String name(String id) { return NAMES[indexOf(id)]; }

    static String label(String id) {
        int i = indexOf(id);
        return NAMES[i] + " \u2013 " + DESCRIPTIONS[i];
    }

    /** JSON body sent to /ai/voice-turn: the cleaned reply text plus the selected studio voice. */
    static JSONObject body(String text, String voice) throws Exception {
        return SourceCloudBridge.voiceBody(text, normalize(voice));
    }
}
