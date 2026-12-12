package com.unfiltered.chat;

import org.junit.Test;
import static org.junit.Assert.*;

public class LuxeTokensTest {
    static final int[] DAY_SKY = {0xFF7EC8F0, 0xFFC4E6F8, 0xFFFFE5D4, 0xFFFFD8BE};
    @Test public void gradientEndsInSoftLightPeach() {
        assertTrue(LuxeTokens.isSoftPeach(LuxeTokens.PEACH_SOFT));
        assertTrue(LuxeTokens.isSoftPeach(LuxeTokens.PEACH_LIGHT));
        assertTrue(LuxeTokens.isSoftPeach(DAY_SKY[DAY_SKY.length - 1]));
        assertFalse(LuxeTokens.isSoftPeach(DAY_SKY[0]));
        assertFalse(LuxeTokens.isSoftPeach(0xFF3D2A22));
    }
    @Test public void nightGlowIsTranslucentPeach() {
        int g = LuxeTokens.nightGlowColor();
        assertEquals(LuxeTokens.NIGHT_GLOW_ALPHA, (g >>> 24));
        assertTrue(LuxeTokens.isSoftPeach(g | 0xFF000000));
        assertTrue(LuxeTokens.GLOW_HEIGHT > 0.2f && LuxeTokens.GLOW_HEIGHT < 0.5f);
    }
    @Test public void tabletLayout() {
        assertTrue(LuxeTokens.twoPane(1280));
        assertFalse(LuxeTokens.twoPane(600));
        assertEquals(720, LuxeTokens.readableWidthDp(1400));
        assertEquals(500, LuxeTokens.readableWidthDp(500));
        assertTrue(LuxeTokens.railWidthDp(1280) >= 260 && LuxeTokens.railWidthDp(1280) <= 320);
        assertTrue(LuxeTokens.artifactBeside(1280));
        assertFalse(LuxeTokens.artifactBeside(800));
    }
    @Test public void scalesAndTouch() {
        assertEquals(4, LuxeTokens.space(-3));
        assertEquals(48, LuxeTokens.space(99));
        assertTrue(LuxeTokens.MIN_TOUCH_DP >= 48);
        assertTrue(LuxeTokens.T_DISPLAY > LuxeTokens.T_TITLE && LuxeTokens.T_TITLE > LuxeTokens.T_BODY && LuxeTokens.T_BODY > LuxeTokens.T_CAPTION);
        assertTrue(LuxeTokens.PRESS_SCALE < 1f && LuxeTokens.PRESS_SCALE > 0.9f);
    }
}
