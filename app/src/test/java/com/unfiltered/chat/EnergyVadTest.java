package com.unfiltered.chat;

import org.junit.Test;
import static org.junit.Assert.*;

public class EnergyVadTest {
    static short[] tone(int amp) { short[] s = new short[EnergyVad.FRAME_SAMPLES]; for (int i = 0; i < s.length; i++) s[i] = (short) (amp * Math.sin(i * 0.3)); return s; }
    @Test public void frameIs20ms() { assertEquals(20, EnergyVad.frameMs()); }
    @Test public void speechVersusQuiet() {
        EnergyVad v = new EnergyVad();
        for (int i = 0; i < 30; i++) assertFalse(v.voiced(tone(60), EnergyVad.FRAME_SAMPLES));
        assertTrue(v.voiced(tone(4000), EnergyVad.FRAME_SAMPLES));
        assertFalse(v.voiced(new short[EnergyVad.FRAME_SAMPLES], EnergyVad.FRAME_SAMPLES));
    }
    @Test public void drivesVoiceTurnTiming() {
        EnergyVad v = new EnergyVad(); VoiceTurn t = new VoiceTurn(); long now = 0;
        for (int i = 0; i < 20; i++) { v.voiced(tone(50), 320); now += 20; }
        for (int i = 0; i < 25; i++) { t.frame(v.voiced(tone(5000), 320), now); now += 20; }
        VoiceTurn.Event last = VoiceTurn.Event.NONE; boolean paused = false;
        for (int i = 0; i < 70 && last != VoiceTurn.Event.END_OF_TURN; i++) { last = t.frame(v.voiced(tone(40), 320), now); if (last == VoiceTurn.Event.PAUSE) paused = true; now += 20; }
        assertTrue(paused);
        assertEquals(VoiceTurn.Event.END_OF_TURN, last);
    }
    @Test public void bargeInAfter200ms() {
        EnergyVad v = new EnergyVad(); VoiceTurn t = new VoiceTurn(); t.setBotTalking(true); long now = 0;
        for (int i = 0; i < 20; i++) { v.voiced(tone(50), 320); now += 20; }
        VoiceTurn.Event e = VoiceTurn.Event.NONE; int frames = 0;
        while (e != VoiceTurn.Event.BARGE_IN && frames < 50) { e = t.frame(v.voiced(tone(6000), 320), now); now += 20; frames++; }
        assertEquals(VoiceTurn.Event.BARGE_IN, e);
        assertTrue(frames * 20 >= 200 && frames * 20 <= 240);
    }
    @Test public void level() { assertEquals(0f, EnergyVad.level(0), 0.001f); assertTrue(EnergyVad.level(3000) > EnergyVad.level(100)); assertTrue(EnergyVad.level(1e9) <= 1f); }
}
