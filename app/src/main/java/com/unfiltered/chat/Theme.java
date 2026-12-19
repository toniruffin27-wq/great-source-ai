package com.unfiltered.chat;

import android.graphics.Color;

/**
 * v1.0.17 Classic Source palette (Kate, Dec 19 2026: restore the original classic Source look, no dark blue).
 * Unified medium-pastel matte palette (identical in SEVZ, SourceBots, Great Source AI and SourceHub, wallpaper
 * and launcher icon): medium-pastel matte baby blue ONLY in the top ~15% band (#B8D9F2 -> #D3E7F7), flowing
 * smoothly into warm off-white / cream (#F7F3EA), soft matte pastel gold (#EFE1BD), then matte peach that starts
 * very light (#F8DFC9) and deepens toward the bottom (#F3C4A2 -> #E8A882). Matte gold accents #D4AF5A / #C69D45.
 * Same classic wallpaper in day and night
 * (the default theme is night), with the classic v1.0.7-v1.0.15 light chrome so text stays readable.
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

    public static final int[] CLASSIC_SKY = {
            0xFFB8D9F2, 0xFFD3E7F7, 0xFFF7F3EA, 0xFFEFE1BD, 0xFFF8DFC9, 0xFFF3C4A2, 0xFFE8A882};
    public static final float[] CLASSIC_SKY_POSITIONS = {0f, 0.15f, 0.30f, 0.48f, 0.66f, 0.83f, 1f};
    /** Fraction of the height where the medium-pastel baby-blue top band has fully become cream. */
    public static final float BABY_BLUE_BAND_END = 0.30f;
    public static final int MATTE_GOLD = 0xFFD4AF5A, MATTE_GOLD_DEEP = 0xFFC69D45;

    private Theme(boolean night) {
        // v1.0.17: the classic Source look is one light matte palette, so the dark-chrome branches (light text,
        // translucent black chips, charcoal nav bar) are never used; every screen keeps readable dark text.
        this.night = false;
        if (!night) {
            // v1.0.17 classic Source: pastel baby blue top band -> off-white/cream -> soft gold -> light-to-deeper peach
            baseTop = c("#B8D9F2"); baseMid = c("#EFE1BD"); baseBottom = c("#E8A882");
            skyColors = CLASSIC_SKY;
            skyPositions = CLASSIC_SKY_POSITIONS;
            hazeA = Color.argb(50, 255, 255, 255); hazeB = Color.argb(40, 255, 216, 190);
            starA = Color.rgb(198, 157, 69); starB = Color.rgb(212, 175, 90);
            lineRgb = 0xC69D45; geoAlpha = 0.10f; motifAlpha = 0.11f; lockAlpha = 0.28f;
            headerBg = c("#E8F7F3EA"); inputBarBg = c("#F2F7F3EA"); fieldBg = c("#FCF7F3EA"); fieldStroke = c("#C69D45");
            fieldText = c("#1A1A1A"); hint = c("#6B5838"); icon = c("#3A3A3A"); divider = 0x33A8842A; statusBar = c("#B8D9F2");
            sidebarBg = c("#E8F7F3EA"); sidebarStroke = c("#22000000"); pillBg = c("#F5F7F3EA"); rowBg = c("#B3F7F3EA");
            composerBg = c("#F2F7F3EA");
            lightStatusIcons = true;
            asstA = c("#EEEFF1"); asstB = c("#E4E5E8"); asstStroke = c("#D0D2D6"); asstText = c("#1A1A1A");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#FFF4F0"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#6B5838");
            dialogBg = c("#F7F7F3EA"); dialogText = c("#1A1A1A"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#F3E3B8"), c("#D4AF5A"), c("#C69D45"), c("#8F6E2E")};
            chartPanel = c("#CCFFFDF8"); chartAxis = c("#7A5A12"); chartText = c("#1A1A1A");
            chartSeries = new int[]{c("#C75A0E"), c("#3B2707"), c("#C9A13B"), c("#0E7C7B"), c("#6B3FA0"), c("#2D6A4F")};
        } else {
            // v1.0.17 classic Source (night uses the same classic wallpaper and chrome): pastel baby blue top band -> off-white/cream -> soft gold -> light-to-deeper peach
            baseTop = c("#B8D9F2"); baseMid = c("#EFE1BD"); baseBottom = c("#E8A882");
            skyColors = CLASSIC_SKY;
            skyPositions = CLASSIC_SKY_POSITIONS;
            hazeA = Color.argb(50, 255, 255, 255); hazeB = Color.argb(40, 255, 216, 190);
            starA = Color.rgb(198, 157, 69); starB = Color.rgb(212, 175, 90);
            lineRgb = 0xC69D45; geoAlpha = 0.10f; motifAlpha = 0.11f; lockAlpha = 0.28f;
            headerBg = c("#E8F7F3EA"); inputBarBg = c("#F2F7F3EA"); fieldBg = c("#FCF7F3EA"); fieldStroke = c("#C69D45");
            fieldText = c("#1A1A1A"); hint = c("#6B5838"); icon = c("#3A3A3A"); divider = 0x33A8842A; statusBar = c("#B8D9F2");
            sidebarBg = c("#E8F7F3EA"); sidebarStroke = c("#22000000"); pillBg = c("#F5F7F3EA"); rowBg = c("#B3F7F3EA");
            composerBg = c("#F2F7F3EA");
            lightStatusIcons = true;
            asstA = c("#EEEFF1"); asstB = c("#E4E5E8"); asstStroke = c("#D0D2D6"); asstText = c("#1A1A1A");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#FFF4F0"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#6B5838");
            dialogBg = c("#F7F7F3EA"); dialogText = c("#1A1A1A"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#F3E3B8"), c("#D4AF5A"), c("#C69D45"), c("#8F6E2E")};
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
