package com.unfiltered.chat;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/**
 * v1.0.17 classic Source sacred geometry: crisp metallic-gold Sri Yantra and Star Tetrahedrons (Merkaba),
 * counter-rotating (outer rings / one tetrahedron clockwise, interlocking triangles / the other tetrahedron
 * counterclockwise). Pure drawing shared by the chat sky ({@link CelestialView}) and every page / lock
 * background ({@link Backdrop}). Angles are in degrees; positive = clockwise.
 */
final class SacredGeometry {

    static final float CW_DEG_PER_SEC = 5.5f, CCW_DEG_PER_SEC = 4.2f;
    /** Metallic gold stops: highlight, rich gold, antique gold, deep gold, highlight. */
    static final int[] METAL = {0xFFE6CB86, 0xFFD4AF5A, 0xFFC69D45, 0xFFA8843A, 0xFFE6CB86};   // matte gold

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint thin = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tri = new Path();
    private final float density;
    private Shader metal;
    private int mw = -1, mh = -1;

    SacredGeometry(float density) {
        this.density = Math.max(1f, density);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.6f * this.density);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        thin.setStyle(Paint.Style.STROKE);
        thin.setStrokeWidth(1.05f * this.density);
        thin.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
    }

    private void prepare(int w, int h, int alpha) {
        if (metal == null || mw != w || mh != h) {
            mw = w; mh = h;
            metal = new LinearGradient(0, 0, w * 0.6f, h, METAL, new float[]{0f, 0.28f, 0.55f, 0.8f, 1f}, Shader.TileMode.MIRROR);
            stroke.setShader(metal); thin.setShader(metal); fill.setShader(metal);
        }
        stroke.setAlpha(alpha); thin.setAlpha(Math.max(0, alpha - 18)); fill.setAlpha(alpha);
    }

    static float clockwise(float seconds) { return (seconds * CW_DEG_PER_SEC) % 360f; }
    static float counterClockwise(float seconds) { return -((seconds * CCW_DEG_PER_SEC) % 360f); }

    /** Full classic layout across a w x h background. */
    void drawAll(Canvas c, int w, int h, float seconds, int alpha) {
        if (w <= 0 || h <= 0) return;
        prepare(w, h, alpha);
        float m = Math.min(w, h);
        float cw = clockwise(seconds), ccw = counterClockwise(seconds);
        // Central Sri Yantra: lotus rings clockwise, interlocking triangles counter-rotating
        drawSriYantra(c, w * 0.5f, h * 0.50f, m * 0.40f, cw, ccw);
        // Star tetrahedron (Merkaba) lower left, outer tetrahedron counter-clockwise, inner clockwise
        drawMerkaba(c, w * 0.18f, h * 0.80f, m * 0.16f, ccw * 1.15f, cw * 0.9f);
        // Smaller tetrahedron upper right, clockwise
        drawTetrahedron(c, w * 0.86f, h * 0.20f, m * 0.10f, cw * 1.4f);
        // Smaller star tetrahedron lower right, counter-clockwise
        drawMerkaba(c, w * 0.84f, h * 0.86f, m * 0.09f, cw * 1.2f, ccw * 1.3f);
        // Small tetrahedron upper left, counter-clockwise
        drawTetrahedron(c, w * 0.14f, h * 0.14f, m * 0.08f, ccw * 1.5f);
    }

    void drawSriYantra(Canvas c, float cx, float cy, float r, float cwDeg, float ccwDeg) {
        c.save();
        c.translate(cx, cy);
        c.rotate(cwDeg);
        c.drawCircle(0, 0, r, stroke);
        c.drawCircle(0, 0, r * 0.93f, thin);
        c.drawCircle(0, 0, r * 0.80f, thin);
        petals(c, r * 0.80f, r * 0.92f, 16);
        c.drawCircle(0, 0, r * 0.70f, thin);
        petals(c, r * 0.70f, r * 0.79f, 8);
        gate(c, r * 0.99f);
        c.restore();

        // 4 upward (Shiva) triangles turning counter-clockwise
        c.save();
        c.translate(cx, cy);
        c.rotate(ccwDeg);
        float[] up = {0.66f, 0.50f, 0.34f, 0.18f};
        for (float s : up) triangle(c, 0, r * 0.03f, r * s, true, stroke);
        c.restore();

        // 5 downward (Shakti) triangles turning clockwise
        c.save();
        c.translate(cx, cy);
        c.rotate(cwDeg * 0.85f);
        float[] dn = {0.64f, 0.52f, 0.40f, 0.28f, 0.15f};
        for (float s : dn) triangle(c, 0, -r * 0.02f, r * s, false, thin);
        c.drawCircle(0, 0, Math.max(2f * density, r * 0.018f), fill);   // bindu
        c.restore();
    }

    /** Single tetrahedron projected as a triangle with its three apex struts to the centre. */
    void drawTetrahedron(Canvas c, float cx, float cy, float r, float deg) {
        c.save();
        c.translate(cx, cy);
        c.rotate(deg);
        triangle(c, 0, 0, r, true, stroke);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(-90 + i * 120);
            c.drawLine(0, 0, (float) (Math.cos(a) * r), (float) (Math.sin(a) * r), thin);
        }
        c.restore();
    }

    /** Star tetrahedron (Merkaba): upward + downward tetrahedra counter-rotating. */
    void drawMerkaba(Canvas c, float cx, float cy, float r, float degA, float degB) {
        c.save();
        c.translate(cx, cy);
        c.rotate(degA);
        triangle(c, 0, 0, r, true, stroke);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(-90 + i * 120);
            c.drawLine(0, 0, (float) (Math.cos(a) * r), (float) (Math.sin(a) * r), thin);
        }
        c.restore();
        c.save();
        c.translate(cx, cy);
        c.rotate(degB);
        triangle(c, 0, 0, r, false, stroke);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(90 + i * 120);
            c.drawLine(0, 0, (float) (Math.cos(a) * r), (float) (Math.sin(a) * r), thin);
        }
        c.drawCircle(0, 0, r * 0.5f, thin);
        c.restore();
    }

    private void triangle(Canvas c, float cx, float cy, float r, boolean up, Paint p) {
        tri.reset();
        float start = up ? -90f : 90f;
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(start + i * 120f);
            float x = cx + (float) (Math.cos(a) * r), y = cy + (float) (Math.sin(a) * r);
            if (i == 0) tri.moveTo(x, y); else tri.lineTo(x, y);
        }
        tri.close();
        c.drawPath(tri, p);
    }

    private void petals(Canvas c, float r0, float r1, int n) {
        for (int i = 0; i < n; i++) {
            double a0 = Math.toRadians(i * 360.0 / n), a1 = Math.toRadians((i + 1) * 360.0 / n), am = (a0 + a1) / 2;
            float tipR = r1 + (r1 - r0) * 0.35f;
            tri.reset();
            tri.moveTo((float) (Math.cos(a0) * r0), (float) (Math.sin(a0) * r0));
            tri.quadTo((float) (Math.cos(am - 0.12) * tipR), (float) (Math.sin(am - 0.12) * tipR), (float) (Math.cos(am) * r1), (float) (Math.sin(am) * r1));
            tri.quadTo((float) (Math.cos(am + 0.12) * tipR), (float) (Math.sin(am + 0.12) * tipR), (float) (Math.cos(a1) * r0), (float) (Math.sin(a1) * r0));
            c.drawPath(tri, thin);
        }
    }

    /** Square bhupura gate with four T-shaped doors, rotated so the doors face the four sides. */
    private void gate(Canvas c, float s) {
        float d = s * 0.18f;
        for (int k = 0; k < 4; k++) {
            c.save();
            c.rotate(90 * k);
            c.drawLine(-s, -s, -d, -s, stroke);
            c.drawLine(d, -s, s, -s, stroke);
            c.drawLine(-s, -s, -s, s, stroke);
            c.drawLine(-d, -s, -d, -s - d * 0.6f, thin);
            c.drawLine(d, -s, d, -s - d * 0.6f, thin);
            c.drawLine(-d, -s - d * 0.6f, d, -s - d * 0.6f, thin);
            c.restore();
        }
    }
}
