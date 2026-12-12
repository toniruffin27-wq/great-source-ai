package com.unfiltered.chat;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Adapted from Max's Sevz CelestialView (v0.1.4): decorative animated sky, hidden from TalkBack.
 *  LIGHT: day sky with a gently pulsing golden sun and slowly turning rays.
 *  DARK : charcoal night sky with a shimmering moon and twinkling stars (kept subtle so chat text stays readable).
 *  Both : faint sacred geometry turning very slowly.
 * Stops when the window is hidden or the activity calls setAnimating(false).
 * Draws one still frame when "Moving background" is off or Android "Remove animations" is on.
 */
public class CelestialView extends View {
    private LinearGradient peachGlow; private int glowH = -1;   // v1.0.15 night horizon glow
    private final boolean night;
    private final float dens;
    private boolean animating = true, attachedVisible = true, allowMotion;
    private final long t0 = SystemClock.uptimeMillis();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader sky;
    private int skyW = -1, skyH = -1;
    private Shader sunHalo, sunBody, moonHalo, moonBody, moonSweep;
    private float sunHaloR = -1, moonHaloR = -1, moonSweepX = Float.NaN;
    private float shaderOx, shaderOy, shaderR;
    private final android.graphics.Path moonClip = new android.graphics.Path();

    private final Sacred.Art flower, metatron, hexagram, seed, hexSmall;
    private final float[] sx, sy, sr, sph, ssp;
    private final boolean geo;

    public CelestialView(Context c, boolean night, boolean geo, boolean allowMotion) {
        super(c);
        this.night = night;
        this.geo = geo;
        this.allowMotion = allowMotion;
        dens = c.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
        setClickable(false);
        int gold = night ? 0xD4AF37 : 0x9A6B00;
        flower = new Sacred.Art(Sacred.Kind.FLOWER_OF_LIFE, night ? 0.10f : 0.14f, Sacred.Place.CENTER, 1f, dens, 1.0f, gold);
        metatron = new Sacred.Art(Sacred.Kind.METATRON, night ? 0.09f : 0.12f, Sacred.Place.CENTER, 1f, dens, 0.9f, gold);
        hexagram = new Sacred.Art(Sacred.Kind.HEXAGRAM, night ? 0.16f : 0.20f, Sacred.Place.CENTER, 1f, dens, 1.1f, night ? 0xC8D0E0 : 0xB8860B);
        seed = new Sacred.Art(Sacred.Kind.SEED_OF_LIFE, night ? 0.11f : 0.14f, Sacred.Place.CENTER, 1f, dens, 0.9f, gold);
        hexSmall = new Sacred.Art(Sacred.Kind.HEXAGRAM, night ? 0.12f : 0.16f, Sacred.Place.CENTER, 1f, dens, 0.9f, gold);
        line.setStyle(Paint.Style.STROKE);
        Random r = new Random(1618);
        int n = night ? 90 : 0;   // fewer / subtler than Sevz so text stays readable
        sx = new float[n]; sy = new float[n]; sr = new float[n]; sph = new float[n]; ssp = new float[n];
        for (int i = 0; i < n; i++) {
            sx[i] = r.nextFloat();
            sy[i] = (float) Math.pow(r.nextFloat(), 1.15);
            sr[i] = 0.45f + r.nextFloat() * (i % 11 == 0 ? 1.5f : 0.9f);
            sph[i] = r.nextFloat() * 6.283f;
            ssp[i] = 0.5f + r.nextFloat() * 1.8f;
        }
    }

    public void setAnimating(boolean on) { animating = on; if (on) postInvalidateOnAnimation(); }
    public void setAllowMotion(boolean on) { allowMotion = on; invalidate(); }

    static boolean systemMotionAllowed() {
        return Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
    }

    private boolean moving() { return animating && attachedVisible && allowMotion && systemMotionAllowed(); }

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        attachedVisible = v == VISIBLE;
        if (attachedVisible) invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        boolean move = moving();
        float t = move ? (SystemClock.uptimeMillis() - t0) / 1000f : 2.0f;
        if (sky == null || skyW != w || skyH != h) {
            skyW = w; skyH = h;
            sunHalo = sunBody = moonHalo = moonBody = moonSweep = null;
            Theme th = Theme.get(night);
            sky = new LinearGradient(0, 0, 0, h, th.skyColors, th.skyPositions, Shader.TileMode.CLAMP);
        }
        fill.setShader(sky); fill.setAlpha(255);
        c.drawRect(0, 0, w, h, fill);
        if (night) {   // v1.0.15 Part 9: soft light-peach horizon at the bottom (same as the lock screen)
            if (peachGlow == null || glowH != h) { glowH = h; peachGlow = new LinearGradient(0, h * (1f - LuxeTokens.GLOW_HEIGHT), 0, h, LuxeTokens.PEACH_SOFT & 0x00FFFFFF, LuxeTokens.nightGlowColor(), Shader.TileMode.CLAMP); }
            fill.setShader(peachGlow);
            c.drawRect(0, h * (1f - LuxeTokens.GLOW_HEIGHT), w, h, fill);
        }
        fill.setShader(null);

        float m = Math.min(w, h);
        float ox = w * 0.82f, oy = h * 0.14f;
        if (night) drawNight(c, w, h, m, ox, oy, t); else drawDay(c, w, h, m, ox, oy, t);
        if (geo) drawGeometry(c, w, h, m, ox, oy, t);
        if (move) postInvalidateDelayed(50); // ~20 fps; decorative sky, keeps pulse/twinkle
    }

    private void drawDay(Canvas c, int w, int h, float m, float ox, float oy, float t) {
        float pulse = 1f + 0.10f * (float) Math.sin(t * 2 * Math.PI / 3.2);
        float R = m * 0.09f;
        float g = R * 3.2f * pulse;
        if (sunHalo == null || Math.abs(g - sunHaloR) > 1f || ox != shaderOx || oy != shaderOy) {
            sunHalo = new RadialGradient(ox, oy, g, new int[]{Color.argb(160, 255, 236, 150), Color.argb(60, 255, 214, 90), Color.argb(0, 255, 214, 90)}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            sunHaloR = g; shaderOx = ox; shaderOy = oy;
        }
        glow.setShader(sunHalo);
        c.drawCircle(ox, oy, g, glow);
        c.save(); c.rotate(t * 6f, ox, oy);
        line.setShader(null); line.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            float len = R * (i % 2 == 0 ? 2.2f : 1.7f) * pulse;
            line.setStrokeWidth((i % 2 == 0 ? 3.0f : 1.8f) * dens);
            line.setColor(Color.argb(i % 2 == 0 ? 110 : 70, 255, 196, 60));
            c.drawLine(ox + (float) Math.cos(a) * R * 1.25f, oy + (float) Math.sin(a) * R * 1.25f,
                    ox + (float) Math.cos(a) * len, oy + (float) Math.sin(a) * len, line);
        }
        c.restore();
        if (sunBody == null || R != shaderR || ox != shaderOx || oy != shaderOy) {
            sunBody = new RadialGradient(ox - R * 0.25f, oy - R * 0.25f, R * 1.15f, new int[]{Color.rgb(255, 252, 226), Color.rgb(255, 214, 92), Color.rgb(242, 160, 36)}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            shaderR = R;
        }
        glow.setShader(sunBody);
        c.drawCircle(ox, oy, R * (0.97f + 0.03f * pulse), glow);
        glow.setShader(null);
        line.setStrokeWidth(1.5f * dens);
        line.setColor(Color.argb((int) (50 + 50 * (pulse - 0.9f) * 5), 255, 200, 70));
        c.drawCircle(ox, oy, R * 1.5f * pulse, line);
        fill.setColor(Color.argb(130, 255, 255, 255));
        for (int i = 0; i < 3; i++) {
            float cx = ((t * (8 + i * 3) * dens + i * w / 3f) % (w + 300 * dens)) - 150 * dens;
            float cy = h * (0.09f + 0.10f * i);
            float s = (36 + i * 10) * dens;
            c.drawCircle(cx, cy, s, fill);
            c.drawCircle(cx + s * 0.9f, cy + s * 0.15f, s * 0.8f, fill);
            c.drawCircle(cx - s * 0.9f, cy + s * 0.2f, s * 0.7f, fill);
        }
    }

    private void drawNight(Canvas c, int w, int h, float m, float ox, float oy, float t) {
        for (int i = 0; i < sx.length; i++) {
            float a = 0.35f + 0.45f * (float) Math.sin(t * ssp[i] + sph[i]);
            float x = sx[i] * w, y = sy[i] * h;
            star.setColor(i % 7 == 0 ? Color.argb((int) (200 * a), 255, 236, 180) : Color.argb((int) (200 * a), 225, 233, 255));
            c.drawCircle(x, y, sr[i] * dens, star);
            if (i % 11 == 0 && a > 0.75f) {
                line.setShader(null); line.setStrokeWidth(0.7f * dens);
                line.setColor(Color.argb((int) (140 * (a - 0.75f) / 0.25f), 255, 255, 255));
                float s = sr[i] * dens * 3.8f;
                c.drawLine(x - s, y, x + s, y, line); c.drawLine(x, y - s, x, y + s, line);
            }
        }
        float R = m * 0.065f;
        float shimmer = 0.5f + 0.5f * (float) Math.sin(t * 2 * Math.PI / 4.0);
        float g = R * (2.8f + 0.4f * shimmer);
        if (moonHalo == null || Math.abs(g - moonHaloR) > 1f || ox != shaderOx || oy != shaderOy) {
            int a = (int) (70 + 50 * shimmer);
            moonHalo = new RadialGradient(ox, oy, g, new int[]{Color.argb(a, 200, 215, 255), Color.argb(28, 160, 180, 255), Color.argb(0, 160, 180, 255)}, new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP);
            moonHaloR = g; shaderOx = ox; shaderOy = oy;
        }
        glow.setShader(moonHalo);
        c.drawCircle(ox, oy, g, glow);
        if (moonBody == null || R != shaderR || ox != shaderOx || oy != shaderOy) {
            moonBody = new RadialGradient(ox - R * 0.3f, oy - R * 0.3f, R * 1.3f, new int[]{Color.rgb(255, 253, 240), Color.rgb(232, 230, 214), Color.rgb(188, 190, 196)}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP);
            shaderR = R;
        }
        glow.setShader(moonBody);
        c.drawCircle(ox, oy, R, glow);
        glow.setShader(null);
        fill.setColor(Color.argb(40, 120, 120, 140));
        c.drawCircle(ox + R * 0.30f, oy - R * 0.20f, R * 0.18f, fill);
        c.drawCircle(ox - R * 0.25f, oy + R * 0.30f, R * 0.13f, fill);
        c.drawCircle(ox + R * 0.05f, oy + R * 0.45f, R * 0.08f, fill);
        float sweep = ((t / 5f) % 1f) * 3f - 1f;
        if (sweep > -1f && sweep < 1f) {
            c.save();
            moonClip.reset();
            moonClip.addCircle(ox, oy, R, android.graphics.Path.Direction.CW);
            c.clipPath(moonClip);
            float sx0 = ox + sweep * R * 1.6f;
            if (moonSweep == null || Math.abs(sx0 - moonSweepX) > 2f || ox != shaderOx || oy != shaderOy || R != shaderR) {
                moonSweep = new LinearGradient(sx0 - R * 0.5f, oy - R, sx0 + R * 0.5f, oy + R, new int[]{Color.argb(0, 255, 255, 255), Color.argb(90, 255, 255, 255), Color.argb(0, 255, 255, 255)}, null, Shader.TileMode.CLAMP);
                moonSweepX = sx0;
            }
            glow.setShader(moonSweep);
            c.drawRect(ox - R, oy - R, ox + R, oy + R, glow);
            glow.setShader(null);
            c.restore();
        }
    }

    private void drawGeometry(Canvas c, int w, int h, float m, float ox, float oy, float t) {
        float F = m * 0.80f;
        c.save(); c.rotate(t * 1.2f, w / 2f, h * 0.52f);
        flower.setBounds((int) (w / 2f - F / 2), (int) (h * 0.52f - F / 2), (int) (w / 2f + F / 2), (int) (h * 0.52f + F / 2)); flower.draw(c);
        c.restore();
        float M = m * 0.36f, mx = w * 0.14f, my = h * 0.84f;
        c.save(); c.rotate(-t * 2.0f, mx, my);
        metatron.setBounds((int) (mx - M / 2), (int) (my - M / 2), (int) (mx + M / 2), (int) (my + M / 2)); metatron.draw(c);
        c.restore();
        float Sd = m * 0.18f, sx0 = w * 0.13f, sy0 = h * 0.16f;
        c.save(); c.rotate(t * 2.5f, sx0, sy0);
        seed.setBounds((int) (sx0 - Sd / 2), (int) (sy0 - Sd / 2), (int) (sx0 + Sd / 2), (int) (sy0 + Sd / 2)); seed.draw(c);
        c.restore();
        float Hx = m * (night ? 0.24f : 0.30f);
        c.save(); c.rotate(-t * 3.2f, ox, oy);
        hexagram.setBounds((int) (ox - Hx / 2), (int) (oy - Hx / 2), (int) (ox + Hx / 2), (int) (oy + Hx / 2)); hexagram.draw(c);
        c.restore();
        float Hs = m * 0.14f, hx = w * 0.88f, hy = h * 0.88f;
        c.save(); c.rotate(t * 4f, hx, hy);
        hexSmall.setBounds((int) (hx - Hs / 2), (int) (hy - Hs / 2), (int) (hx + Hs / 2), (int) (hy + Hs / 2)); hexSmall.draw(c);
        c.restore();
        line.setShader(null); line.setStrokeWidth(0.7f * dens);
        line.setColor(night ? Color.argb(22, 212, 175, 55) : Color.argb(28, 154, 107, 0));
        float cx = w / 2f, cy = h * 0.52f;
        c.drawCircle(cx, cy, F * 0.58f, line);
        c.drawCircle(cx, cy, F * 0.62f, line);
    }
}
