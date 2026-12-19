package com.unfiltered.chat;

/**
 * v1.0.16 unified bold color grade + Great Source AI serif editorial atelier tokens (pure Java, unit-tested).
 * Shared ecosystem gradient: deep blue (#0D2B6B -> #1B4FBF) -> luminous sky (#4B8DF0 -> #8EC0FA) -> off-white
 * (#FAF7F2) -> bold warm peach (#FFAD7A -> #FF945E), with rich metallic gold (#E8B949 / #D49B2A) accents woven through.
 */
final class LuxeTokens {
    private LuxeTokens() {}

    // ---------- unified bold color grade ----------
    static final int BLUE_DEEP = 0xFF0D2B6B;
    static final int BLUE_ROYAL = 0xFF1B4FBF;
    static final int SKY_LUMINOUS = 0xFF4B8DF0;
    static final int SKY_LIGHT = 0xFF8EC0FA;
    static final int OFF_WHITE = 0xFFFAF7F2;
    static final int PEACH_WARM = 0xFFFFAD7A;
    static final int PEACH_BOLD = 0xFFFF945E;
    static final int GOLD_RICH = 0xFFE8B949;
    static final int GOLD_ANTIQUE = 0xFFD49B2A;

    /** Unified bold day gradient: deep blue -> royal -> luminous sky -> off-white -> bold warm peach. */
    static final int[] UNIFIED_DAY_STOPS = {
            BLUE_DEEP, BLUE_ROYAL, SKY_LUMINOUS, SKY_LIGHT, OFF_WHITE, PEACH_WARM, PEACH_BOLD
    };
    static final float[] UNIFIED_DAY_POSITIONS = {0f, 0.16f, 0.34f, 0.50f, 0.66f, 0.84f, 1f};

    /** Unified bold night gradient: midnight royal blue -> deep blue -> luminous mist -> warm peach horizon. */
    static final int[] UNIFIED_NIGHT_STOPS = {
            0xFF081940, BLUE_DEEP, BLUE_ROYAL, 0xFF3359A8, 0xFF7B5C62, 0xFFD47C52
    };
    static final float[] UNIFIED_NIGHT_POSITIONS = {0f, 0.20f, 0.42f, 0.62f, 0.82f, 1f};

    /** Warm peach used at the bottom horizon of every gradient. */
    static final int PEACH_SOFT = PEACH_WARM;
    static final int PEACH_LIGHT = 0xFFFFD0B0;
    /** Night horizon glow: warm peach at this alpha (0-255) rising from the bottom edge. */
    static final int NIGHT_GLOW_ALPHA = 0x66;
    /** Fraction of the height the horizon glow covers, measured from the bottom. */
    static final float GLOW_HEIGHT = 0.36f;
    static final int GOLD = GOLD_ANTIQUE, GOLD_LIGHT = GOLD_RICH, GOLD_DEEP = 0xFF8F6B24;
    static final int DANGER = 0xFFC0503A;

    static int nightGlowColor() { return (NIGHT_GLOW_ALPHA << 24) | (PEACH_BOLD & 0xFFFFFF); }

    /** True for warm peach tones (red high, green mid, blue lowest). */
    static boolean isSoftPeach(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return r >= 0xF0 && g >= 0x88 && g < r && b >= 0x50 && b < g;
    }

    // ---------- type (sp) and spacing (dp) for the Tab S11 ----------
    static final float T_DISPLAY = 34f, T_TITLE = 22f, T_HEADLINE = 17f, T_BODY = 15f, T_CALLOUT = 14f, T_CAPTION = 12f;
    static final int[] SPACE = {4, 8, 12, 16, 24, 32, 48};
    static int space(int step) { return SPACE[Math.max(0, Math.min(SPACE.length - 1, step))]; }
    static final float R_CHIP = 18f;

    // ---------- motion + touch ----------
    static final long MOTION_FAST = 120, MOTION_BASE = 180, MOTION_SLOW = 260;
    static final float PRESS_SCALE = 0.97f;
    static final int MIN_TOUCH_DP = 48;

    // ---------- tablet layout ----------
    /** Window widths at or above this (dp) dock the conversation rail beside the chat (two-pane). */
    static final int TWO_PANE_MIN_DP = 840;
    /** Window widths at or above this (dp) may show the artifact panel beside the chat (three columns). */
    static final int ARTIFACT_SIDE_MIN_DP = 1000;
    static boolean twoPane(int windowDp) { return windowDp >= TWO_PANE_MIN_DP; }
    static boolean artifactBeside(int windowDp) { return windowDp >= ARTIFACT_SIDE_MIN_DP; }
    static int railWidthDp(int windowDp) { return Math.max(260, Math.min(320, (int) (windowDp * 0.24f))); }
    static int artifactWidthDp(int windowDp) { return Math.max(360, Math.min(560, (int) (windowDp * 0.36f))); }
    /** Center message column: never wider than the 720 dp readable width. */
    static int readableWidthDp(int availableDp) { return Math.max(0, Math.min(ChatFlow.READABLE_WIDTH_DP, availableDp)); }
}
