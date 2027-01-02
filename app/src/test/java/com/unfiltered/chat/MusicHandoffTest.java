package com.unfiltered.chat;

import org.junit.Test;
import static org.junit.Assert.*;

public class MusicHandoffTest {
    @Test public void parsesPlayOnSourceMusic() {
        MusicHandoff.Request r = MusicHandoff.parse("Play Bohemian Rhapsody on Source Music");
        assertNotNull(r);
        assertFalse(r.useLast);
        assertEquals("Bohemian Rhapsody", r.query);
        assertEquals("Bohemian Rhapsody", MusicHandoff.content(r, null, null));
    }

    @Test public void parsesPlayAndSave() {
        MusicHandoff.Request r = MusicHandoff.parse("play Golden Hour on Source Music and save it");
        assertNotNull(r);
        assertEquals("Golden Hour", r.query);
    }

    @Test public void parsesSendThisToSourceMusic() {
        MusicHandoff.Request r = MusicHandoff.parse("send this to Source Music");
        assertNotNull(r);
        assertTrue(r.useLast);
        assertEquals("https://music.youtube.com/watch?v=abc12345678",
                MusicHandoff.content(r, "Try this: https://music.youtube.com/watch?v=abc12345678", null));
    }

    @Test public void parsesHandOff() {
        MusicHandoff.Request r = MusicHandoff.parse("hand off to Source Music");
        assertNotNull(r);
        assertTrue(r.useLast);
        assertEquals("Bohemian Rhapsody", MusicHandoff.content(r, "Bohemian Rhapsody", "play Queen"));
    }

    @Test public void ignoresOrdinaryQuestions() {
        assertNull(MusicHandoff.parse("What is Source Music?"));
        assertNull(MusicHandoff.parse("Play something on YouTube Music"));
        assertNull(MusicHandoff.parse("send this to my bot Robert"));
    }

    @Test public void extractsYouTubeLinkAndStripsPunctuation() {
        assertEquals("https://youtu.be/abc12345678",
                MusicHandoff.extractYouTubeUrl("Listen: https://youtu.be/abc12345678."));
    }
}
