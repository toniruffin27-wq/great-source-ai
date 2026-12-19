package com.unfiltered.chat;

import android.graphics.Color;

/**
 * v1.0.16 Great Source AI — Editorial Research Atelier over the unified bold ecosystem color grade:
 * deep blue (#0D2B6B -> #1B4FBF) -> luminous sky (#4B8DF0 -> #8EC0FA) -> off-white (#FAF7F2) ->
 * bold warm peach (#FFAD7A -> #FF945E), with rich metallic gold (#E8B949 / #D49B2A) woven through.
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
            // Unified bold day gradient: deep blue -> royal -> luminous sky -> off-white -> bold warm peach
            baseTop = c("#0D2B6B"); baseMid = c("#FAF7F2"); baseBottom = c("#FF945E");
            skyColors = new int[]{c("#0D2B6B"), c("#1B4FBF"), c("#4B8DF0"), c("#8EC0FA"), c("#FAF7F2"), c("#FFAD7A"), c("#FF945E")};
            skyPositions = new float[]{0f, 0.16f, 0.34f, 0.50f, 0.66f, 0.84f, 1f};
            hazeA = Color.argb(56, 250, 247, 242); hazeB = Color.argb(52, 255, 148, 94);
            starA = Color.rgb(232, 185, 73); starB = Color.rgb(255, 242, 178);
            lineRgb = 0xD49B2A; geoAlpha = 0.11f; motifAlpha = 0.12f; lockAlpha = 0.30f;
            headerBg = c("#EBFAF7F2"); inputBarBg = c("#F2FAF7F2"); fieldBg = c("#FCFAF7F2"); fieldStroke = c("#D49B2A");
            fieldText = c("#0E1A33"); hint = c("#5B4C38"); icon = c("#0D2B6B"); divider = 0x44D49B2A; statusBar = c("#0D2B6B");
            sidebarBg = c("#F0FAF7F2"); sidebarStroke = c("#44D49B2A"); pillBg = c("#F5FAF7F2"); rowBg = c("#CCFAF7F2");
            composerBg = c("#F5FAF7F2");
            lightStatusIcons = false;
            asstA = c("#F7FAF7F2"); asstB = c("#F0F4EFE8"); asstStroke = c("#E8B949"); asstText = c("#0E1A33");
            userA = c("#1B4FBF"); userB = c("#0D2B6B"); userStroke = c("#E8B949"); userText = Color.WHITE;
            userStrokeDp = 1.25f;
            sysBg = c("#FFF4EE"); sysStroke = c("#C0503A"); sysText = c("#8A2412");
            meta = c("#5B4C38");
            dialogBg = c("#FAFAF7F2"); dialogText = c("#0E1A33"); dialogAccent = c("#1B4FBF");
            logo = new int[]{c("#FFF2B2"), c("#E8B949"), c("#D49B2A"), c("#8F6B24")};
            chartPanel = c("#E6FAF7F2"); chartAxis = c("#0D2B6B"); chartText = c("#0E1A33");
            chartSeries = new int[]{c("#1B4FBF"), c("#D49B2A"), c("#FF945E"), c("#0D2B6B"), c("#4B8DF0"), c("#8F6B24")};
        } else {
            // Unified bold night gradient: deep royal midnight -> bold blue -> luminous mist -> warm peach horizon
            baseTop = c("#081940"); baseMid = c("#1B4FBF"); baseBottom = c("#D47C52");
            skyColors = new int[]{c("#081940"), c("#0D2B6B"), c("#1B4FBF"), c("#3359A8"), c("#7B5C62"), c("#D47C52")};
            skyPositions = new float[]{0f, 0.20f, 0.42f, 0.62f, 0.82f, 1f};
            hazeA = Color.argb(46, 75, 141, 240); hazeB = Color.argb(48, 255, 148, 94);
            starA = Color.rgb(255, 242, 178); starB = Color.rgb(142, 192, 250);
            lineRgb = 0xE8B949; geoAlpha = 0.08f; motifAlpha = 0.09f; lockAlpha = 0.26f;
            headerBg = c("#E60A1E4D"); inputBarBg = c("#EE081940"); fieldBg = c("#D9102659"); fieldStroke = c("#E8B949");
            fieldText = c("#FAF7F2"); hint = c("#B8CBE8"); icon = c("#FAF7F2"); divider = 0x44E8B949; statusBar = c("#081940");
            sidebarBg = c("#ED091B45"); sidebarStroke = c("#44E8B949"); pillBg = c("#D9122B63"); rowBg = c("#B80E2352");
            composerBg = c("#EE0A1E4D");
            lightStatusIcons = false;
            asstA = c("#E80E2352"); asstB = c("#E8132C66"); asstStroke = c("#E8B949"); asstText = c("#FAF7F2");
            userA = c("#1B4FBF"); userB = c("#0D2B6B"); userStroke = c("#E8B949"); userText = Color.WHITE;
            userStrokeDp = 1.25f;
            sysBg = c("#D93D1614"); sysStroke = c("#FF8A7A"); sysText = c("#FFE0D8");
            meta = c("#D4DFEE");
            dialogBg = c("#F50A1E4D"); dialogText = c("#FAF7F2"); dialogAccent = c("#E8B949");
            logo = new int[]{c("#FFF8EC"), c("#FFF2B2"), c("#E8B949"), c("#D49B2A")};
            chartPanel = c("#E00A1E4D"); chartAxis = c("#E8B949"); chartText = c("#FAF7F2");
            chartSeries = new int[]{c("#E8B949"), c("#8EC0FA"), c("#FFAD7A"), c("#FAF7F2"), c("#4B8DF0"), c("#FF945E")};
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
