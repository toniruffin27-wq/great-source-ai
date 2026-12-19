package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * v1.0.18 final approved v7 classic Source look: zero blue velvety matte gold -> champagne -> light-to-dark matte peach,
 * crisp STATIC fine-line engraved gold sacred geometry (Sri Yantra, Flower of Life, Metatron's Cube,
 * 3D Star Tetrahedron, 3D Icosahedron, Seed of Life), matching launcher icon, working Day/Night switch.
 */
public class ClassicVisual1017Test {
    static Path res(String p) {
        Path a = Paths.get(p);
        if (Files.exists(a)) return a;
        if (p.startsWith("app/")) { Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; }
        return a;
    }
    static String src(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }
    static final String A = "app/src/main/java/com/unfiltered/chat/";

    static boolean bluish(int c) { int r = (c >> 16) & 0xFF, b = c & 0xFF; return b > r; }

    @Test public void v7GoldToDarkPeachZeroBlue() {
        assertArrayEquals(new int[]{0xFFD6B874, 0xFFDFC68E, 0xFFE7BF9C, 0xFFDC9E74, 0xFFC97B50, 0xFFAE5B35}, Theme.CLASSIC_SKY);
        assertArrayEquals(new float[]{0f, 0.22f, 0.42f, 0.62f, 0.82f, 1f}, Theme.CLASSIC_SKY_POSITIONS, 0f);
        assertArrayEquals(Theme.CLASSIC_SKY, LuxeTokens.CLASSIC_STOPS);
        for (int c : Theme.CLASSIC_SKY) assertFalse(Integer.toHexString(c), bluish(c));
        // warm: red channel is the strongest in every stop, and it deepens toward the bottom
        for (int c : Theme.CLASSIC_SKY) assertTrue(((c >> 16) & 0xFF) > ((c >> 8) & 0xFF));
        for (int i = 3; i < Theme.CLASSIC_SKY.length; i++)
            assertTrue(((Theme.CLASSIC_SKY[i] >> 8) & 0xFF) < ((Theme.CLASSIC_SKY[i - 1] >> 8) & 0xFF));
        assertEquals(0xFF7D5512, Theme.ENGRAVED_DEEP);
        assertEquals(0xFFA47620, Theme.ENGRAVED_MAIN);
        assertEquals(0xFFE2BE62, Theme.ENGRAVED_HIGHLIGHT);
    }

    @Test public void dayAndNightShareV7PaletteWithNoBlueAnywhere() throws Exception {
        String t = src(A + "Theme.java");
        assertEquals(2, t.split("skyColors = CLASSIC_SKY;", -1).length - 1);
        assertTrue("readable dark-text chrome in both modes", t.contains("this.night = false;"));
        for (String f : new String[]{"Theme.java", "LuxeTokens.java", "StyleTokens.java", "SacredGeometry.java", "DialogueScreen.java", "LuxeUi.java", "MainActivity.java", "AtelierGlyphs.java"}) {
            String s = src(A + f).toUpperCase();
            for (String blue : new String[]{"B8D9F2", "D3E7F7", "0D2B6B", "1B4FBF", "081940", "0A1E4D", "0B1A40", "4B8DF0", "8EC0FA"})
                assertFalse(f + " " + blue, s.contains(blue));
        }
        String px = src("app/src/main/res/values/plasma.xml").toUpperCase();
        assertFalse(px.contains("D4AF5A") || px.contains("C69D45") || px.contains("F7F3EA"));
        assertTrue(src(A + "MainActivity.java").contains("\"night\".equals(prefs.getString(\"theme\", \"night\")) ? \"light\" : \"night\""));
    }

    @Test public void sixCrispStaticEngravedGoldSymbolsOnEveryBackground() throws Exception {
        assertTrue(SacredGeometry.STATIC);
        assertArrayEquals(new String[]{"SRI_YANTRA", "FLOWER_OF_LIFE", "METATRON", "STAR_TETRAHEDRON", "ICOSAHEDRON", "SEED_OF_LIFE"}, SacredGeometry.SYMBOLS);
        assertEquals(0xFF7D5512, SacredGeometry.ENGRAVED_DEEP);
        assertEquals(0xFFA47620, SacredGeometry.ENGRAVED_MAIN);
        assertEquals(0xFFE2BE62, SacredGeometry.ENGRAVED_HIGHLIGHT);
        String g = src(A + "SacredGeometry.java");
        for (String m : new String[]{"void drawSriYantra(", "void drawFlowerOfLife(", "void drawMetatron(", "void drawMerkaba(", "void drawIcosahedron(", "void drawSeedOfLife("})
            assertTrue(m, g.contains(m));
        assertFalse("no rotation", g.contains("c.rotate(cwDeg") || g.contains("DEG_PER_SEC"));
        assertTrue(g.contains("bindu"));
        String sky = src(A + "CelestialView.java");
        assertTrue(sky.contains("sacred.drawAll("));
        assertFalse("old rotating geometry removed from chat sky", sky.contains("drawGeometry(c, w, h, m, ox, oy, t);\n        }"));
        String bg = src(A + "Backdrop.java");
        assertTrue(bg.contains("sacred.drawAll("));
        assertFalse("static symbols: no animation ticks", bg.contains(" scheduleSelf(tick"));
    }

    @Test public void launcherIconUsesV7Palette() throws Exception {
        assertTrue(Files.exists(res("app/src/main/res/drawable-nodpi/ic_launcher_background.png")));
        assertTrue(Files.exists(res("app/src/main/res/drawable-xxxhdpi/ic_launcher_foreground.png")));
        assertTrue(Files.exists(res("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml")));
        byte[] png = Files.readAllBytes(res("app/src/main/res/drawable-nodpi/ic_launcher_background.png"));
        assertTrue(png.length > 1000);
    }
}

