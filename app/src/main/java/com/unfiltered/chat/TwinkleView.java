package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * v4.6: a subtle twinkle for the night sky. Draws a few dozen soft stars over the (static, cached) backdrop whose
 * brightness slowly pulses. About 20 frames a second, only while visible; touches pass through.
 */
public class TwinkleView extends View {
    private final float dens;
    private float[] x, y, r, phase, speed;
    private int[] tint;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean running;

    public TwinkleView(Context c, float dens) {
        super(c);
        this.dens = dens;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        int n = Math.max(12, Math.min(60, (int) (w * (long) h / (9000 * dens * dens))));
        Random rnd = new Random(4242L);
        x = new float[n]; y = new float[n]; r = new float[n]; phase = new float[n]; speed = new float[n]; tint = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = rnd.nextFloat() * w;
            y[i] = rnd.nextFloat() * h;
            r[i] = (0.7f + rnd.nextFloat() * 1.1f) * dens;
            phase[i] = rnd.nextFloat() * 6.283f;
            speed[i] = 0.6f + rnd.nextFloat() * 1.4f;   // radians per second: slow
            tint[i] = rnd.nextFloat() < 0.3f ? 0xC8D7FF : (rnd.nextFloat() < 0.3f ? 0xF0DC96 : 0xFFFFFF);
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (x == null) return;
        float t = SystemClock.uptimeMillis() / 1000f;
        for (int i = 0; i < x.length; i++) {
            float s = (float) (0.5 + 0.5 * Math.sin(phase[i] + t * speed[i]));
            int a = (int) (25 + 200 * s * s);
            p.setColor((a << 24) | tint[i]);
            c.drawCircle(x[i], y[i], r[i] * (0.8f + 0.4f * s), p);
            if (s > 0.85f) {   // brief sparkle cross on the brightest moment
                p.setStrokeWidth(0.6f * dens);
                int a2 = (int) (a * (s - 0.85f) / 0.15f * 0.6f);
                p.setColor((a2 << 24) | tint[i]);
                float L = r[i] * 4f;
                c.drawLine(x[i] - L, y[i], x[i] + L, y[i], p);
                c.drawLine(x[i], y[i] - L, x[i], y[i] + L, p);
            }
        }
        if (running) postInvalidateDelayed(50);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); running = true; invalidate(); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        boolean was = running;
        running = v == VISIBLE && isAttachedToWindow();
        if (running && !was) invalidate();
    }
}
