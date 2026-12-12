package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

/** v1.0.13: Apple-style type, Apple-style roundness and 4K metallic gold trim tokens (and that GSAI's own colours stayed). */
public class StyleTokensTest {
    static String src(String p) throws Exception { return new String(Files.readAllBytes(Paths.get(p)), StandardCharsets.UTF_8); }
    static final String A = "app/src/main/java/com/unfiltered/chat/";

    @Test public void appleType() {
        assertEquals("sans-serif", StyleTokens.FONT_REGULAR);
        assertEquals("sans-serif-medium", StyleTokens.FONT_MEDIUM);
        assertEquals("sans-serif-light", StyleTokens.FONT_LIGHT);
        assertEquals(StyleTokens.FONT_MEDIUM, StyleTokens.familyFor(true, 15));
        assertEquals(StyleTokens.FONT_LIGHT, StyleTokens.familyFor(false, 40));
        assertEquals(StyleTokens.FONT_REGULAR, StyleTokens.familyFor(false, 15));
        assertTrue(StyleTokens.letterSpacingFor(30) < 0);
        assertTrue(StyleTokens.letterSpacingFor(22) < 0);
        assertEquals(0f, StyleTokens.letterSpacingFor(15), 0);
        assertTrue(StyleTokens.letterSpacingFor(12) > 0);
    }
    @Test public void appleRoundness() {
        assertTrue(StyleTokens.R_BUTTON >= 22 && StyleTokens.R_PILL <= 24 && StyleTokens.R_BUTTON <= StyleTokens.R_PILL);
        assertTrue(StyleTokens.R_PANEL >= 18 && StyleTokens.R_CARD <= 20);
        assertEquals(16f, StyleTokens.R_INPUT, 0);
        assertEquals(16f, StyleTokens.radius(8), 0);
        assertEquals(22f, StyleTokens.radius(22), 0);
    }
    @Test public void goldTrim() {
        assertArrayEquals(new String[]{"#FFF2B2", "#E6BE68", "#C89B3C", "#8F6B24"}, StyleTokens.GOLD_STOPS_HEX);
        for (int i = 0; i < 4; i++) assertEquals((int) Long.parseLong("FF" + StyleTokens.GOLD_STOPS_HEX[i].substring(1), 16), StyleTokens.GOLD_STOPS[i]);
        assertEquals(StyleTokens.GOLD_STOPS.length, StyleTokens.GOLD_POSITIONS.length);
        assertEquals(0f, StyleTokens.trimDp(0), 0);
        for (float req : new float[]{1f, 1.5f, 2f, 3f}) { float t = StyleTokens.trimDp(req); assertTrue(t >= 1.25f && t <= 1.5f); }
        assertEquals(StyleTokens.HAIRLINE_DP, StyleTokens.trimDp(0.5f), 0);
        assertTrue(StyleTokens.isDanger(0xFFC0503A) && StyleTokens.isDanger(0xFFFF6B6B));
        assertFalse(StyleTokens.isDanger(0xFFD4AF37) || StyleTokens.isDanger(0xFFC89B3C) || StyleTokens.isDanger(0x22000000));
        assertEquals(1f, StyleTokens.trimAlpha(0xFFD4AF37), 0);
        assertTrue(StyleTokens.trimAlpha(0x22000000) > 0.5f);
    }
    @Test public void appliedAcrossTheApp() throws Exception {
        String m = src(A + "MainActivity.java");
        assertTrue(m.contains("SourceStyle.install(frame);"));
        assertTrue(m.contains("SourceStyle.install(d.getWindow().getDecorView())"));
        assertTrue(m.contains("GradientDrawable g = new GoldTrim();   // v1.0.13: gold trim outline"));
        assertTrue(m.contains("g.setCornerRadius(dp(StyleTokens.R_BUTTON));"));
        for (String f : new String[]{"MainActivity.java", "Reply.java", "SourceSuiteUi.java", "DialogueScreen.java"})
            assertFalse(f, src(A + f).contains("new GradientDrawable("));
        String px = src("app/src/main/res/values/plasma.xml");
        assertTrue(px.contains("<color name=\"plasma_stroke\">#E6BE68</color>"));
        assertTrue(src("app/src/main/res/drawable/bg_plasma_button.xml").contains("22dp"));
        String gt = src(A + "GoldTrim.java");
        assertTrue(gt.contains("ANTI_ALIAS_FLAG") && gt.contains("StyleTokens.GOLD_STOPS") && gt.contains("HIGHLIGHT"));
    }
    @Test public void greatSourceBackgroundUnchanged() throws Exception {
        // Kate, Dec 12: only Sevz gets the colour change; Great Source AI keeps its own sky and peach.
        String t = src(A + "Theme.java");
        assertTrue(t.contains("baseTop = c(\"#7EC8F0\"); baseMid = c(\"#FFE5D4\"); baseBottom = c(\"#FFD8BE\");"));
        assertTrue(t.contains("baseTop = c(\"#1C1C20\"); baseMid = c(\"#2A1C18\"); baseBottom = c(\"#3D2A22\");"));
        assertTrue(src("app/src/main/res/values/plasma.xml").contains("<color name=\"plasma_fill\">#E60A1220</color>"));
    }
    @Test public void safetyFiltersStillThere() throws Exception {
        assertTrue(new java.io.File(A + "MediaSafety.java").exists());
        String m = src(A + "MainActivity.java");
        assertTrue(m.contains("ClipMaker.adult(prompt)"));
    }
}
