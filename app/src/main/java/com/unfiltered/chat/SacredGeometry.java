package com.unfiltered.chat;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * v1.0.18 final approved v7 classic Source look: crisp STATIC fine-line engraved metallic gold sacred geometry
 * (no rotation). Layout matches the v7 reference: Sri Yantra centrepiece (9 interlocking triangles, 16- and
 * 8-petal lotus, bindu, bhupura gate), 19-circle Flower of Life (upper left), Metatron's Cube (upper right),
 * Seed of Life (top centre and bottom centre), 3D Star Tetrahedron / Merkaba (lower left) and 3D Icosahedron
 * (lower right). Engraved gold: #7D5512 deep, #A47620 main, #E2BE62 bright highlight. Shared by the chat sky
 * ({@link CelestialView}) and every page / lock background ({@link Backdrop}).
 */
final class SacredGeometry {
    static final int ENGRAVED_DEEP = 0xFF7D5512;
    static final int ENGRAVED_MAIN = 0xFFA47620;
    static final int ENGRAVED_HIGHLIGHT = 0xFFE2BE62;
    static final boolean STATIC = true;
    static final String[] SYMBOLS = {"SRI_YANTRA", "FLOWER_OF_LIFE", "METATRON", "STAR_TETRAHEDRON", "ICOSAHEDRON", "SEED_OF_LIFE"};

    private final Paint main = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint thin = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint deep = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint hi = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    SacredGeometry(float density) {
        this.density = Math.max(1f, density);
        for (Paint p : new Paint[]{main, thin, deep, hi}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        main.setStrokeWidth(1.25f * this.density);
        thin.setStrokeWidth(0.9f * this.density);
        deep.setStrokeWidth(1.25f * this.density);
        hi.setStrokeWidth(0.7f * this.density);
        dot.setStyle(Paint.Style.FILL);
    }

    private int alpha = 255;
    private boolean bright = false;

    private void tint(int a, boolean highlightOnDark) {
        alpha = a;
        bright = highlightOnDark;
        int base = highlightOnDark ? ENGRAVED_HIGHLIGHT : ENGRAVED_MAIN;
        main.setColor(base); thin.setColor(base); dot.setColor(highlightOnDark ? ENGRAVED_HIGHLIGHT : ENGRAVED_DEEP);
        deep.setColor(ENGRAVED_DEEP); hi.setColor(ENGRAVED_HIGHLIGHT);
        for (Paint p : new Paint[]{main, thin, deep, hi, dot}) p.setAlpha(Math.min(255, a));
    }

    /** Full v7 layout across a w x h background. {@code seconds} is ignored: the symbols are static. */
    void drawAll(Canvas c, int w, int h, float seconds, int alpha) {
        if (w <= 0 || h <= 0) return;
        float m = Math.min(w, h);
        // upper half sits on gold / light peach: engraved main + deep; lower symbols sit on deeper peach: bright highlight
        tint(alpha, false);
        drawSeedOfLife(c, w * 0.50f, h * 0.075f, m * 0.038f);
        drawFlowerOfLife(c, w * 0.17f, h * 0.165f, m * 0.125f);
        drawMetatron(c, w * 0.83f, h * 0.165f, m * 0.115f);
        drawSriYantra(c, w * 0.50f, h * 0.47f, m * 0.33f);
        tint(Math.min(255, alpha + 40), true);
        drawMerkaba(c, w * 0.21f, h * 0.79f, m * 0.14f);
        drawIcosahedron(c, w * 0.79f, h * 0.79f, m * 0.13f);
        drawSeedOfLife(c, w * 0.50f, h * 0.90f, m * 0.05f);
    }

    /** Engraved line: deep shadow just below-right, the gold line, and a fine bright edge above-left. */
    private void line(Canvas c, float x1, float y1, float x2, float y2, Paint p) {
        float o = 0.55f * density;
        if (!bright) c.drawLine(x1 + o, y1 + o, x2 + o, y2 + o, deep);
        c.drawLine(x1, y1, x2, y2, p);
        if (!bright) { int a = hi.getAlpha(); hi.setAlpha(a * 55 / 100); c.drawLine(x1 - o * 0.6f, y1 - o * 0.6f, x2 - o * 0.6f, y2 - o * 0.6f, hi); hi.setAlpha(a); }
    }

    private void circle(Canvas c, float cx, float cy, float r, Paint p) {
        float o = 0.55f * density;
        if (!bright) c.drawCircle(cx + o, cy + o, r, deep);
        c.drawCircle(cx, cy, r, p);
        if (!bright) { int a = hi.getAlpha(); hi.setAlpha(a * 55 / 100); c.drawCircle(cx - o * 0.6f, cy - o * 0.6f, r, hi); hi.setAlpha(a); }
    }

    private void polygon(Canvas c, float[] xy, Paint p) {
        int n = xy.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            line(c, xy[2 * i], xy[2 * i + 1], xy[2 * j], xy[2 * j + 1], p);
        }
    }

    private void triangle(Canvas c, float cx, float cy, float r, boolean up, float dy, Paint p) {
        float start = up ? -90f : 90f;
        float[] xy = new float[6];
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(start + i * 120f);
            xy[2 * i] = cx + (float) (Math.cos(a) * r);
            xy[2 * i + 1] = cy + dy + (float) (Math.sin(a) * r);
        }
        polygon(c, xy, p);
    }

    // ---------------------------------------------------------------- Sri Yantra
    void drawSriYantra(Canvas c, float cx, float cy, float r) {
        c.save();
        c.translate(cx, cy);
        circle(c, 0, 0, r, main);
        circle(c, 0, 0, r * 0.93f, thin);
        circle(c, 0, 0, r * 0.80f, thin);
        petals(c, r * 0.80f, r * 0.92f, 16);
        circle(c, 0, 0, r * 0.70f, thin);
        petals(c, r * 0.70f, r * 0.79f, 8);
        gate(c, r * 0.99f);
        // 9 interlocking triangles: 4 upward (Shiva) + 5 downward (Shakti)
        float[] up = {0.66f, 0.50f, 0.34f, 0.18f};
        for (float s : up) triangle(c, 0, 0, r * s, true, r * 0.03f, main);
        float[] dn = {0.64f, 0.52f, 0.40f, 0.28f, 0.15f};
        for (float s : dn) triangle(c, 0, 0, r * s, false, -r * 0.02f, thin);
        c.drawCircle(0, 0, Math.max(1.8f * density, r * 0.016f), dot);   // bindu
        c.restore();
    }

    private void petals(Canvas c, float r0, float r1, int n) {
        for (int i = 0; i < n; i++) {
            double a0 = Math.toRadians(i * 360.0 / n), a1 = Math.toRadians((i + 1) * 360.0 / n), am = (a0 + a1) / 2;
            double tipR = r1 + (r1 - r0) * 0.35;
            // petal as two engraved curves approximated by short segments
            float px = (float) (Math.cos(a0) * r0), py = (float) (Math.sin(a0) * r0);
            int steps = 8;
            for (int side = 0; side < 2; side++) {
                double sx = side == 0 ? a0 : a1;
                float qx = (float) (Math.cos(side == 0 ? am - 0.12 : am + 0.12) * tipR);
                float qy = (float) (Math.sin(side == 0 ? am - 0.12 : am + 0.12) * tipR);
                float ex = (float) (Math.cos(am) * r1), ey = (float) (Math.sin(am) * r1);
                float bx = (float) (Math.cos(sx) * r0), by = (float) (Math.sin(sx) * r0);
                float lx = bx, ly = by;
                for (int k = 1; k <= steps; k++) {
                    float t = k / (float) steps, u = 1 - t;
                    float x = u * u * bx + 2 * u * t * qx + t * t * ex;
                    float y = u * u * by + 2 * u * t * qy + t * t * ey;
                    line(c, lx, ly, x, y, thin);
                    lx = x; ly = y;
                }
            }
            // keep start point referenced (petal base) to avoid unused warnings
            if (px == Float.MAX_VALUE) c.drawPoint(px, py, thin);
        }
    }

    /** Square bhupura gate with four T-shaped doors. */
    private void gate(Canvas c, float s) {
        float d = s * 0.18f;
        for (int k = 0; k < 4; k++) {
            c.save();
            c.rotate(90 * k);
            line(c, -s, -s, -d, -s, main);
            line(c, d, -s, s, -s, main);
            line(c, -s, -s, -s, s, main);
            line(c, -d, -s, -d, -s - d * 0.6f, thin);
            line(c, d, -s, d, -s - d * 0.6f, thin);
            line(c, -d, -s - d * 0.6f, d, -s - d * 0.6f, thin);
            c.restore();
        }
    }

    // ---------------------------------------------------------------- Flower of Life (19 circles) & Seed of Life (7)
    void drawFlowerOfLife(Canvas c, float cx, float cy, float R) {
        float r = R / 3f;
        circle(c, cx, cy, r, thin);
        for (int ring = 1; ring <= 2; ring++) {
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(60 * i);
                // ring 2: 6 corner circles at 2r and 6 edge circles at sqrt(3) r
                float d = ring == 1 ? r : 2f * r;
                circle(c, cx + (float) (Math.cos(a) * d), cy + (float) (Math.sin(a) * d), r, thin);
                if (ring == 2) {
                    double b = Math.toRadians(60 * i + 30);
                    float e = (float) Math.sqrt(3) * r;
                    circle(c, cx + (float) (Math.cos(b) * e), cy + (float) (Math.sin(b) * e), r, thin);
                }
            }
        }
        circle(c, cx, cy, R, main);
        circle(c, cx, cy, R * 1.06f, thin);
    }

    void drawSeedOfLife(Canvas c, float cx, float cy, float r) {
        circle(c, cx, cy, r, thin);
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i);
            circle(c, cx + (float) (Math.cos(a) * r), cy + (float) (Math.sin(a) * r), r, thin);
        }
        circle(c, cx, cy, 2f * r, thin);
    }

    // ---------------------------------------------------------------- Metatron's Cube
    void drawMetatron(Canvas c, float cx, float cy, float R) {
        float r = R / 3f;   // fruit-of-life circle radius
        float[] xs = new float[13], ys = new float[13];
        xs[0] = cx; ys[0] = cy;
        int k = 1;
        for (int ring = 1; ring <= 2; ring++)
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(60 * i + (ring == 2 ? 0 : 0));
                float d = ring * r * (ring == 2 ? 1f : 1f);
                if (ring == 2) d = 2f * r;
                xs[k] = cx + (float) (Math.cos(a) * d); ys[k] = cy + (float) (Math.sin(a) * d); k++;
            }
        // outer hexagon through the 6 outer centres
        for (int i = 0; i < 13; i++)
            for (int j = i + 1; j < 13; j++) line(c, xs[i], ys[i], xs[j], ys[j], thin);
        for (int i = 0; i < 13; i++) circle(c, xs[i], ys[i], r * 0.5f, main);
        float[] hex = new float[12];
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i + 30);
            hex[2 * i] = cx + (float) (Math.cos(a) * R * 1.12f);
            hex[2 * i + 1] = cy + (float) (Math.sin(a) * R * 1.12f);
        }
        polygon(c, hex, main);
    }

    // ---------------------------------------------------------------- 3D Star Tetrahedron (Merkaba)
    void drawMerkaba(Canvas c, float cx, float cy, float R) {
        // regular tetrahedron: apex up, three base vertices; second tetrahedron inverted. Slight 3D tilt.
        float[][] up = {{0f, 1f, 0f}, {-0.943f, -0.333f, -0.544f}, {0.943f, -0.333f, -0.544f}, {0f, -0.333f, 1.0f}};
        float[][] dn = {{0f, -1f, 0f}, {0.943f, 0.333f, 0.544f}, {-0.943f, 0.333f, 0.544f}, {0f, 0.333f, -1.0f}};
        drawEdges(c, cx, cy, R * 0.86f, up, new int[][]{{0, 1}, {0, 2}, {0, 3}, {1, 2}, {2, 3}, {3, 1}});
        drawEdges(c, cx, cy, R * 0.86f, dn, new int[][]{{0, 1}, {0, 2}, {0, 3}, {1, 2}, {2, 3}, {3, 1}});
        circle(c, cx, cy, R * 0.62f, thin);
    }

    private void drawEdges(Canvas c, float cx, float cy, float s, float[][] v, int[][] edges) {
        float[] px = new float[v.length], py = new float[v.length];
        double yaw = Math.toRadians(18), pitch = Math.toRadians(-12);
        for (int i = 0; i < v.length; i++) {
            double x = v[i][0], y = v[i][1], z = v[i][2];
            double x1 = x * Math.cos(yaw) + z * Math.sin(yaw);
            double z1 = -x * Math.sin(yaw) + z * Math.cos(yaw);
            double y1 = y * Math.cos(pitch) - z1 * Math.sin(pitch);
            px[i] = cx + (float) x1 * s;
            py[i] = cy - (float) y1 * s;
        }
        for (int[] e : edges) line(c, px[e[0]], py[e[1 - 1]], px[e[1]], py[e[1]], main);
        for (int i = 0; i < v.length; i++) c.drawCircle(px[i], py[i], 1.4f * density, dot);
    }

    // ---------------------------------------------------------------- 3D Icosahedron
    void drawIcosahedron(Canvas c, float cx, float cy, float R) {
        float p = (1f + (float) Math.sqrt(5)) / 2f;
        float[][] v = {
                {-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0},
                {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p},
                {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}};
        java.util.List<int[]> edges = new java.util.ArrayList<>();
        float min = Float.MAX_VALUE;
        for (int i = 0; i < 12; i++)
            for (int j = i + 1; j < 12; j++) {
                float dx = v[i][0] - v[j][0], dy = v[i][1] - v[j][1], dz = v[i][2] - v[j][2];
                float d = dx * dx + dy * dy + dz * dz;
                if (d < min) min = d;
            }
        for (int i = 0; i < 12; i++)
            for (int j = i + 1; j < 12; j++) {
                float dx = v[i][0] - v[j][0], dy = v[i][1] - v[j][1], dz = v[i][2] - v[j][2];
                float d = dx * dx + dy * dy + dz * dz;
                if (d < min * 1.05f) edges.add(new int[]{i, j});
            }
        // orient so a vertex points up
        float[][] rv = new float[12][3];
        double rot = Math.toRadians(90 - Math.toDegrees(Math.atan2(p, 1)) + 90);
        rot = Math.atan2(1, p);
        for (int i = 0; i < 12; i++) {
            double x = v[i][0], y = v[i][1];
            rv[i][0] = (float) (x * Math.cos(rot) - y * Math.sin(rot));
            rv[i][1] = (float) (x * Math.sin(rot) + y * Math.cos(rot));
            rv[i][2] = v[i][2];
        }
        drawEdges(c, cx, cy, R / (float) Math.sqrt(1 + p * p) * 0.98f, rv, edges.toArray(new int[0][]));
        circle(c, cx, cy, R * 1.12f, thin);
    }
}
