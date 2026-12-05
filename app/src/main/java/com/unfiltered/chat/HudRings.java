package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** v4.6: rotating gold HUD rings with tick marks drawn around the Open Dialogue orb. Touches pass through. */
public class HudRings extends View {
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float speed = 0.25f;   // turns per... radians/sec multiplier, set by state
    private boolean running;

    public HudRings(Context c, float density) {
        super(c);
        d = density;
        p.setStyle(Paint.Style.STROKE);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** OrbView state: faster spin while thinking/speaking. */
    public void setActivity(int orbState) {
        speed = orbState == OrbView.THINKING ? 1.6f : orbState == OrbView.SPEAKING ? 0.9f : orbState == OrbView.LISTENING ? 0.45f : 0.15f;
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f, R = Math.min(w, h) / 2f - 4 * d;
        if (R <= 0) return;
        float t = SystemClock.uptimeMillis() / 1000f;
        float a1 = (t * speed * 40f) % 360f, a2 = -(t * speed * 25f) % 360f;
        // outer tick ring
        p.setStrokeWidth(1.2f * d);
        p.setColor(0x66D4AF37);
        for (int i = 0; i < 72; i++) {
            double ang = Math.toRadians(i * 5 + a2 * 0.3);
            float len = (i % 6 == 0 ? 9 : 4) * d;
            c.drawLine((float) (cx + Math.cos(ang) * R), (float) (cy + Math.sin(ang) * R),
                    (float) (cx + Math.cos(ang) * (R - len)), (float) (cy + Math.sin(ang) * (R - len)), p);
        }
        // arc segments
        p.setStrokeWidth(2.4f * d);
        p.setColor(0xCCF3D27A);
        float r1 = R - 16 * d;
        oval.set(cx - r1, cy - r1, cx + r1, cy + r1);
        for (int k = 0; k < 3; k++) c.drawArc(oval, a1 + k * 120, 70, false, p);
        p.setStrokeWidth(1.2f * d);
        p.setColor(0x80D4AF37);
        float r2 = R - 26 * d;
        oval.set(cx - r2, cy - r2, cx + r2, cy + r2);
        for (int k = 0; k < 4; k++) c.drawArc(oval, a2 + k * 90, 40, false, p);
        if (running) postInvalidateDelayed(40);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); running = true; invalidate(); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        boolean was = running;
        running = v == VISIBLE && isAttachedToWindow() && isShown();
        if (running && !was) invalidate();
    }
    @Override protected void onVisibilityChanged(View changed, int v) {
        super.onVisibilityChanged(changed, v);
        boolean was = running;
        running = isAttachedToWindow() && isShown();
        if (running && !was) invalidate();
    }
}
