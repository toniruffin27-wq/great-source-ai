package com.unfiltered.chat;

/**
 * v1.0.16 Samsung Galaxy Tab S11 tuning (pure Java, unit-tested): window class from the current window size
 * (works in split screen, pop-up windows and DeX), the highest display mode up to 120 Hz at the current resolution,
 * and stylus (S Pen) tool detection for hover feedback.
 */
final class TabletProfile {
    private TabletProfile() {}

    static final float MAX_HZ = 120f;
    static final int TOOL_TYPE_STYLUS = 2, TOOL_TYPE_ERASER = 4;   // MotionEvent constants

    enum Size { COMPACT, MEDIUM, EXPANDED }

    static final class Profile {
        final Size size; final boolean tabS11Panel, landscape; final int streamMaxDp, gutterDp, minTouchDp;
        Profile(Size s, boolean panel, boolean land, int stream, int gutter, int touch) { size = s; tabS11Panel = panel; landscape = land; streamMaxDp = stream; gutterDp = gutter; minTouchDp = touch; }
    }

    /** Material window size classes: < 600 dp compact, < 840 dp medium, else expanded. */
    static Size sizeOf(int widthDp) { return widthDp < 600 ? Size.COMPACT : widthDp < 840 ? Size.MEDIUM : Size.EXPANDED; }

    /** Tab S11's 2560 x 1600 panel (either orientation). */
    static boolean isTabS11Panel(int pxW, int pxH) { int a = Math.max(pxW, pxH), b = Math.min(pxW, pxH); return a == 2560 && b == 1600; }

    static Profile of(int widthDp, int heightDp, int panelPxW, int panelPxH) {
        Size s = sizeOf(widthDp);
        int gutter = s == Size.COMPACT ? 12 : s == Size.MEDIUM ? 20 : 28;
        int stream = s == Size.EXPANDED ? 720 : Math.max(0, widthDp - 2 * gutter);
        return new Profile(s, isTabS11Panel(panelPxW, panelPxH), widthDp > heightDp, stream, gutter, 48);
    }

    /**
     * Index into the supported modes of the mode to ask for: same resolution as now, highest refresh rate not above
     * maxHz (120). -1 when nothing fits.
     */
    static int pickMode(int[] w, int[] h, float[] hz, int curW, int curH, float maxHz) {
        int best = -1;
        for (int i = 0; i < hz.length; i++) {
            if (w[i] != curW || h[i] != curH || hz[i] > maxHz + 0.5f) continue;
            if (best < 0 || hz[i] > hz[best]) best = i;
        }
        return best;
    }

    static boolean isStylus(int toolType) { return toolType == TOOL_TYPE_STYLUS || toolType == TOOL_TYPE_ERASER; }

    static String describe(Profile p, float hz) {
        return (p.tabS11Panel ? "Tab S11 2560\u00D71600 panel" : "Display") + ", " + p.size.name().toLowerCase(java.util.Locale.US)
                + " window" + (p.landscape ? " (landscape)" : " (portrait)") + (hz > 0 ? ", " + Math.round(hz) + " Hz" : "");
    }
}
