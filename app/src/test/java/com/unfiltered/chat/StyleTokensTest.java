package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

/** v1.0.16: Apple-style roundness, 4K metallic gold trim, Great Source AI editorial serif headings, and unified bold color grade. */
public class StyleTokensTest {
    static java.nio.file.Path res(String p) { java.nio.file.Path a = Paths.get(p); if (Files.exists(a)) return a; if (p.startsWith("app/")) { java.nio.file.Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; } return a; }
    static String src(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }
    static final String A = "app/src/main/java/com/unfiltered/chat/";

    @Test public void appleAndEditorialType() {
        assertEquals("sans-serif", StyleTokens.FONT_REGULAR);
        assertEquals("sans-serif-medium", StyleTokens.FONT_MEDIUM);
        assertEquals("sans-serif-light", StyleTokens.FONT_LIGHT);
        assertEquals("serif", StyleTokens.FONT_EDITORIAL_SERIF);
        assertEquals(StyleTokens.FONT_EDITORIAL_SERIF, StyleTokens.familyFor(true, 22));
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
        assertArrayEquals(new String[]{"#E6CB86", "#D4AF5A", "#C69D45", "#8F6E2E"}, StyleTokens.GOLD_STOPS_HEX);
        for (int i = 0; i < 4; i++) assertEquals((int) Long.parseLong("FF" + StyleTokens.GOLD_STOPS_HEX[i].substring(1), 16), StyleTokens.GOLD_STOPS[i]);
        assertEquals(StyleTokens.GOLD_STOPS.length, StyleTokens.GOLD_POSITIONS.length);
        assertEquals(0f, StyleTokens.trimDp(0), 0);
        for (float req : new float[]{1f, 1.5f, 2f, 3f}) { float t = StyleTokens.trimDp(req); assertTrue(t >= 1.25f && t <= 1.5f); }
        assertEquals(StyleTokens.HAIRLINE_DP, StyleTokens.trimDp(0.5f), 0);
        assertTrue(StyleTokens.isDanger(0xFFC0503A) && StyleTokens.isDanger(0xFFFF6B6B));
        assertFalse(StyleTokens.isDanger(0xFFD4AF37) || StyleTokens.isDanger(0xFFE8B949) || StyleTokens.isDanger(0x22000000));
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
        assertTrue(px.contains("<color name=\"plasma_stroke\">#D4AF5A</color>"));
        assertTrue(src("app/src/main/res/drawable/bg_plasma_button.xml").contains("22dp"));
        String gt = src(A + "GoldTrim.java");
        assertTrue(gt.contains("ANTI_ALIAS_FLAG") && gt.contains("StyleTokens.GOLD_STOPS") && gt.contains("HIGHLIGHT"));
    }
    @Test public void classicMattePaletteApplied() throws Exception {
        String t = src(A + "Theme.java");
        for (String hex : new String[]{"#B8D9F2", "#D3E7F7", "#F7F3EA", "#EFE1BD", "#F8DFC9", "#F3C4A2", "#E8A882", "#D4AF5A", "#C69D45"})
            assertTrue(hex, t.contains(hex));
        for (String dark : new String[]{"#0D2B6B", "#1B4FBF", "#081940"}) assertFalse(dark, t.contains(dark));
        assertTrue(src("app/src/main/res/values/plasma.xml").contains("<color name=\"plasma_fill\">#F2F7F3EA</color>"));
    }
    @Test public void safetyFiltersStillThere() throws Exception {
        assertTrue(Files.exists(res(A + "MediaSafety.java")));
        String m = src(A + "MainActivity.java");
        assertTrue(m.contains("ClipMaker.adult(prompt)"));
    }
}
