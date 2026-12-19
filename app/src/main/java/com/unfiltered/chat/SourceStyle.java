package com.unfiltered.chat;

import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * v1.0.16: Great Source AI Editorial Research Atelier typography on top of Apple-style UI polish.
 * Bold headlines (>= 20 sp) use literary serif; UI controls and body use clean Apple-style sans-serif families
 * with SF-Pro-like tracking. Installed once on the window's root and re-run (debounced) on layout changes.
 */
final class SourceStyle {
    private SourceStyle() {}

    static final Typeface REGULAR = Typeface.create(StyleTokens.FONT_REGULAR, Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create(StyleTokens.FONT_LIGHT, Typeface.NORMAL);
    static final Typeface ITALIC = Typeface.create(StyleTokens.FONT_REGULAR, Typeface.ITALIC);
    static final Typeface MEDIUM_ITALIC = Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.ITALIC);
    static final Typeface SERIF_HEADING = Typeface.create(StyleTokens.FONT_EDITORIAL_SERIF, Typeface.BOLD);
    static final Typeface SERIF_ITALIC = Typeface.create(StyleTokens.FONT_EDITORIAL_SERIF, Typeface.BOLD_ITALIC);
    private static final Typeface MONO = Typeface.MONOSPACE, MONO_B = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);

    private static final Set<Typeface> exempt = Collections.newSetFromMap(new IdentityHashMap<Typeface, Boolean>());
    private static final Set<Typeface> ours = Collections.newSetFromMap(new IdentityHashMap<Typeface, Boolean>());
    static {
        ours.add(REGULAR); ours.add(MEDIUM); ours.add(LIGHT); ours.add(ITALIC);
        ours.add(MEDIUM_ITALIC); ours.add(SERIF_HEADING); ours.add(SERIF_ITALIC);
    }

    /** Typefaces that keep their own look (the gold script wordmark). */
    static void exempt(Typeface... tfs) { for (Typeface t : tfs) if (t != null) exempt.add(t); }

    static void apply(TextView t) {
        Typeface tf = t.getTypeface();
        if (tf != null && (ours.contains(tf) || exempt.contains(tf) || tf == MONO || tf == MONO_B)) return;
        float sp = t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity;
        int style = tf == null ? Typeface.NORMAL : tf.getStyle();
        boolean bold = (style & Typeface.BOLD) != 0, italic = (style & Typeface.ITALIC) != 0;
        Typeface nt;
        String fam = StyleTokens.familyFor(bold, sp);
        if (StyleTokens.FONT_EDITORIAL_SERIF.equals(fam)) nt = italic ? SERIF_ITALIC : SERIF_HEADING;
        else if (italic) nt = bold ? MEDIUM_ITALIC : ITALIC;
        else nt = StyleTokens.FONT_MEDIUM.equals(fam) ? MEDIUM : StyleTokens.FONT_LIGHT.equals(fam) ? LIGHT : REGULAR;
        t.setTypeface(nt);
        if (t.getLetterSpacing() == 0f) t.setLetterSpacing(StyleTokens.letterSpacingFor(sp));
        t.getPaint().setSubpixelText(true);
        t.getPaint().setAntiAlias(true);
    }

    static void polish(View v) {
        if (v == null) return;
        if (v instanceof TextView) apply((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0, n = g.getChildCount(); i < n; i++) polish(g.getChildAt(i));
        }
    }

    /** Polishes now and again (debounced, ~100 ms) after every layout change under root. */
    static void install(final View root) {
        if (root == null) return;
        polish(root);
        final boolean[] queued = {false};
        final Runnable run = () -> { queued[0] = false; polish(root); };
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                if (queued[0]) return;
                queued[0] = true;
                root.postDelayed(run, 100);
            }
        });
    }
}
