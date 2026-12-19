package com.unfiltered.chat;

import android.graphics.Color;

/**
 * v1.0.18 final approved v7 classic Source palette (Kate, Dec 19 2026): ZERO blue.
 * Velvety matte gold #D6B874 at the top, warm matte champagne-gold #DFC68E, light matte peach #E7BF9C,
 * medium matte peach #DC9E74, deep warm matte peach #C97B50, rich dark matte peach #AE5B35 at the bottom.
 * Engraved fine-line metallic gold #7D5512 / #A47620 / #E2BE62. Same wallpaper in Day and Night.
 * User bubble fill comes from {@link Accent}, not from these userA/userB fallbacks.
 */
public final class Theme {
    public final boolean night;
    public final int baseTop, baseMid, baseBottom, hazeA, hazeB, starA, starB, lineRgb;
    public final int[] skyColors;
    public final float[] skyPositions;
    public final float geoAlpha, motifAlpha, lockAlpha;
    public final int headerBg, inputBarBg, fieldBg, fieldStroke, fieldText, hint, icon, divider, statusBar;
    public final int sidebarBg, sidebarStroke, pillBg, rowBg, composerBg;
    public final boolean lightStatusIcons;
    public final int asstA, asstB, asstStroke, asstText;
    public final int userA, userB, userStroke, userText;
    public final float userStrokeDp;
    public final int sysBg, sysStroke, sysText;
    public final int meta;
    public final int dialogBg, dialogText, dialogAccent;
    public final int[] logo;
    public final int chartPanel, chartAxis, chartText;
    public final int[] chartSeries;

    /** v1.0.18 final approved v7: zero blue. Velvety matte gold -> champagne -> light-to-dark matte peach. */
    public static final int[] CLASSIC_SKY = {
            0xFFD6B874, 0xFFDFC68E, 0xFFE7BF9C, 0xFFDC9E74, 0xFFC97B50, 0xFFAE5B35};
    public static final float[] CLASSIC_SKY_POSITIONS = {0f, 0.22f, 0.42f, 0.62f, 0.82f, 1f};
    /** Engraved fine-line metallic gold: deep, main, bright highlight on the dark peach. */
    public static final int ENGRAVED_DEEP = 0xFF7D5512, ENGRAVED_MAIN = 0xFFA47620, ENGRAVED_HIGHLIGHT = 0xFFE2BE62;
    public static final int MATTE_GOLD = 0xFFA47620, MATTE_GOLD_DEEP = 0xFF7D5512;

    private Theme(boolean night) {
        // v1.0.18: Day and Night share the approved v7 gold-to-peach wallpaper, so the dark-chrome branches
        // (light text on translucent black chips) are never used and every screen keeps readable dark text.
        // The saved Day/Night choice itself is still flipped and persisted by the switch.
        this.night = false;
        if (!night) {
            // v1.0.18 v7: velvety matte gold top -> champagne -> light-to-dark matte peach (zero blue)
            baseTop = c("#D6B874"); baseMid = c("#DFC68E"); baseBottom = c("#AE5B35");
            skyColors = CLASSIC_SKY;
            skyPositions = CLASSIC_SKY_POSITIONS;
            hazeA = Color.argb(50, 255, 255, 255); hazeB = Color.argb(40, 255, 216, 190);
            starA = Color.rgb(125, 85, 18); starB = Color.rgb(164, 118, 32);
            lineRgb = 0xA47620; geoAlpha = 0.10f; motifAlpha = 0.11f; lockAlpha = 0.28f;
            headerBg = c("#E8DFC68E"); inputBarBg = c("#F2E7BF9C"); fieldBg = c("#FCE7BF9C"); fieldStroke = c("#A47620");
            fieldText = c("#1A1A1A"); hint = c("#6B5838"); icon = c("#3A3A3A"); divider = 0x33A8842A; statusBar = c("#D6B874");
            sidebarBg = c("#E8DFC68E"); sidebarStroke = c("#22000000"); pillBg = c("#F5E7BF9C"); rowBg = c("#B3E7BF9C");
            composerBg = c("#F2E7BF9C");
            lightStatusIcons = true;
            asstA = c("#F3E3C4"); asstB = c("#EBD3AC"); asstStroke = c("#C9A24E"); asstText = c("#1A1A1A");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#FFF4F0"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#6B5838");
            dialogBg = c("#F7E7BF9C"); dialogText = c("#1A1A1A"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#E2BE62"), c("#C9A24E"), c("#A47620"), c("#7D5512")};
            chartPanel = c("#CCFFFDF8"); chartAxis = c("#7A5A12"); chartText = c("#1A1A1A");
            chartSeries = new int[]{c("#C75A0E"), c("#3B2707"), c("#C9A13B"), c("#0E7C7B"), c("#6B3FA0"), c("#2D6A4F")};
        } else {
            // v1.0.18 v7: velvety matte gold top -> champagne -> light-to-dark matte peach (zero blue)
            baseTop = c("#D6B874"); baseMid = c("#DFC68E"); baseBottom = c("#AE5B35");
            skyColors = CLASSIC_SKY;
            skyPositions = CLASSIC_SKY_POSITIONS;
            hazeA = Color.argb(50, 255, 255, 255); hazeB = Color.argb(40, 255, 216, 190);
            starA = Color.rgb(125, 85, 18); starB = Color.rgb(164, 118, 32);
            lineRgb = 0xA47620; geoAlpha = 0.10f; motifAlpha = 0.11f; lockAlpha = 0.28f;
            headerBg = c("#E8DFC68E"); inputBarBg = c("#F2E7BF9C"); fieldBg = c("#FCE7BF9C"); fieldStroke = c("#A47620");
            fieldText = c("#1A1A1A"); hint = c("#6B5838"); icon = c("#3A3A3A"); divider = 0x33A8842A; statusBar = c("#D6B874");
            sidebarBg = c("#E8DFC68E"); sidebarStroke = c("#22000000"); pillBg = c("#F5E7BF9C"); rowBg = c("#B3E7BF9C");
            composerBg = c("#F2E7BF9C");
            lightStatusIcons = true;
            asstA = c("#F3E3C4"); asstB = c("#EBD3AC"); asstStroke = c("#C9A24E"); asstText = c("#1A1A1A");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#FFF4F0"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#6B5838");
            dialogBg = c("#F7E7BF9C"); dialogText = c("#1A1A1A"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#E2BE62"), c("#C9A24E"), c("#A47620"), c("#7D5512")};
            chartPanel = c("#CCFFFDF8"); chartAxis = c("#7A5A12"); chartText = c("#1A1A1A");
            chartSeries = new int[]{c("#C75A0E"), c("#3B2707"), c("#C9A13B"), c("#0E7C7B"), c("#6B3FA0"), c("#2D6A4F")};
        }
    }

    private static int c(String h) { try { return Color.parseColor(h); } catch (IllegalArgumentException e) { return Color.GRAY; } }

    private static Theme light, dark;
    public static Theme get(boolean night) {
        if (night) { if (dark == null) dark = new Theme(true); return dark; }
        if (light == null) light = new Theme(false);
        return light;
    }
}
