package com.unfiltered.chat;

/**
 * v1.0.15 Part 9 luxury visual tokens (pure Java, unit-tested), shared look for every screen and state.
 * Built on the Great Source AI lock-screen sky: the gradient always ends in soft light peach at the bottom
 * (day sky already does; night keeps its colours and gains a soft light-peach horizon glow), gold trim,
 * generously rounded controls, a Tab S11 type and spacing scale, and short tactile motion.
 */
final class LuxeTokens {
    private LuxeTokens() {}

    // ---------- colour ----------
    /** Soft light peach used at the bottom of every gradient (the lock-screen horizon). */
    static final int PEACH_SOFT = 0xFFFFD8BE;
    static final int PEACH_LIGHT = 0xFFFFE5D4;
    /** Night horizon glow: soft light peach at this alpha (0-255) rising from the bottom edge. */
    static final int NIGHT_GLOW_ALPHA = 0x59;
    /** Fraction of the height the horizon glow covers, measured from the bottom. */
    static final float GLOW_HEIGHT = 0.34f;
    static final int GOLD = 0xFFC89B3C, GOLD_LIGHT = 0xFFFFF2B2, GOLD_DEEP = 0xFF8F6B24;
    static final int DANGER = 0xFFC0503A;

    static int nightGlowColor() { return (NIGHT_GLOW_ALPHA << 24) | (PEACH_SOFT & 0xFFFFFF); }

    /** True for warm, light peach tones (red high, green mid-high, blue lowest). */
    static boolean isSoftPeach(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return r >= 0xF0 && g >= 0xC8 && g < r && b >= 0xA0 && b < g;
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
