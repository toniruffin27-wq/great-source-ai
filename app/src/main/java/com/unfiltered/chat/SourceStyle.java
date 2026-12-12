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
 * v1.0.13: Apple-style typography for every screen, button, input, card and dialog (Source suite style).
 * Walks a view tree and gives every TextView (Button and EditText included) the clean humanist sans-serif families from
 * {@link StyleTokens}: bold -> sans-serif-medium (semibold look), large -> sans-serif-light, body -> sans-serif, with
 * SF-Pro-like tracking. Installed once on the window's root, it re-runs (debounced) whenever the layout changes, so
 * views added later (messages, pages, pop-ups) get it too. Exempt typefaces (the gold script wordmark) are left alone.
 */
final class SourceStyle {
    private SourceStyle() {}

    static final Typeface REGULAR = Typeface.create(StyleTokens.FONT_REGULAR, Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create(StyleTokens.FONT_LIGHT, Typeface.NORMAL);
    static final Typeface ITALIC = Typeface.create(StyleTokens.FONT_REGULAR, Typeface.ITALIC);
    static final Typeface MEDIUM_ITALIC = Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.ITALIC);
    private static final Typeface MONO = Typeface.MONOSPACE, MONO_B = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);

    private static final Set<Typeface> exempt = Collections.newSetFromMap(new IdentityHashMap<Typeface, Boolean>());
    private static final Set<Typeface> ours = Collections.newSetFromMap(new IdentityHashMap<Typeface, Boolean>());
    static { ours.add(REGULAR); ours.add(MEDIUM); ours.add(LIGHT); ours.add(ITALIC); ours.add(MEDIUM_ITALIC); }

    /** Typefaces that keep their own look (the gold script wordmark). */
    static void exempt(Typeface... tfs) { for (Typeface t : tfs) if (t != null) exempt.add(t); }

    static void apply(TextView t) {
        Typeface tf = t.getTypeface();
        if (tf != null && (ours.contains(tf) || exempt.contains(tf) || tf == MONO || tf == MONO_B)) return;
        float sp = t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity;
        int style = tf == null ? Typeface.NORMAL : tf.getStyle();
        boolean bold = (style & Typeface.BOLD) != 0, italic = (style & Typeface.ITALIC) != 0;
        Typeface nt;
        if (italic) nt = bold ? MEDIUM_ITALIC : ITALIC;
        else {
            String fam = StyleTokens.familyFor(bold, sp);
            nt = StyleTokens.FONT_MEDIUM.equals(fam) ? MEDIUM : StyleTokens.FONT_LIGHT.equals(fam) ? LIGHT : REGULAR;
        }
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
