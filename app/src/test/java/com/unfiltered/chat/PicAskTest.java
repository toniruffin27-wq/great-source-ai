package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.junit.Test;

public class PicAskTest {
    private static String draw(String s) { PicAsk.Ask a = PicAsk.parse(s); return a != null && a.kind == PicAsk.DRAW ? a.subject : null; }
    private static String find(String s) { PicAsk.Ask a = PicAsk.parse(s); return a != null && a.kind == PicAsk.FIND ? a.subject : null; }

    @Test public void drawForms() {
        assertEquals("my grandma smiling in a garden", draw("Draw a portrait of my grandma smiling in a garden"));
        assertEquals("a castle at night", draw("can you generate an image of a castle at night?"));
        assertEquals("a woman with braids, golden hour", draw("make me a picture of a woman with braids, golden hour"));
        assertEquals("lion", draw("please draw a lion"));
        assertEquals("beach at sunset", draw("paint me a beach at sunset."));
        assertEquals("a man in a suit", draw("create a realistic portrait of a man in a suit"));
    }
    @Test public void findForms() {
        assertEquals("the Eiffel Tower", find("show me photos of the Eiffel Tower"));
        assertEquals("red foxes", find("find pictures of red foxes"));
        assertEquals("a Samsung Galaxy Tab S11", find("what does a Samsung Galaxy Tab S11 look like?"));
        assertEquals("Paris", find("pull up some images of Paris online"));
    }
    @Test public void notPictureRequests() {
        assertNull(PicAsk.parse("draw a conclusion from this data"));
        assertNull(PicAsk.parse("what is the capital of France"));
        assertNull(PicAsk.parse("make a video of a cat"));
        assertNull(PicAsk.parse(""));
        assertNull(PicAsk.parse(null));
    }
}
