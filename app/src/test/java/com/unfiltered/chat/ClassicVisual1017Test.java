package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * v1.0.17 classic Source visuals: medium-pastel matte baby-blue top band (no dark blue) on the wallpaper and the
 * launcher icon, and the counter-rotating matte-gold Sri Yantra + tetrahedron geometry on every background.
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

    @Test public void classicBabyBlueTopBandNoDarkBlue() {
        assertArrayEquals(new int[]{0xFFB8D9F2, 0xFFD3E7F7, 0xFFF7F3EA, 0xFFEFE1BD, 0xFFF8DFC9, 0xFFF3C4A2, 0xFFE8A882}, Theme.CLASSIC_SKY);
        assertArrayEquals(new float[]{0f, 0.15f, 0.30f, 0.48f, 0.66f, 0.83f, 1f}, Theme.CLASSIC_SKY_POSITIONS, 0f);
        // baby blue only at the top: both top stops are blue-dominant and light, the band ends by 30% of the height
        for (int i = 0; i < 2; i++) {
            int c = Theme.CLASSIC_SKY[i];
            assertTrue(((c) & 0xFF) > ((c >> 16) & 0xFF));
            assertTrue(((c >> 16) & 0xFF) >= 0xB0);
        }
        assertTrue(Theme.CLASSIC_SKY_POSITIONS[1] <= 0.18f);
        // never dark: every stop stays light (luma high)
        for (int c : Theme.CLASSIC_SKY) {
            double l = 0.2126 * ((c >> 16) & 0xFF) + 0.7152 * ((c >> 8) & 0xFF) + 0.0722 * (c & 0xFF);
            assertTrue(Integer.toHexString(c), l > 150);
        }
        // peach deepens toward the bottom
        int p1 = Theme.CLASSIC_SKY[4], p3 = Theme.CLASSIC_SKY[6];
        assertTrue(((p3 >> 8) & 0xFF) < ((p1 >> 8) & 0xFF));
    }

    @Test public void dayAndNightUseClassicPaletteAndLightChrome() throws Exception {
        String t = src(A + "Theme.java");
        assertEquals(2, t.split("skyColors = CLASSIC_SKY;", -1).length - 1);
        assertTrue(t.contains("this.night = false;"));
        for (String dark : new String[]{"0D2B6B", "1B4FBF", "081940", "0A1E4D"}) {
            assertFalse(dark, t.contains(dark));
            assertFalse(dark, src("app/src/main/res/values/plasma.xml").contains(dark));
        }
    }

    @Test public void rotatingGoldSriYantraAndTetrahedronsOnEveryBackground() throws Exception {
        String g = src(A + "SacredGeometry.java");
        assertTrue(g.contains("drawSriYantra(") && g.contains("drawMerkaba(") && g.contains("drawTetrahedron("));
        assertTrue(g.contains("0xFFD4AF5A") && g.contains("0xFFC69D45"));
        assertTrue(SacredGeometry.clockwise(10f) > 0f);
        assertTrue(SacredGeometry.counterClockwise(10f) < 0f);
        assertTrue(SacredGeometry.clockwise(3f) > SacredGeometry.clockwise(1f));
        assertTrue(SacredGeometry.counterClockwise(3f) < SacredGeometry.counterClockwise(1f));
        String sky = src(A + "CelestialView.java");
        assertTrue(sky.contains("sacred.drawAll("));
        assertTrue(sky.contains("postInvalidateOnAnimation()"));
        String bg = src(A + "Backdrop.java");
        assertTrue(bg.contains("sacred.drawAll("));
        assertTrue(bg.contains("scheduleSelf(tick"));
        assertFalse(bg.contains("nightGlowColor()"));
    }

    @Test public void launcherIconUsesClassicPalette() throws Exception {
        assertTrue(Files.exists(res("app/src/main/res/drawable-nodpi/ic_launcher_background.png")));
        assertFalse(Files.exists(res("app/src/main/res/drawable/ic_launcher_background.xml")));
        byte[] png = Files.readAllBytes(res("app/src/main/res/drawable-nodpi/ic_launcher_background.png"));
        assertTrue(png.length > 1000);
        assertTrue(Files.exists(res("app/src/main/res/drawable-xxxhdpi/ic_launcher_foreground.png")));
        assertTrue(Files.exists(res("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml")));
    }
}
