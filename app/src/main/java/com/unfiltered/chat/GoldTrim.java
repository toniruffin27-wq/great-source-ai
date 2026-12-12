package com.unfiltered.chat;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;

/**
 * v1.0.13: a GradientDrawable whose outline is drawn as crisp metallic gold trim (Source suite style).
 * Drop-in for {@code new GradientDrawable(...)}: the fill, gradient, corners and shape work exactly as before; every
 * {@code setStroke(...)} becomes an anti-aliased multi-stop gold gradient stroke (#FFF2B2 -> #E6BE68 -> #C89B3C -> #8F6B24,
 * 1.25-1.5 dp at full screen density) with a thin inner highlight. Red warning outlines keep their colour.
 * Corner radii get the Apple-style floor (16 dp) unless {@link #exactCorners()} is called.
 */
public class GoldTrim extends GradientDrawable {
    private static final float D = Resources.getSystem().getDisplayMetrics().density;
    private final Paint trim = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint hi = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF r = new RectF();
    private float strokePx, radiusPx; private int strokeColor; private boolean exact;
    private Shader shader; private int shW, shH;

    public GoldTrim() { super(); init(); }
    public GoldTrim(Orientation o, int[] colors) { super(o, colors); init(); }

    private void init() {
        trim.setStyle(Paint.Style.STROKE); hi.setStyle(Paint.Style.STROKE);
        hi.setColor(StyleTokens.HIGHLIGHT);
    }

    /** Keep the requested radius (for tiny badges / table cells). */
    public GoldTrim exactCorners() { exact = true; return this; }

    @Override public void setCornerRadius(float radius) {
        float px = exact || radius <= 0 ? radius : Math.max(radius, StyleTokens.radius(radius / D) * D);
        radiusPx = px;
        super.setCornerRadius(px);
    }

    @Override public void setStroke(int width, int color) {
        float reqDp = width <= 0 ? 0 : (width <= 1 ? 0.5f : width / D);
        strokePx = StyleTokens.trimDp(reqDp) * D;
        if (width > 0 && width <= 1) strokePx = Math.max(1f, StyleTokens.HAIRLINE_DP * D);
        strokeColor = color;
        shader = null;
        invalidateSelf();
    }

    @Override public void setStroke(int width, ColorStateList colors) {
        setStroke(width, colors == null ? 0 : colors.getDefaultColor());
    }

    @Override public void draw(Canvas c) {
        super.draw(c);
        if (strokePx <= 0 || ((strokeColor >>> 24) == 0)) return;
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        float h = strokePx / 2f;
        r.set(b.left + h, b.top + h, b.right - h, b.bottom - h);
        boolean oval = getShape() == OVAL;
        float rad = Math.max(0f, Math.min(radiusPx - h, Math.min(r.width(), r.height()) / 2f));
        trim.setStrokeWidth(strokePx);
        if (StyleTokens.isDanger(strokeColor)) { trim.setShader(null); trim.setColor(strokeColor); }
        else {
            if (shader == null || shW != b.width() || shH != b.height()) {
                shader = new LinearGradient(b.left, b.top, b.left + b.width() * 0.35f, b.bottom, StyleTokens.GOLD_STOPS, StyleTokens.GOLD_POSITIONS, Shader.TileMode.CLAMP);
                shW = b.width(); shH = b.height();
            }
            trim.setShader(shader);
            trim.setColor(0xFFFFFFFF);
            trim.setAlpha(Math.round(255 * StyleTokens.trimAlpha(strokeColor) * (getAlpha() / 255f)));
        }
        if (oval) c.drawOval(r, trim); else c.drawRoundRect(r, rad, rad, trim);
        // inner highlight: a fine light-gold line just inside the trim (the "metal edge" catch-light)
        float hw = Math.max(1f, StyleTokens.HIGHLIGHT_DP * D);
        if (strokePx >= 1.2f * D && !StyleTokens.isDanger(strokeColor)) {
            float in = strokePx + hw / 2f;
            r.set(b.left + in, b.top + in, b.right - in, b.bottom - in);
            if (r.width() > 0 && r.height() > 0) {
                hi.setStrokeWidth(hw);
                hi.setAlpha(Math.round(((StyleTokens.HIGHLIGHT >>> 24) & 0xff) * StyleTokens.trimAlpha(strokeColor) * (getAlpha() / 255f)));
                float ir = Math.max(0f, Math.min(radiusPx - in, Math.min(r.width(), r.height()) / 2f));
                if (oval) c.drawOval(r, hi); else c.drawRoundRect(r, ir, ir, hi);
            }
        }
    }
}
