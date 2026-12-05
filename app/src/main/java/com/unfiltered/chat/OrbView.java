package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Matrix;
import android.os.SystemClock;
import android.view.View;

/**
 * Open Dialogue orb: a glowing gold sphere with sacred-geometry line art (Flower of Life + hexagram).
 * LISTENING pulses with the microphone level, THINKING shimmers (a rotating highlight), SPEAKING glows and breathes,
 * IDLE is calm and dim. Animates only while attached and visible.
 */
public class OrbView extends View {
    public static final int IDLE = 0, LISTENING = 1, THINKING = 2, SPEAKING = 3;

    private final float dens;
    private final boolean night;
    private int state = IDLE;
    private float level = 0f, shownLevel = 0f; // 0..1
    private final long t0 = SystemClock.uptimeMillis();
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimmer = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private final Path hex = new Path();

    public OrbView(Context c, float density, boolean night) {
        super(c);
        this.dens = density;
        this.night = night;
        line.setStyle(Paint.Style.STROKE);
        ring.setStyle(Paint.Style.STROKE);
        shimmer.setStyle(Paint.Style.FILL);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setState(int s) { state = s; if (s != LISTENING) level = 0f; invalidate(); }
    public int getState() { return state; }

    /** rmsDb from SpeechRecognizer.onRmsChanged (roughly -2..10). */
    public void setLevel(float rmsDb) {
        float v = (rmsDb + 2f) / 12f;
        level = v < 0 ? 0 : v > 1 ? 1 : v;
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        shownLevel += (level - shownLevel) * 0.25f;
        float cx = w / 2f, cy = h / 2f;
        float maxR = Math.min(w, h) / 2f;
        float base = maxR * 0.62f;

        float scale, glowAmt;
        switch (state) {
            case LISTENING: scale = 1f + 0.10f * shownLevel + 0.015f * (float) Math.sin(t * 3.0); glowAmt = 0.55f + 0.45f * shownLevel; break;
            case THINKING: scale = 1f + 0.02f * (float) Math.sin(t * 2.2); glowAmt = 0.55f; break;
            case SPEAKING: scale = 1f + 0.05f * (float) Math.sin(t * 4.2); glowAmt = 0.8f + 0.2f * (float) Math.sin(t * 4.2); break;
            default: scale = 1f; glowAmt = 0.3f; break;
        }
        float r = base * scale;

        // outer glow
        float gr = Math.min(maxR, r * 1.55f);
        int ga = (int) (255 * Math.min(1f, glowAmt) * (night ? 0.75f : 0.6f));
        glow.setShader(new RadialGradient(cx, cy, gr,
                new int[]{Color.argb(ga, 243, 210, 122), Color.argb(ga / 2, 212, 175, 55), Color.argb(0, 212, 175, 55)},
                new float[]{0.55f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, gr, glow);

        // listening ripple rings
        if (state == LISTENING) {
            ring.setStrokeWidth(1.5f * dens);
            for (int k = 0; k < 2; k++) {
                float ph = ((t * 0.7f) + k * 0.5f) % 1f;
                float rr = r * (1.02f + 0.35f * ph);
                if (rr > maxR) continue;
                ring.setColor(Color.argb((int) (160 * (1 - ph) * (0.4f + shownLevel)), 212, 175, 55));
                c.drawCircle(cx, cy, rr, ring);
            }
        }

        // gold sphere
        body.setShader(new RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.6f,
                new int[]{Color.rgb(255, 246, 214), Color.rgb(243, 210, 122), Color.rgb(212, 175, 55), Color.rgb(150, 112, 30)},
                new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, body);

        // sacred geometry: Flower of Life (7 circles) + hexagram, slowly rotating
        float rot = state == THINKING ? t * 40f : t * 6f;
        c.save();
        c.rotate(rot, cx, cy);
        line.setStrokeWidth(Math.max(1f, 1.2f * dens));
        line.setColor(Color.argb(state == IDLE ? 110 : 170, 110, 80, 14));
        float fr = r * 0.30f;
        c.drawCircle(cx, cy, fr, line);
        for (int k = 0; k < 6; k++) {
            double a = Math.PI / 3 * k;
            c.drawCircle(cx + (float) Math.cos(a) * fr, cy + (float) Math.sin(a) * fr, fr, line);
        }
        c.drawCircle(cx, cy, fr * 2f, line);
        hex.reset();
        float hr = r * 0.84f;
        for (int tri = 0; tri < 2; tri++) {
            for (int k = 0; k < 3; k++) {
                double a = -Math.PI / 2 + tri * Math.PI + k * 2 * Math.PI / 3;
                float x = cx + (float) Math.cos(a) * hr, y = cy + (float) Math.sin(a) * hr;
                if (k == 0) hex.moveTo(x, y); else hex.lineTo(x, y);
            }
            hex.close();
        }
        line.setColor(Color.argb(state == IDLE ? 80 : 130, 110, 80, 14));
        c.drawPath(hex, line);
        c.restore();

        // thinking shimmer: a rotating bright sweep across the sphere
        if (state == THINKING) {
            SweepGradient sg = new SweepGradient(cx, cy,
                    new int[]{Color.argb(0, 255, 255, 255), Color.argb(150, 255, 250, 230), Color.argb(0, 255, 255, 255), Color.argb(0, 255, 255, 255)},
                    new float[]{0f, 0.08f, 0.18f, 1f});
            m.reset();
            m.setRotate((t * 220f) % 360f, cx, cy);
            sg.setLocalMatrix(m);
            shimmer.setShader(sg);
            c.drawCircle(cx, cy, r, shimmer);
        }

        // rim
        ring.setStrokeWidth(1.5f * dens);
        ring.setColor(state == SPEAKING ? Color.argb(230, 255, 233, 168) : Color.argb(200, 168, 132, 42));
        c.drawCircle(cx, cy, r, ring);

        if (isShown()) postInvalidateOnAnimation();
    }
}
