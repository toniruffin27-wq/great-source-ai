package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small Canvas-drawn chart (bar / line / pie / scatter) from compact JSON. Throws in parse() if the JSON is unusable. */
public class ChartView extends View {
    static class Series { String name; List<float[]> pts = new ArrayList<>(); }

    private final Theme t;
    private final float d;
    private String type = "bar", title = "";
    private final List<String> labels = new ArrayList<>();
    private final List<Series> series = new ArrayList<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChartView(Context c, Theme t, JSONObject j) throws Exception {
        super(c);
        this.t = t;
        this.d = c.getResources().getDisplayMetrics().density;
        parse(j);
        setContentDescription((title.isEmpty() ? type : title) + " chart");
    }

    private void parse(JSONObject j) throws Exception {
        type = j.optString("type", "bar").toLowerCase(Locale.US);
        if (!type.equals("bar") && !type.equals("line") && !type.equals("pie") && !type.equals("scatter")) type = "bar";
        title = j.optString("title", "");
        JSONArray lab = j.optJSONArray("labels");
        if (lab != null) for (int i = 0; i < lab.length(); i++) labels.add(lab.optString(i));
        JSONArray ser = j.optJSONArray("series");
        if (ser == null && j.has("data")) ser = new JSONArray().put(new JSONObject().put("name", title).put("data", j.get("data")));
        if (ser == null) throw new Exception("no series");
        for (int i = 0; i < ser.length(); i++) {
            Object o = ser.get(i);
            JSONObject so = o instanceof JSONObject ? (JSONObject) o : new JSONObject().put("data", o);
            Series s = new Series();
            s.name = so.optString("name", "Series " + (i + 1));
            JSONArray data = so.optJSONArray("data");
            if (data == null) data = so.optJSONArray("values");
            if (data == null) continue;
            for (int k = 0; k < data.length(); k++) {
                Object v = data.get(k);
                if (v instanceof JSONArray) {
                    JSONArray a = (JSONArray) v;
                    s.pts.add(new float[]{(float) a.getDouble(0), (float) a.getDouble(1)});
                } else if (v instanceof JSONObject) {
                    JSONObject a = (JSONObject) v;
                    s.pts.add(new float[]{(float) a.optDouble("x", k), (float) a.getDouble("y")});
                } else {
                    s.pts.add(new float[]{k, (float) data.getDouble(k)});
                }
            }
            if (!s.pts.isEmpty()) series.add(s);
        }
        if (series.isEmpty()) throw new Exception("empty chart");
        for (Series s : series) for (float[] pt : s.pts) if (Float.isNaN(pt[1]) || Float.isInfinite(pt[1])) throw new Exception("bad number");
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, (int) (230 * d));
    }

    private int col(int i) { return t.chartSeries[i % t.chartSeries.length]; }

    private static String fmt(float v) {
        if (Math.abs(v) >= 1000000) return String.format(Locale.US, "%.1fM", v / 1000000f);
        if (Math.abs(v) >= 1000) return String.format(Locale.US, "%.1fk", v / 1000f);
        if (v == Math.rint(v)) return String.format(Locale.US, "%d", (long) v);
        return String.format(Locale.US, "%.2f", v);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.chartPanel);
        c.drawRoundRect(new RectF(0, 0, w, h), 10 * d, 10 * d, p);
        p.setTextSize(13 * d);
        p.setColor(t.chartText);
        p.setFakeBoldText(true);
        float top = 8 * d;
        if (!title.isEmpty()) { c.drawText(ellipsize(title, w - 16 * d), 8 * d, top + 13 * d, p); top += 20 * d; }
        p.setFakeBoldText(false);
        // legend
        boolean legend = type.equals("pie") || series.size() > 1;
        float legendH = legend ? 18 * d : 0;
        RectF area = new RectF(36 * d, top + 6 * d, w - 10 * d, h - 22 * d - legendH);
        if (type.equals("pie")) drawPie(c, new RectF(10 * d, top + 4 * d, w - 10 * d, h - 6 * d - legendH));
        else drawXY(c, area);
        if (legend) drawLegend(c, h - legendH + 2 * d, w);
    }

    private String ellipsize(String s, float max) {
        if (p.measureText(s) <= max) return s;
        while (s.length() > 1 && p.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    private void drawLegend(Canvas c, float y, float w) {
        p.setTextSize(11 * d);
        float x = 10 * d;
        int n = type.equals("pie") ? series.get(0).pts.size() : series.size();
        for (int i = 0; i < n; i++) {
            String name = type.equals("pie") ? (i < labels.size() ? labels.get(i) : "#" + (i + 1)) : series.get(i).name;
            name = ellipsize(name, 110 * d);
            float tw = p.measureText(name);
            if (x + tw + 20 * d > w) break;
            p.setStyle(Paint.Style.FILL);
            p.setColor(col(i));
            c.drawRect(x, y + 3 * d, x + 9 * d, y + 12 * d, p);
            p.setColor(t.chartText);
            c.drawText(name, x + 13 * d, y + 11 * d, p);
            x += tw + 26 * d;
        }
    }

    private void drawPie(Canvas c, RectF box) {
        Series s = series.get(0);
        float total = 0;
        for (float[] pt : s.pts) total += Math.max(0, pt[1]);
        if (total <= 0) return;
        float size = Math.min(box.width(), box.height());
        RectF oval = new RectF(box.centerX() - size / 2, box.centerY() - size / 2, box.centerX() + size / 2, box.centerY() + size / 2);
        float start = -90;
        p.setTextSize(11 * d);
        for (int i = 0; i < s.pts.size(); i++) {
            float sweep = 360f * Math.max(0, s.pts.get(i)[1]) / total;
            p.setStyle(Paint.Style.FILL);
            p.setColor(col(i));
            c.drawArc(oval, start, sweep, true, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * d);
            p.setColor(t.chartPanel | 0xFF000000);
            c.drawArc(oval, start, sweep, true, p);
            if (sweep > 18) {
                double mid = Math.toRadians(start + sweep / 2);
                String pct = String.format(Locale.US, "%.0f%%", 100 * Math.max(0, s.pts.get(i)[1]) / total);
                p.setStyle(Paint.Style.FILL);
                int sc = col(i);
                double lum = (0.299 * ((sc >> 16) & 255) + 0.587 * ((sc >> 8) & 255) + 0.114 * (sc & 255)) / 255.0;
                p.setColor(lum > 0.55 ? 0xFF000000 : 0xFFFFFFFF);
                float tx = (float) (oval.centerX() + Math.cos(mid) * size * 0.32), ty = (float) (oval.centerY() + Math.sin(mid) * size * 0.32);
                c.drawText(pct, tx - p.measureText(pct) / 2, ty + 4 * d, p);
            }
            start += sweep;
        }
    }

    private void drawXY(Canvas c, RectF a) {
        float minY = 0, maxY = 0, minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        boolean first = true;
        for (Series s : series) for (float[] pt : s.pts) {
            if (first) { minY = Math.min(0, pt[1]); maxY = pt[1]; first = false; }
            minY = Math.min(minY, pt[1]); maxY = Math.max(maxY, pt[1]);
            minX = Math.min(minX, pt[0]); maxX = Math.max(maxX, pt[0]);
        }
        if (maxY == minY) maxY = minY + 1;
        if (maxX == minX) maxX = minX + 1;
        p.setStrokeWidth(1 * d);
        p.setTextSize(10 * d);
        for (int g = 0; g <= 4; g++) {
            float v = minY + (maxY - minY) * g / 4f;
            float y = a.bottom - a.height() * g / 4f;
            p.setStyle(Paint.Style.STROKE);
            p.setColor((t.chartAxis & 0x00FFFFFF) | 0x40000000);
            c.drawLine(a.left, y, a.right, y, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(t.chartAxis);
            String lab = fmt(v);
            c.drawText(lab, a.left - 4 * d - p.measureText(lab), y + 3 * d, p);
        }
        p.setColor(t.chartAxis);
        c.drawLine(a.left, a.top, a.left, a.bottom, p);
        float zeroY = a.bottom - a.height() * (0 - minY) / (maxY - minY);
        c.drawLine(a.left, zeroY, a.right, zeroY, p);
        int n = 0;
        for (Series s : series) n = Math.max(n, s.pts.size());
        if (type.equals("bar")) {
            float groupW = a.width() / Math.max(1, n);
            float barW = groupW * 0.8f / series.size();
            for (int si = 0; si < series.size(); si++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(col(si));
                Series s = series.get(si);
                for (int i = 0; i < s.pts.size(); i++) {
                    float x = a.left + groupW * i + groupW * 0.1f + barW * si;
                    float y = a.bottom - a.height() * (s.pts.get(i)[1] - minY) / (maxY - minY);
                    c.drawRect(x, Math.min(y, zeroY), x + barW - 1 * d, Math.max(y, zeroY), p);
                }
            }
            xLabels(c, a, n, groupW, true);
        } else if (type.equals("line")) {
            float step = n > 1 ? a.width() / (n - 1) : 0;
            for (int si = 0; si < series.size(); si++) {
                Series s = series.get(si);
                Path path = new Path();
                p.setColor(col(si));
                for (int i = 0; i < s.pts.size(); i++) {
                    float x = a.left + step * i;
                    float y = a.bottom - a.height() * (s.pts.get(i)[1] - minY) / (maxY - minY);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(x, y, 2.5f * d, p);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                c.drawPath(path, p);
            }
            xLabels(c, a, n, step, false);
        } else { // scatter
            for (int si = 0; si < series.size(); si++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(col(si));
                for (float[] pt : series.get(si).pts) {
                    float x = a.left + a.width() * (pt[0] - minX) / (maxX - minX);
                    float y = a.bottom - a.height() * (pt[1] - minY) / (maxY - minY);
                    c.drawCircle(x, y, 3.2f * d, p);
                }
            }
            p.setColor(t.chartAxis);
            p.setTextSize(10 * d);
            c.drawText(fmt(minX), a.left, a.bottom + 13 * d, p);
            String mx = fmt(maxX);
            c.drawText(mx, a.right - p.measureText(mx), a.bottom + 13 * d, p);
        }
    }

    private void xLabels(Canvas c, RectF a, int n, float step, boolean centered) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.chartAxis);
        p.setTextSize(10 * d);
        int every = Math.max(1, (int) Math.ceil(n * 40 * d / Math.max(1, a.width())));
        for (int i = 0; i < n; i += every) {
            String lab = i < labels.size() ? labels.get(i) : String.valueOf(i + 1);
            lab = ellipsize(lab, Math.max(step * every - 4 * d, 24 * d));
            float x = centered ? a.left + step * i + step / 2 : a.left + step * i;
            c.drawText(lab, x - p.measureText(lab) / 2, a.bottom + 13 * d, p);
        }
    }
}
