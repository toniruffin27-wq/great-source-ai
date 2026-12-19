package com.unfiltered.chat;

/**
 * v1.0.18 final approved v7 velvety matte gold-to-dark-peach classic Source palette + Great Source AI editorial atelier tokens (pure Java, unit-tested).
 * #D6B874 -> #DFC68E -> #E7BF9C -> #DC9E74 -> #C97B50 -> #AE5B35, zero blue,
 * with engraved fine-line gold #7D5512 / #A47620 / #E2BE62.
 */
final class LuxeTokens {
    private LuxeTokens() {}

    // ---------- v1.0.18 final approved v7 velvety matte gold-to-dark-peach classic Source palette (all four Source apps) ----------
    static final int GOLD_TOP = 0xFFD6B874;
    static final int CHAMPAGNE = 0xFFDFC68E;
    static final int PEACH_LIGHT_MATTE = 0xFFE7BF9C;
    static final int PEACH_MEDIUM = 0xFFDC9E74;
    static final int PEACH_DEEP = 0xFFC97B50;
    static final int PEACH_DARK = 0xFFAE5B35;
    static final int ENGRAVED_DEEP = 0xFF7D5512;
    static final int ENGRAVED_MAIN = 0xFFA47620;
    static final int ENGRAVED_HIGHLIGHT = 0xFFE2BE62;
    static final int GOLD_MATTE = ENGRAVED_MAIN;
    static final int GOLD_MATTE_DEEP = ENGRAVED_DEEP;

    /** v7 gradient: velvety matte gold top -> champagne -> light-to-dark matte peach. */
    static final int[] CLASSIC_STOPS = {
            GOLD_TOP, CHAMPAGNE, PEACH_LIGHT_MATTE, PEACH_MEDIUM, PEACH_DEEP, PEACH_DARK
    };
    static final float[] CLASSIC_POSITIONS = {0f, 0.22f, 0.42f, 0.62f, 0.82f, 1f};

    /** Warm peach used at the bottom horizon of every gradient. */
    static final int PEACH_SOFT = PEACH_LIGHT_MATTE;
    static final int PEACH_LIGHT = 0xFFFFD0B0;
    /** Night horizon glow: warm peach at this alpha (0-255) rising from the bottom edge. */
    static final int NIGHT_GLOW_ALPHA = 0x66;
    /** Fraction of the height the horizon glow covers, measured from the bottom. */
    static final float GLOW_HEIGHT = 0.36f;
    static final int GOLD = GOLD_MATTE_DEEP, GOLD_LIGHT = GOLD_MATTE, GOLD_DEEP = 0xFF8F6B24;
    static final int DANGER = 0xFFC0503A;

    static int nightGlowColor() { return (NIGHT_GLOW_ALPHA << 24) | (PEACH_DEEP & 0xFFFFFF); }

    /** True for warm peach tones (red high, green mid, blue lowest). */
    static boolean isSoftPeach(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return r >= 0xE0 && g >= 0x88 && g < r && b >= 0x50 && b < g;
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
