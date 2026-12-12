package com.unfiltered.chat;

/**
 * v1.0.13 Source suite style tokens (shared with Sevz and SourceBots; Great Source AI keeps its own background colours). Pure Java, unit-tested.
 *  - Apple-style type: clean humanist sans-serif (Android's sans-serif families), SF-Pro-like tracking and hierarchy.
 *  - Apple-style roundness: 22-24 dp pills and buttons, 18-20 dp cards and panels, 16 dp inputs.
 *  - Crisp 4K metallic gold trim: a multi-stop gold gradient stroke (1.25-1.5 dp, anti-aliased at full density) with a
 *    thin inner highlight, on buttons, cards, inputs, bars and frames.
 */
final class StyleTokens {
    private StyleTokens() {}

    // ---------- type ----------
    static final String FONT_REGULAR = "sans-serif", FONT_MEDIUM = "sans-serif-medium", FONT_LIGHT = "sans-serif-light";
    /** Text at or above this size (sp) that isn't bold uses the light weight (Apple's large display numbers / titles). */
    static final float LIGHT_FROM_SP = 34f;

    /** SF-Pro-like tracking (em): tighter for large text, slightly open for small text, neutral for body. */
    static float letterSpacingFor(float sizeSp) {
        if (sizeSp >= 28f) return -0.02f;
        if (sizeSp >= 20f) return -0.012f;
        if (sizeSp <= 12.5f) return 0.012f;
        return 0f;
    }

    /** Which family a text gets: bold -> medium (Apple semibold look), big non-bold -> light, everything else -> regular. */
    static String familyFor(boolean bold, float sizeSp) {
        if (bold) return FONT_MEDIUM;
        if (sizeSp >= LIGHT_FROM_SP) return FONT_LIGHT;
        return FONT_REGULAR;
    }

    // ---------- roundness (dp) ----------
    static final float R_PILL = 24f, R_BUTTON = 22f, R_CARD = 20f, R_PANEL = 18f, R_INPUT = 16f;
    /** Nothing rounded is sharper than an input field. */
    static final float R_MIN = R_INPUT;

    /** Apple-style radius for a requested one: keeps any larger radius, lifts anything smaller to the 16 dp floor. */
    static float radius(float requestedDp) { return Math.max(R_MIN, requestedDp); }

    // ---------- gold trim ----------
    static final String[] GOLD_STOPS_HEX = {"#FFF2B2", "#E6BE68", "#C89B3C", "#8F6B24"};
    static final int[] GOLD_STOPS = {0xFFFFF2B2, 0xFFE6BE68, 0xFFC89B3C, 0xFF8F6B24};
    static final float[] GOLD_POSITIONS = {0f, 0.35f, 0.7f, 1f};
    /** Fill for gold buttons (light to deep, same family as the trim). */
    static final int[] GOLD_FILL = {0xFFFFF2B2, 0xFFE6BE68, 0xFFC89B3C};
    static final float TRIM_MIN_DP = 1.25f, TRIM_MAX_DP = 1.5f, TRIM_DP = 1.4f, HAIRLINE_DP = 1.0f;
    /** Inner highlight line just inside the trim. */
    static final float HIGHLIGHT_DP = 0.6f;
    static final int HIGHLIGHT = 0x8CFFF2B2;

    /** Trim width (dp) for a requested stroke (dp): hairlines stay hairlines, everything else lands in 1.25-1.5 dp. */
    static float trimDp(float requestedDp) {
        if (requestedDp <= 0f) return 0f;
        if (requestedDp < 0.75f) return HAIRLINE_DP;
        return Math.max(TRIM_MIN_DP, Math.min(TRIM_MAX_DP, requestedDp <= 1.01f ? TRIM_DP : TRIM_MAX_DP));
    }

    /** Red warning / stop outlines keep their own colour (meaning); every other outline becomes gold trim. */
    static boolean isDanger(int argb) {
        int r = (argb >> 16) & 0xff, g = (argb >> 8) & 0xff, b = argb & 0xff;
        return r >= 150 && r - g >= 60 && r - b >= 60;
    }

    /** Opacity (0..1) of the gold trim for a requested outline colour: faint outlines become softer gold, never invisible. */
    static float trimAlpha(int argb) {
        int a = (argb >>> 24) & 0xff;
        if (a >= 0x80) return 1f;
        return a < 0x10 ? 0.55f : 0.7f;
    }
}
