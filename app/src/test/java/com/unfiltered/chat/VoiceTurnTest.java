package com.unfiltered.chat;

import static org.junit.Assert.*;
import org.junit.Test;

public class VoiceTurnTest {
    @Test public void midPauseDoesNotEndTurn() {
        VoiceTurn v = new VoiceTurn();
        for (long t = 0; t < 500; t += 20) assertEquals(VoiceTurn.Event.NONE, v.frame(true, t));
        VoiceTurn.Event last = VoiceTurn.Event.NONE; boolean paused = false;
        for (long t = 500; t < 1500; t += 20) { last = v.frame(false, t); if (last == VoiceTurn.Event.PAUSE) paused = true; assertNotEquals(VoiceTurn.Event.END_OF_TURN, last); }
        assertTrue(paused);
        assertEquals(VoiceTurn.Event.NONE, v.frame(true, 1500)); // she keeps talking
    }
    @Test public void endOfTurnAfter1200() {
        VoiceTurn v = new VoiceTurn();
        v.frame(true, 0); v.frame(true, 20);
        VoiceTurn.Event e = VoiceTurn.Event.NONE; long at = -1;
        for (long t = 40; t < 2000 && e != VoiceTurn.Event.END_OF_TURN; t += 20) { e = v.frame(false, t); at = t; }
        assertEquals(VoiceTurn.Event.END_OF_TURN, e);
        assertEquals(40 + 1200, at);
    }
    @Test public void bargeInAfter200ms() {
        VoiceTurn v = new VoiceTurn();
        v.setBotTalking(true);
        assertEquals(VoiceTurn.Event.NONE, v.frame(true, 0));
        assertEquals(VoiceTurn.Event.NONE, v.frame(true, 100));
        assertEquals(VoiceTurn.Event.BARGE_IN, v.frame(true, 200));
        assertFalse(v.botTalking());
    }
    @Test public void shortBlipNoBargeIn() {
        VoiceTurn v = new VoiceTurn();
        v.setBotTalking(true);
        v.frame(true, 0); v.frame(true, 100); v.frame(false, 120); v.frame(true, 140);
        assertEquals(VoiceTurn.Event.NONE, v.frame(true, 300));
        assertTrue(v.botTalking());
    }
    @Test public void liveTranscriptWordByWord() {
        VoiceTurn v = new VoiceTurn();
        v.onPartial("hello"); assertEquals("hello", v.liveText());
        v.onPartial("hello there"); assertEquals("hello there", v.liveText());
        v.onFinal("Hello there."); v.onPartial("how"); assertEquals("Hello there. how", v.liveText());
        assertEquals("Hello there. how", v.takeTurn());
        assertEquals("", v.liveText());
    }
    @Test public void chunksAndEngineGuard() {
        assertEquals(2, VoiceTurn.sentenceChunks("Hi there. How are you? still").size());
        assertFalse(VoiceTurn.engineAllowed("com.google.android.googlequicksearchbox"));
        assertTrue(VoiceTurn.engineAllowed("com.k2fsa.sherpa.onnx"));
    }
}
