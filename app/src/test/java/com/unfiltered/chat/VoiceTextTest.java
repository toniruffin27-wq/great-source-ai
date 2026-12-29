package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

/** v1.0.13: smooth voice helpers (ported from Sevz 0.1.24). */
public class VoiceTextTest {
    static byte[] wav(int rate, short[] s) {
        byte[] b = new byte[44 + s.length * 2];
        put(b, 0, "RIFF"); le32(b, 4, 36 + s.length * 2); put(b, 8, "WAVE"); put(b, 12, "fmt "); le32(b, 16, 16);
        le16(b, 20, 1); le16(b, 22, 1); le32(b, 24, rate); le32(b, 28, rate * 2); le16(b, 32, 2); le16(b, 34, 16);
        put(b, 36, "data"); le32(b, 40, s.length * 2);
        for (int i = 0; i < s.length; i++) le16(b, 44 + i * 2, s[i]);
        return b;
    }
    static void put(byte[] b, int o, String s) { byte[] x = s.getBytes(StandardCharsets.US_ASCII); System.arraycopy(x, 0, b, o, x.length); }
    static void le16(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
    static void le32(byte[] b, int o, int v) { le16(b, o, v); le16(b, o + 2, v >> 16); }

    @Test public void cleanReadsLikeAPerson() {
        assertEquals("Done! Here's the plan: first. second", VoiceText.clean("**Done!** Here's the plan:\n- first\n- second"));
        assertEquals("Okay, let me think", VoiceText.clean("Okay... let me think"));
        assertEquals("Look at the link now", VoiceText.clean("Look \uD83D\uDE00\u2728 at https://example.com/x now"));
        assertEquals("Line one. Line two", VoiceText.clean("Line one\nLine two"));
        assertEquals("", VoiceText.clean(null));
        assertEquals("See docs", VoiceText.clean("See [docs](https://x.y/z)"));
        // v1.0.21 fix: closing punctuation after a link stays, and a cut-off code fence is not read aloud
        assertEquals("See (the link).", VoiceText.clean("See (https://example.com/x)."));
        assertEquals("Go to the link, then stop.", VoiceText.clean("Go to https://example.com/x, then stop."));
        assertEquals("Visit the link.", VoiceText.clean("Visit www.example.org."));
        assertEquals("Code:", VoiceText.clean("Code:\n```\nint x = 1;\n"));
    }
    @Test public void chunksFlow() {
        List<String> ch = VoiceText.chunks("Hi. Yes. I can do that for you right now, Kate. It will take a moment. Then it's ready.", 40, 200);
        assertTrue(ch.size() >= 1);
        for (String c : ch) assertTrue(c.length() <= 200);
        List<String> fs = VoiceText.chunksFastStart("Right away, Kate. I can do that for you right now and it will take a moment. Then it's ready.", 40, 200);
        assertEquals("Right away, Kate.", fs.get(0));
        assertTrue(VoiceText.chunksFastStart("", 40, 200).isEmpty());
    }
    @Test public void pitchMigrationAndDefaults() {
        assertEquals(VoiceText.SOFT_PITCH, VoiceText.migratePitch(0.70f), 0.0001);
        assertEquals(VoiceText.SOFT_RATE, VoiceText.migrateRate(0.85f), 0.0001);
        assertEquals(VoiceText.MIN_PITCH, VoiceText.migratePitch(0.75f), 0.0001);
        assertEquals(1.0f, VoiceText.migratePitch(1.0f), 0.0001);
        assertTrue(VoiceText.SOFT_PITCH >= 0.85f && VoiceText.MIN_PITCH >= 0.8f);
    }
    @Test public void wavParseSmoothSilence() {
        byte[] w = wav(24000, new short[]{0, 0, 0, 0, 0, 0, 0, 0, 8000, 12000, 16000, 12000, 8000, 0, 0, 0, 0, 0});
        VoiceText.Wav p = VoiceText.parseWav(w);
        assertNotNull(p);
        assertEquals(24000, p.rate); assertEquals(1, p.channels); assertEquals(36, p.length);
        byte[] sm = VoiceText.smoothPcm(w, p, 200, 0, 1);
        assertEquals(10, sm.length);
        assertEquals(0, VoiceText.le16(sm, 0));   // faded in: no click
        assertNull(VoiceText.parseWav("RIFF....WAVEjunk".getBytes(StandardCharsets.US_ASCII)));
        assertNull(VoiceText.parseWav("<html>nope</html> padding padding padding padding".getBytes(StandardCharsets.US_ASCII)));
        assertEquals(5280, VoiceText.silence(24000, 1, 110).length);
    }
}
