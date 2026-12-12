package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * v1.0.12: the shared Source suite UI module (same design in Great Source AI, Sevz and SourceBots):
 * a detailed double gold border around the app window (drawn on top, the wallpaper is never darkened)
 * and a small action pop-up card for Save / Delete / Download / Sent results.
 */
public final class SourceSuiteUi {
    private SourceSuiteUi() {}

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    /** Outer 2 dp gold line + inner 1 dp light-gold line, transparent inside (foreground only). */
    public static Drawable windowBorder(Context c) {
        GradientDrawable outer = new GoldTrim();
        outer.setColor(Color.TRANSPARENT);
        outer.setCornerRadius(dp(c, StyleTokens.R_CARD));   // v1.0.13: Apple-round frame, gold trim
        outer.setStroke(dp(c, 2), 0xFFD4AF37);
        GradientDrawable inner = new GoldTrim();
        inner.setColor(Color.TRANSPARENT);
        inner.setCornerRadius(dp(c, StyleTokens.R_CARD - 4));
        inner.setStroke(Math.max(1, dp(c, 1)), 0x99FFE9A8);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{outer, inner});
        int in = dp(c, 4);
        ld.setLayerInset(1, in, in, in, in);
        return ld;
    }

    /** A short pop-up card in the middle-bottom of the window (Saved, Deleted, Downloaded, Sent...). */
    public static void actionPopup(final FrameLayout host, String text, boolean night) {
        if (host == null || text == null || text.isEmpty()) return;
        Context c = host.getContext();
        final TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(15);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(night ? 0xFFF3E2B3 : 0xFF3A2A08);
        t.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
        GradientDrawable g = new GoldTrim();
        g.setColor(night ? 0xEE14100A : 0xF2FFF8EC);
        g.setCornerRadius(dp(c, StyleTokens.R_CARD));
        g.setStroke(dp(c, 2), 0xFFD4AF37);
        t.setBackground(g);
        t.setElevation(dp(c, 8));
        t.setContentDescription(text);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        lp.bottomMargin = dp(c, 110);
        host.addView(t, lp);
        t.setAlpha(0f);
        t.animate().alpha(1f).setDuration(160).start();
        t.postDelayed(() -> t.animate().alpha(0f).setDuration(220).withEndAction(() -> host.removeView(t)).start(), 1800);
        t.announceForAccessibility(text);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
}
