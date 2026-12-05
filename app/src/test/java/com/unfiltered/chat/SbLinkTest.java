package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.junit.Test;

public class SbLinkTest {
    @Test public void removesFollowupMarkersAndEverythingAfter() {
        assertEquals("Here is the plan.", SbLink.clean("Here is the plan.\n<<<FOLLOWUPS>>>\nWhat next?\nAnything else?"));
    }
    @Test public void removesThinkBlocks() {
        assertEquals("Answer", SbLink.clean("<think>secret reasoning</think>Answer"));
        assertEquals("", SbLink.clean("<think>unfinished reasoning"));
    }
    @Test public void keepsActionLinesAsPlainText() {
        String t = "Do this:\nACTION|email|a@b.c|hi";
        assertEquals(t, SbLink.clean(t));
    }
    @Test public void emptyAndNullAreEmpty() { assertEquals("", SbLink.clean(null)); assertEquals("", SbLink.clean("  \n ")); }
    @Test public void capsLength() {
        StringBuilder b = new StringBuilder(); for (int i = 0; i < 30000; i++) b.append('x');
        assertEquals(SbLink.MAX, SbLink.clean(b.toString()).length());
    }
    @Test public void targetsOnlySourceBots() { assertEquals("com.sourcebots.app", SbLink.PACKAGE); }
}
