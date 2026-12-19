package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** v1.0.15 Part 9 luxury building blocks shared by every new screen and state (empty, loading, error). */
final class LuxeUi {
    private LuxeUi() {}

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    static GradientDrawable card(Context c, Theme th) {
        GradientDrawable g = new GoldTrim(GradientDrawable.Orientation.TOP_BOTTOM,
                th.night ? new int[]{0xD9DFC68E, 0xE6E7BF9C} : new int[]{0xEBFFFDF8, 0xE6F7EEDA});
        g.setCornerRadius(dp(c, StyleTokens.R_CARD));
        g.setStroke(dp(c, 1), th.fieldStroke);
        return g;
    }

    static GradientDrawable outline(Context c, Theme th, int fill, float radiusDp) {
        GradientDrawable g = new GoldTrim();
        g.setColor(fill);
        g.setCornerRadius(dp(c, StyleTokens.radius(radiusDp)));
        g.setStroke(dp(c, 1), th.fieldStroke);
        return g;
    }

    static GradientDrawable goldFill(Context c, boolean night) {
        GradientDrawable g = new GoldTrim(GradientDrawable.Orientation.TOP_BOTTOM, StyleTokens.GOLD_FILL);
        g.setCornerRadius(dp(c, StyleTokens.R_BUTTON));
        g.setStroke(dp(c, 1), night ? 0xFFFFE9A8 : 0xFFA8842A);
        return g;
    }

    static TextView text(Context c, Theme th, String s, float sp, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(th.fieldText);
        if (bold) t.setTypeface(Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.BOLD));
        t.setLetterSpacing(StyleTokens.letterSpacingFor(sp));
        return t;
    }

    static TextView goldTitle(Context c, Theme th, String s) {
        TextView t = text(c, th, s, LuxeTokens.T_TITLE, true);
        t.setTextColor(th.night ? 0xFFF3E2B3 : 0xFF7A5A12);
        return t;
    }

    static Button goldButton(Context c, Theme th, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.BLACK);
        b.setTextSize(LuxeTokens.T_CALLOUT);
        b.setTypeface(Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.BOLD));
        b.setMinHeight(dp(c, LuxeTokens.MIN_TOUCH_DP));
        b.setPadding(dp(c, 18), 0, dp(c, 18), 0);
        b.setBackground(goldFill(c, th.night));
        press(b);
        return b;
    }

    static TextView chip(Context c, Theme th, String label) {
        TextView t = text(c, th, label, LuxeTokens.T_CALLOUT, false);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 40));
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(outline(c, th, th.pillBg, LuxeTokens.R_CHIP));
        t.setClickable(true);
        t.setFocusable(true);
        press(t);
        return t;
    }

    static TextView dangerButton(Context c, Theme th, String label) {
        TextView t = chip(c, th, label);
        GradientDrawable g = new GoldTrim();
        g.setColor(th.night ? 0x33C0503A : 0x1FC0503A);
        g.setCornerRadius(dp(c, StyleTokens.R_BUTTON));
        g.setStroke(dp(c, 1.4f), LuxeTokens.DANGER);   // red keeps its meaning (not gold-trimmed)
        t.setBackground(g);
        t.setTextColor(th.night ? 0xFFFF8A8A : 0xFFA3261A);
        return t;
    }

    /**
     * Tactile press. The window-wide TapFx (v1.0.8) already gives every tappable view the press scale + one light haptic
     * tick on release, so this only makes sure the view is tappable and keeps exactly one haptic (no double ticks).
     */
    static void press(final View v) {
        v.setClickable(true);
        v.setHapticFeedbackEnabled(true);
    }

    /** Fades a view in (screens, panels, banners). */
    static void reveal(View v) {
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 8));
        v.setVisibility(View.VISIBLE);
        v.animate().alpha(1f).translationY(0).setDuration(LuxeTokens.MOTION_SLOW).start();
    }

    enum State { EMPTY, LOADING, ERROR }

    /** Finished empty / loading / error panel: gold-trimmed card, glyph, named title, plain body, optional action. */
    static LinearLayout statePanel(Context c, Theme th, State kind, String title, String body, String actionLabel, final Runnable action) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER_HORIZONTAL);
        p.setBackground(card(c, th));
        p.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), dp(c, 20));
        p.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (kind == State.LOADING) {
            ProgressBar bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(true);
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(LuxeTokens.GOLD));
            p.addView(bar, new LinearLayout.LayoutParams(dp(c, 160), dp(c, 6)));
        } else {
            TextView g = new TextView(c);
            g.setText(kind == State.ERROR ? "\u26A0" : "\u2726");
            g.setTextSize(28);
            g.setTextColor(kind == State.ERROR ? LuxeTokens.DANGER : LuxeTokens.GOLD);
            g.setGravity(Gravity.CENTER);
            p.addView(g);
        }
        TextView t = goldTitle(c, th, title);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(LuxeTokens.T_HEADLINE);
        t.setPadding(0, dp(c, 10), 0, dp(c, 4));
        p.addView(t);
        if (body != null && !body.isEmpty()) {
            TextView b = text(c, th, body, LuxeTokens.T_CALLOUT, false);
            b.setTextColor(th.hint);
            b.setGravity(Gravity.CENTER);
            p.addView(b);
        }
        if (actionLabel != null && action != null) {
            Button a = goldButton(c, th, actionLabel);
            a.setOnClickListener(v -> action.run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, LuxeTokens.MIN_TOUCH_DP));
            lp.topMargin = dp(c, 14);
            p.addView(a, lp);
        }
        p.setContentDescription(title + (body == null ? "" : ". " + body));
        return p;
    }
}
