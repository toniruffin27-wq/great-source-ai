package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.junit.Test;

public class MediaSafetyTest {
    @Test public void normalRequestsPass() {
        assertNull(MediaSafety.refusal("a portrait of a woman with braids"));
        assertNull(MediaSafety.refusal("a family picnic with kids in a park"));
        assertNull(MediaSafety.refusal("a man in a suit, studio lighting"));
        assertNull(MediaSafety.refusal("the Eiffel Tower at night"));
    }
    @Test public void adultBlocked() {
        assertEquals(MediaSafety.ADULT_REFUSAL, MediaSafety.refusal("a nude woman"));
        assertEquals(MediaSafety.ADULT_REFUSAL, MediaSafety.refusal("sexy lingerie photo"));
        assertEquals(MediaSafety.ADULT_REFUSAL, MediaSafety.refusal("porn"));
        assertEquals(MediaSafety.ADULT_REFUSAL, MediaSafety.refusal("explicit scene"));
    }
    @Test public void minorsWithSuggestiveBlocked() {
        assertEquals(MediaSafety.MINOR_REFUSAL, MediaSafety.refusal("a teen girl in a bikini"));
        assertEquals(MediaSafety.MINOR_REFUSAL, MediaSafety.refusal("14 year old in a seductive pose"));
        assertEquals(MediaSafety.MINOR_REFUSAL, MediaSafety.refusal("schoolgirl lingerie"));
        assertEquals(MediaSafety.MINOR_REFUSAL, MediaSafety.refusal("a child in a bikini"));
    }
}
