package com.unfiltered.chat;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * v1.0.16 Great Source AI distinct sculptural duotone vector glyphs (metallic gold + royal blue/off-white)
 * that visually distinguish the Editorial Research Atelier from SEVZ and SourceBots.
 */
final class AtelierGlyphs {
    enum Kind { QUILL, FOLIO, COMPASS, SPARK, ARCHIVE }

    static Drawable duotone(Kind kind, boolean night, float density) {
        int primary = night ? LuxeTokens.GOLD_RICH : LuxeTokens.BLUE_DEEP;
        int secondary = night ? 0x668EC0FA : 0x55E8B949;
        return new GlyphDrawable(kind, primary, secondary, density);
    }

    private static final class GlyphDrawable extends Drawable {
        private final Kind kind;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        GlyphDrawable(Kind kind, int primary, int secondary, float density) {
            this.kind = kind;
            this.d = Math.max(1f, density);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(secondary);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(primary);
            stroke.setStrokeWidth(1.6f * d);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            float pad = 2.5f * d;
            RectF r = new RectF(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad);
            float cx = r.centerX(), cy = r.centerY(), rad = Math.min(r.width(), r.height()) * 0.45f;
            Path p = new Path();
            switch (kind) {
                case QUILL:
                    p.moveTo(r.left + w * 0.15f, r.bottom - h * 0.15f);
                    p.quadTo(r.left + w * 0.2f, r.top + h * 0.2f, r.right - w * 0.15f, r.top + h * 0.12f);
                    p.quadTo(r.right - w * 0.18f, r.bottom - h * 0.25f, r.left + w * 0.15f, r.bottom - h * 0.15f);
                    c.drawPath(p, fill);
                    c.drawPath(p, stroke);
                    c.drawLine(r.left + w * 0.15f, r.bottom - h * 0.15f, r.right - w * 0.28f, r.top + h * 0.28f, stroke);
                    break;
                case FOLIO:
                    RectF page = new RectF(r.left + w * 0.12f, r.top + h * 0.08f, r.right - w * 0.12f, r.bottom - h * 0.08f);
                    c.drawRoundRect(page, 3f * d, 3f * d, fill);
                    c.drawRoundRect(page, 3f * d, 3f * d, stroke);
                    c.drawLine(cx, page.top + 2f * d, cx, page.bottom - 2f * d, stroke);
                    break;
                case COMPASS:
                    c.drawCircle(cx, cy, rad, fill);
                    c.drawCircle(cx, cy, rad, stroke);
                    p.moveTo(cx, cy - rad * 0.65f);
                    p.lineTo(cx + rad * 0.3f, cy);
                    p.lineTo(cx, cy + rad * 0.65f);
                    p.lineTo(cx - rad * 0.3f, cy);
                    p.close();
                    c.drawPath(p, stroke);
                    break;
                case ARCHIVE:
                    RectF box = new RectF(r.left + w * 0.1f, r.top + h * 0.22f, r.right - w * 0.1f, r.bottom - h * 0.12f);
                    c.drawRoundRect(box, 3f * d, 3f * d, fill);
                    c.drawRoundRect(box, 3f * d, 3f * d, stroke);
                    c.drawLine(box.left, box.top + box.height() * 0.32f, box.right, box.top + box.height() * 0.32f, stroke);
                    break;
                default: // SPARK
                    p.moveTo(cx, r.top);
                    p.quadTo(cx, cy, r.right, cy);
                    p.quadTo(cx, cy, cx, r.bottom);
                    p.quadTo(cx, cy, r.left, cy);
                    p.quadTo(cx, cy, cx, r.top);
                    p.close();
                    c.drawPath(p, fill);
                    c.drawPath(p, stroke);
                    break;
            }
        }

        @Override public void setAlpha(int a) { fill.setAlpha(a); stroke.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); stroke.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
