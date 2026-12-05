package com.unfiltered.chat;

import android.graphics.Color;

/**
 * v1.0.0 palettes for the chat chrome over Max's sun (light) / moon-and-stars (dark) sky.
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

    private Theme(boolean night) {
        this.night = night;
        if (!night) {
            // v1.0.7: lock-screen / every-screen sky ends in light peach
            baseTop = c("#7EC8F0"); baseMid = c("#FFE5D4"); baseBottom = c("#FFD8BE");
            skyColors = new int[]{c("#7EC8F0"), c("#C4E6F8"), c("#FFE5D4"), c("#FFD8BE")};
            skyPositions = new float[]{0f, 0.35f, 0.72f, 1f};
            hazeA = Color.argb(50, 255, 255, 255); hazeB = Color.argb(40, 255, 216, 190);
            starA = Color.rgb(201, 161, 59); starB = Color.rgb(226, 194, 122);
            lineRgb = 0xA8842A; geoAlpha = 0.10f; motifAlpha = 0.11f; lockAlpha = 0.28f;
            headerBg = c("#E6FFFDF8"); inputBarBg = c("#F2FFFDF8"); fieldBg = c("#FFFFFFF8"); fieldStroke = c("#D0D0D0");
            fieldText = c("#1A1A1A"); hint = c("#6B5838"); icon = c("#3A3A3A"); divider = 0x33A8842A; statusBar = c("#7EC8F0");
            sidebarBg = c("#E8F7FFF2"); sidebarStroke = c("#22000000"); pillBg = c("#F5FFFFFF"); rowBg = c("#B3FFFFFF");
            composerBg = c("#F2FFFFFF");
            lightStatusIcons = true;
            asstA = c("#EEEFF1"); asstB = c("#E4E5E8"); asstStroke = c("#D0D2D6"); asstText = c("#1A1A1A");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#FFF4F0"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#6B5838");
            dialogBg = c("#F7FFFDF8"); dialogText = c("#1A1A1A"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#E9CF83"), c("#D4AF37"), c("#9A741E"), c("#6E5210")};
            chartPanel = c("#CCFFFDF8"); chartAxis = c("#7A5A12"); chartText = c("#1A1A1A");
            chartSeries = new int[]{c("#C75A0E"), c("#3B2707"), c("#C9A13B"), c("#0E7C7B"), c("#6B3FA0"), c("#2D6A4F")};
        } else {
            // v1.0.7: night sky keeps a dusky peach stop at the bottom
            baseTop = c("#1C1C20"); baseMid = c("#2A1C18"); baseBottom = c("#3D2A22");
            skyColors = new int[]{c("#1C1C20"), c("#181416"), c("#2A1C18"), c("#3D2A22")};
            skyPositions = new float[]{0f, 0.40f, 0.75f, 1f};
            hazeA = Color.argb(40, 40, 40, 50); hazeB = Color.argb(36, 80, 50, 40);
            starA = Color.WHITE; starB = Color.rgb(200, 215, 255);
            lineRgb = 0xD4AF37; geoAlpha = 0.06f; motifAlpha = 0.07f; lockAlpha = 0.22f;
            headerBg = c("#E6161618"); inputBarBg = c("#F0101012"); fieldBg = c("#CC2A2A2E"); fieldStroke = c("#3A3A40");
            fieldText = c("#F2F2F2"); hint = c("#9A9A9A"); icon = c("#E8E8E8"); divider = 0x33FFFFFF; statusBar = c("#1C1C20");
            sidebarBg = c("#F0141416"); sidebarStroke = c("#22FFFFFF"); pillBg = c("#CC2A2A2E"); rowBg = c("#99202022");
            composerBg = c("#F0161618");
            lightStatusIcons = false;
            asstA = c("#2C2C30"); asstB = c("#2A2A2E"); asstStroke = c("#3A3A40"); asstText = c("#F2F2F2");
            userA = c("#C75A0E"); userB = c("#C75A0E"); userStroke = c("#8A3E0A"); userText = Color.WHITE;
            userStrokeDp = 0f;
            sysBg = c("#CC1A0A0A"); sysStroke = c("#FF6B6B"); sysText = c("#FF8A8A");
            meta = c("#B8B8B8");
            dialogBg = c("#F01C1C20"); dialogText = c("#F2F2F2"); dialogAccent = c("#C75A0E");
            logo = new int[]{c("#FFF8EC"), c("#FAEBC8"), c("#D4AF37"), c("#9A741E")};
            chartPanel = c("#CC1C1C20"); chartAxis = c("#B8B8B8"); chartText = c("#F2F2F2");
            chartSeries = new int[]{c("#C75A0E"), c("#FFFFFF"), c("#F3D27A"), c("#0E7C7B"), c("#9FB7FF"), c("#E8A0FF")};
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
