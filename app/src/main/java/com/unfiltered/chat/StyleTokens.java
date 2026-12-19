package com.unfiltered.chat;

/**
 * v1.0.16 Source suite style tokens — Apple-style roundness & 4K metallic gold trim (#E8B949 / #D49B2A),
 * paired with Great Source AI's distinct serif editorial research atelier display typography. Pure Java, unit-tested.
 */
final class StyleTokens {
    private StyleTokens() {}

    // ---------- type ----------
    static final String FONT_REGULAR = "sans-serif", FONT_MEDIUM = "sans-serif-medium", FONT_LIGHT = "sans-serif-light";
    /** Distinct Great Source AI editorial atelier display & headline family (literary serif). */
    static final String FONT_EDITORIAL_SERIF = "serif";
    /** Text at or above this size (sp) that isn't bold uses the light weight (Apple's large display numbers / titles). */
    static final float LIGHT_FROM_SP = 34f;
    /** Editorial headings at or above this size (sp) when bold use Great Source AI's literary serif. */
    static final float SERIF_HEADING_FROM_SP = 20f;

    /** SF-Pro-like tracking (em): tighter for large text, slightly open for small text, neutral for body. */
    static float letterSpacingFor(float sizeSp) {
        if (sizeSp >= 28f) return -0.02f;
        if (sizeSp >= 20f) return -0.012f;
        if (sizeSp <= 12.5f) return 0.012f;
        return 0f;
    }

    /** Which family a text gets: bold headlines -> editorial serif, bold UI -> medium, big non-bold -> light, body -> regular. */
    static String familyFor(boolean bold, float sizeSp) {
        if (bold && sizeSp >= SERIF_HEADING_FROM_SP) return FONT_EDITORIAL_SERIF;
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

    // ---------- 4K metallic gold trim ----------
    static final String[] GOLD_STOPS_HEX = {"#E6CB86", "#D4AF5A", "#C69D45", "#8F6E2E"};   // v1.0.17 matte gold
    static final int[] GOLD_STOPS = {0xFFE6CB86, 0xFFD4AF5A, 0xFFC69D45, 0xFF8F6E2E};
    static final float[] GOLD_POSITIONS = {0f, 0.35f, 0.7f, 1f};
    /** Fill for gold buttons (light to deep, same family as the trim). */
    static final int[] GOLD_FILL = {0xFFE6CB86, 0xFFD4AF5A, 0xFFC69D45};
    static final float TRIM_MIN_DP = 1.25f, TRIM_MAX_DP = 1.5f, TRIM_DP = 1.4f, HAIRLINE_DP = 1.0f;
    /** Inner highlight line just inside the trim. */
    static final float HIGHLIGHT_DP = 0.6f;
    static final int HIGHLIGHT = 0x66F3E3B8;   // soft matte highlight, no glossy glare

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
