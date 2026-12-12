package com.unfiltered.chat;

/**
 * Part 5 voice layer logic (engine-independent, never Google speech): VAD end-of-turn timing,
 * barge-in, and the live word-by-word transcript. Fed 20 ms frames from AudioRecord 16 kHz PCM
 * (with AcousticEchoCanceler) and partial/final text from an offline ASR adapter (sherpa-onnx).
 */
public final class VoiceTurn {
    public static final long MID_PAUSE_MS = 700;     // pauses up to this are "still thinking"
    public static final long END_OF_TURN_MS = 1200;  // silence this long commits the turn
    public static final long BARGE_IN_MS = 200;      // sustained speech over this stops the bot

    public enum Event { NONE, PAUSE, END_OF_TURN, BARGE_IN }

    private final long endOfTurnMs;
    private boolean speaking = false, botTalking = false, heardSpeech = false;
    private long speechStart = -1, silenceStart = -1;
    private boolean pauseFlagged = false;
    private final StringBuilder committed = new StringBuilder();
    private String partial = "";

    public VoiceTurn() { this(END_OF_TURN_MS); }
    public VoiceTurn(long endOfTurnMs) { this.endOfTurnMs = Math.max(MID_PAUSE_MS + 100, endOfTurnMs); }

    public void setBotTalking(boolean talking) { botTalking = talking; if (talking) speechStart = -1; }
    public boolean botTalking() { return botTalking; }

    /** One VAD frame. Returns what happened at this instant. */
    public Event frame(boolean voiced, long nowMs) {
        if (voiced) {
            silenceStart = -1; pauseFlagged = false;
            if (speechStart < 0) speechStart = nowMs;
            speaking = true;
            if (botTalking && nowMs - speechStart >= BARGE_IN_MS) {
                botTalking = false; heardSpeech = true;
                return Event.BARGE_IN;   // caller stops TTS + cancels stream, keeps listening
            }
            if (!botTalking) heardSpeech = true;
            return Event.NONE;
        }
        speechStart = -1;
        if (!speaking || !heardSpeech) return Event.NONE;
        if (silenceStart < 0) silenceStart = nowMs;
        long gap = nowMs - silenceStart;
        if (gap >= endOfTurnMs) { speaking = false; heardSpeech = false; silenceStart = -1; return Event.END_OF_TURN; }
        if (gap >= MID_PAUSE_MS && !pauseFlagged) { pauseFlagged = true; return Event.PAUSE; }
        return Event.NONE;
    }

    /** ASR partial for the current phrase (replaces the previous partial). */
    public void onPartial(String text) { partial = text == null ? "" : text.trim(); }
    /** ASR final for the phrase: appended to the transcript. */
    public void onFinal(String text) {
        String t = text == null ? "" : text.trim();
        if (!t.isEmpty()) { if (committed.length() > 0) committed.append(' '); committed.append(t); }
        partial = "";
    }
    /** What the live transcript screen shows right now, word by word. */
    public String liveText() {
        if (partial.isEmpty()) return committed.toString();
        return committed.length() == 0 ? partial : committed + " " + partial;
    }
    public String takeTurn() { onFinal(partial); String s = committed.toString(); committed.setLength(0); return s; }

    /** Sentence chunks for streaming TTS so speech starts on the first sentence. */
    public static java.util.List<String> sentenceChunks(String buffer) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int start = 0;
        for (int i = 0; i < buffer.length(); i++) {
            char c = buffer.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && (i + 1 == buffer.length() || buffer.charAt(i + 1) == ' ')) {
                String s = buffer.substring(start, i + 1).trim();
                if (!s.isEmpty()) out.add(s);
                start = i + 1;
            }
        }
        return out;
    }

    /** Engine choice guard: a Google recognizer package is never accepted as the voice engine. */
    public static boolean engineAllowed(String enginePackage) {
        if (enginePackage == null) return false;
        String p = enginePackage.toLowerCase(java.util.Locale.US);
        return !(p.contains("com.google") || p.contains("googlequicksearchbox"));
    }
}
