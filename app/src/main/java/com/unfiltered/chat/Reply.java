package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a (possibly still-streaming) assistant reply into views: text, ```chart JSON charts, markdown tables,
 * ![caption](https://…) images and [[image: …]] chips. Views for unchanged segments are reused between updates.
 */
public final class Reply {
    private Reply() {}

    public interface Host {
        Theme theme();
        float textScale();
        void openImage(Bitmap b, String caption);
        void imageChip(ChatStore.Message m, String desc, LinearLayout slot, View generateBtn);
        void wikimedia(ChatStore.Message m, String desc, LinearLayout slot);
        String imagePriceLabel();
        void bubbleTap(ChatStore.Message m, View anchor);
    }

    static final String T_TEXT = "text", T_CHART = "chart", T_PENDING = "pending", T_TABLE = "table", T_IMG = "img", T_TAG = "tag";

    static class Seg {
        final String type, content, extra;
        Seg(String t, String c, String e) { type = t; content = c; extra = e; }
        String key() { return type + "\u0000" + content + "\u0000" + extra; }
    }

    static final Pattern IMG = Pattern.compile("!\\[([^\\]]*)\\]\\((https?://[^)\\s]+)\\)");
    static final Pattern TAG = Pattern.compile("\\[\\[\\s*image\\s*:\\s*([^\\]]+?)\\s*\\]\\]", Pattern.CASE_INSENSITIVE);
    static final Pattern TABLE_SEP = Pattern.compile("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$");

    /** Split raw markdown into segments. While streaming (complete=false) an unterminated chart block becomes a placeholder. */
    static List<Seg> parse(String raw, boolean complete) {
        List<Seg> out = new ArrayList<>();
        String[] lines = raw.replace("\r\n", "\n").split("\n", -1);
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String tr = line.trim();
            if (tr.toLowerCase().startsWith("```chart")) {
                StringBuilder js = new StringBuilder();
                int j = i + 1;
                boolean closed = false;
                for (; j < lines.length; j++) {
                    if (lines[j].trim().startsWith("```")) { closed = true; break; }
                    js.append(lines[j]).append('\n');
                }
                flush(out, text);
                if (closed || complete) out.add(new Seg(T_CHART, js.toString().trim(), ""));
                else out.add(new Seg(T_PENDING, "", ""));
                i = closed ? j + 1 : lines.length;
                continue;
            }
            if (tr.startsWith("```")) { // other code fence: keep as text
                text.append(line).append('\n');
                int j = i + 1;
                for (; j < lines.length; j++) {
                    text.append(lines[j]).append('\n');
                    if (lines[j].trim().startsWith("```")) break;
                }
                i = j + 1;
                continue;
            }
            if (tr.startsWith("|") && i + 1 < lines.length && TABLE_SEP.matcher(lines[i + 1]).matches()) {
                StringBuilder tb = new StringBuilder(line).append('\n');
                int j = i + 1;
                for (; j < lines.length && lines[j].trim().startsWith("|"); j++) tb.append(lines[j]).append('\n');
                flush(out, text);
                out.add(new Seg(T_TABLE, tb.toString(), ""));
                i = j;
                continue;
            }
            // inline images / tags
            String rest = line;
            while (true) {
                Matcher mi = IMG.matcher(rest), mt = TAG.matcher(rest);
                boolean fi = mi.find(), ft = mt.find();
                if (!fi && !ft) break;
                boolean useImg = fi && (!ft || mi.start() < mt.start());
                Matcher m = useImg ? mi : mt;
                text.append(rest, 0, m.start());
                flush(out, text);
                if (useImg) out.add(new Seg(T_IMG, m.group(2), m.group(1)));
                else out.add(new Seg(T_TAG, m.group(1).trim(), ""));
                rest = rest.substring(m.end());
            }
            text.append(rest).append('\n');
            i++;
        }
        flush(out, text);
        return out;
    }

    private static void flush(List<Seg> out, StringBuilder text) {
        String s = text.toString();
        text.setLength(0);
        if (s.trim().isEmpty()) return;
        out.add(new Seg(T_TEXT, s, ""));
    }

    /** Plain text for read-aloud / export: charts, images and tags become short spoken labels. */
    public static String plain(String raw) {
        StringBuilder sb = new StringBuilder();
        for (Seg s : parse(raw, true)) {
            switch (s.type) {
                case T_TEXT: sb.append(Markdown.plain(s.content)).append("\n\n"); break;
                case T_CHART: {
                    String title = "";
                    try { title = new JSONObject(s.content).optString("title", ""); } catch (Exception ignored) {}
                    sb.append("[chart").append(title.isEmpty() ? "" : ": " + title).append("]\n\n");
                    break;
                }
                case T_TABLE: sb.append(tablePlain(s.content)).append("\n"); break;
                case T_IMG: sb.append("[image").append(s.extra.isEmpty() ? "" : ": " + s.extra).append("]\n\n"); break;
                case T_TAG: sb.append("[image idea: ").append(s.content).append("]\n\n"); break;
                default: break;
            }
        }
        return sb.toString().trim();
    }

    static List<String[]> tableRows(String md) {
        List<String[]> rows = new ArrayList<>();
        for (String l : md.split("\n")) {
            String t = l.trim();
            if (t.isEmpty() || TABLE_SEP.matcher(t).matches()) continue;
            if (t.startsWith("|")) t = t.substring(1);
            if (t.endsWith("|")) t = t.substring(0, t.length() - 1);
            String[] cells = t.split("(?<!\\\\)\\|", -1);
            for (int i = 0; i < cells.length; i++) cells[i] = Markdown.plain(cells[i].trim().replace("\\|", "|"));
            rows.add(cells);
        }
        return rows;
    }

    static String tablePlain(String md) {
        StringBuilder sb = new StringBuilder();
        for (String[] r : tableRows(md)) sb.append(TextUtils.join(" | ", r)).append('\n');
        return sb.toString();
    }

    static class Holder { final List<String> keys = new ArrayList<>(); final List<View> views = new ArrayList<>(); }

    /**
     * Render into box. When collapsed, only the first segment is shown (text clipped). Returns true if the reply is
     * long enough to offer "Show more".
     */
    public static boolean render(Context ctx, LinearLayout box, ChatStore.Message msg, boolean complete, boolean collapsed, Host h) {
        String raw = msg.text == null ? "" : msg.text;
        List<Seg> segs = parse(raw, complete);
        boolean isLong = complete && Markdown.plain(raw).length() > 1500;
        if (isLong && collapsed && segs.size() > 1) segs = segs.subList(0, 1);
        if (segs.isEmpty()) segs = java.util.Collections.singletonList(new Seg(T_TEXT, complete ? "(empty reply)" : "…", ""));
        Holder hold = (Holder) box.getTag(R.id.reply_holder);
        if (hold == null) { hold = new Holder(); box.setTag(R.id.reply_holder, hold); }
        int i = 0;
        for (; i < segs.size(); i++) {
            Seg s = segs.get(i);
            String key = s.key() + (collapsed && isLong ? "\u0001c" : "");
            if (i < hold.keys.size() && hold.keys.get(i).equals(key)) continue;
            if (i < hold.keys.size() && s.type.equals(T_TEXT) && hold.keys.get(i).startsWith(T_TEXT + "\u0000")
                    && hold.views.get(i) instanceof TextView) {
                TextView tv = (TextView) hold.views.get(i);
                tv.setText(Markdown.display(s.content));
                applyCollapse(tv, isLong && collapsed);
                hold.keys.set(i, key);
                continue;
            }
            // replace everything from i on
            while (hold.views.size() > i) {
                box.removeView(hold.views.remove(hold.views.size() - 1));
                hold.keys.remove(hold.keys.size() - 1);
            }
            View v = build(ctx, s, msg, h);
            if (v instanceof TextView && s.type.equals(T_TEXT)) applyCollapse((TextView) v, isLong && collapsed);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = dp(ctx, 6);
            box.addView(v, lp);
            hold.views.add(v);
            hold.keys.add(key);
        }
        while (hold.views.size() > segs.size()) {
            box.removeView(hold.views.remove(hold.views.size() - 1));
            hold.keys.remove(hold.keys.size() - 1);
        }
        return isLong;
    }

    public static void reset(LinearLayout box) {
        box.removeAllViews();
        box.setTag(R.id.reply_holder, null);
    }

    private static void applyCollapse(TextView tv, boolean c) {
        tv.setMaxLines(c ? 14 : Integer.MAX_VALUE);
        tv.setEllipsize(c ? TextUtils.TruncateAt.END : null);
    }

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    private static TextView text(Context ctx, Host h, CharSequence s, float size) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextColor(h.theme().asstText);
        tv.setTextSize(size * h.textScale());
        tv.setLineSpacing(dp(ctx, 2), 1f);
        return tv;
    }

    private static View build(Context ctx, Seg s, ChatStore.Message msg, Host h) {
        Theme t = h.theme();
        switch (s.type) {
            case T_TEXT: return text(ctx, h, Markdown.display(s.content), 15);
            case T_PENDING: {
                TextView tv = text(ctx, h, "\u25A6 drawing chart…", 13);
                tv.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
                return tv;
            }
            case T_CHART: {
                try {
                    ChartView cv = new ChartView(ctx, t, new JSONObject(s.content));
                    cv.setOnClickListener(v -> h.bubbleTap(msg, v));
                    return cv;
                } catch (Exception e) {
                    TextView tv = text(ctx, h, "(This chart couldn't be displayed: the data was not valid.)", 13);
                    tv.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
                    return tv;
                }
            }
            case T_TABLE: return table(ctx, h, s.content);
            case T_IMG: return urlImage(ctx, h, s.content, s.extra);
            case T_TAG: return tagChip(ctx, h, msg, s.content);
            default: return text(ctx, h, s.content, 15);
        }
    }

    private static View table(Context ctx, Host h, String md) {
        Theme t = h.theme();
        List<String[]> rows = tableRows(md);
        TableLayout tl = new TableLayout(ctx);
        tl.setStretchAllColumns(false);
        int cellBg = t.night ? 0x66000000 : 0x99FFFFFF;
        for (int r = 0; r < rows.size(); r++) {
            TableRow tr = new TableRow(ctx);
            for (String cell : rows.get(r)) {
                TextView tv = new TextView(ctx);
                tv.setText(cell);
                tv.setTextColor(t.asstText);
                tv.setTextSize(13.5f * h.textScale());
                tv.setMaxWidth(dp(ctx, 220));
                tv.setPadding(dp(ctx, 8), dp(ctx, 5), dp(ctx, 8), dp(ctx, 5));
                if (r == 0) tv.setTypeface(Typeface.DEFAULT_BOLD);
                GradientDrawable g = new GoldTrim().exactCorners();
                g.setColor(r == 0 ? (t.night ? 0x99000000 : 0xCCFFFDF8) : cellBg);
                g.setStroke(1, t.asstStroke);
                tv.setBackground(g);
                tr.addView(tv);
            }
            tl.addView(tr);
        }
        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(true);
        hs.addView(tl);
        return hs;
    }

    private static View urlImage(Context ctx, Host h, String url, String caption) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        final ImageView iv = new ImageView(ctx);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight(dp(ctx, 300));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        box.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView cap = text(ctx, h, "loading image…", 12);
        box.addView(cap);
        final String host = android.net.Uri.parse(url).getHost();
        ImageCache.load(ctx, url, (b, err) -> {
            if (b != null) {
                iv.setImageBitmap(b);
                cap.setText((caption == null || caption.isEmpty() ? "" : caption + "  ·  ") + (host == null ? "" : host) + "  ·  tap to enlarge");
                iv.setOnClickListener(v -> h.openImage(ImageCache.full(ctx, url, b), caption == null || caption.isEmpty() ? host : caption));   // v1.0.11: 4K view
            } else {
                cap.setText("Image could not be loaded" + (host == null ? "" : " from " + host) + (err == null ? "" : " (" + err + ")"));
            }
        });
        return box;
    }

    private static View tagChip(Context ctx, Host h, ChatStore.Message msg, String desc) {
        Theme t = h.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = text(ctx, h, "\u2727 Image idea: " + desc, 13);
        lab.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        box.addView(lab);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout slot = new LinearLayout(ctx);
        slot.setOrientation(LinearLayout.VERTICAL);
        TextView gen = chip(ctx, t, "Generate image (" + h.imagePriceLabel() + ")");
        gen.setOnClickListener(v -> h.imageChip(msg, desc, slot, v));
        TextView wm = chip(ctx, t, "Free photo (Wikimedia)");
        wm.setOnClickListener(v -> h.wikimedia(msg, desc, slot));
        row.addView(gen);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(ctx, 6);
        row.addView(wm, lp);
        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.addView(row);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(ctx, 4);
        box.addView(hs, rp);
        box.addView(slot);
        // restore a previously found Wikimedia photo
        JSONObject wmRes = msg.extra.optJSONObject("wm:" + desc);
        if (wmRes != null) h.wikimedia(msg, desc, slot);
        return box;
    }

    static TextView chip(Context ctx, Theme t, String label) {
        TextView c = new TextView(ctx);
        c.setText(label);
        c.setTextSize(12.5f);
        c.setTextColor(t.night ? 0xFF000000 : t.asstText);
        c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        GradientDrawable g = new GoldTrim();
        g.setCornerRadius(dp(ctx, StyleTokens.R_BUTTON));   // v1.0.13: Apple pill + gold trim
        g.setColor(t.night ? 0xFFD4AF37 : 0xFFFBF0D4);
        g.setStroke(dp(ctx, 1), t.night ? 0xFFFFE9A8 : 0xFF7A5A12);
        c.setBackground(g);
        return c;
    }
}
