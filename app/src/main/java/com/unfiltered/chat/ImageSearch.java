package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v1.0.11: free, no-key photo search from the internet for the chat.
 * Openverse (api.openverse.org, openly licensed photos incl. Wikimedia Commons and Flickr) with mature=false, so
 * content its providers flag as mature is excluded server-side. On top of that every query and every result title/tag
 * goes through MediaSafety (adult + minor checks) and only https image links are kept. Safe search cannot be switched off.
 */
public final class ImageSearch {
    private ImageSearch() {}

    public static final String API = "https://api.openverse.org/v1/images/";
    public static final int MAX = 6;

    public static final class Hit {
        public final String thumb, title, page, license, creator, source;
        Hit(String thumb, String title, String page, String license, String creator, String source) {
            this.thumb = thumb; this.title = title; this.page = page; this.license = license; this.creator = creator; this.source = source;
        }
    }

    /** The search URL: safe search (mature=false) is always part of it. */
    public static String url(String query) throws Exception {
        return API + "?q=" + URLEncoder.encode(query.trim(), "UTF-8") + "&page_size=20&mature=false";
    }

    /** Pure parse + filter of an Openverse response (unit tested). */
    public static List<Hit> parse(JSONObject j, int max) {
        List<Hit> out = new ArrayList<>();
        JSONArray rs = j == null ? null : j.optJSONArray("results");
        if (rs == null) return out;
        for (int i = 0; i < rs.length() && out.size() < max; i++) {
            JSONObject r = rs.optJSONObject(i);
            if (r == null) continue;
            if (r.optBoolean("mature", false)) continue;
            String thumb = r.optString("thumbnail", "");
            if (!thumb.toLowerCase(Locale.US).startsWith("https://")) {
                String u = r.optString("url", "");
                if (!u.toLowerCase(Locale.US).startsWith("https://")) continue;
                thumb = u;
            }
            String title = r.optString("title", "").trim();
            StringBuilder tags = new StringBuilder(title);
            JSONArray ts = r.optJSONArray("tags");
            if (ts != null) for (int k = 0; k < ts.length(); k++) {
                JSONObject t = ts.optJSONObject(k);
                if (t != null) tags.append(' ').append(t.optString("name", ""));
            }
            if (MediaSafety.refusal(tags.toString()) != null) continue;
            String lic = r.optString("license", "").toUpperCase(Locale.US);
            String ver = r.optString("license_version", "");
            if (!lic.isEmpty() && !ver.isEmpty()) lic = "CC " + lic + " " + ver;
            if ("CC PDM 1.0".equals(lic)) lic = "Public domain";
            String page = r.optString("foreign_landing_url", "");
            String src = r.optString("source", r.optString("provider", ""));
            out.add(new Hit(thumb, title.isEmpty() ? "Photo" : title, page, lic, r.optString("creator", ""), src));
        }
        return out;
    }

    /** Runs the search (network, background thread only). */
    public static List<Hit> search(String query) throws Exception {
        String no = MediaSafety.refusal(query);
        if (no != null) throw new Exception(no);
        Net.PURPOSE.set("webimage");
        JSONObject j;
        try { j = Net.json("GET", url(query), null, null); } finally { Net.PURPOSE.remove(); }
        return parse(j, MAX);
    }

    static String clean(String s) {
        if (s == null) return "";
        return s.replace("[", "(").replace("]", ")").replace("\n", " ").trim();
    }

    /** Markdown the chat renders as picture bubbles: ![title](https://thumb) plus a credit line per photo. */
    public static String markdown(String query, List<Hit> hits) {
        StringBuilder sb = new StringBuilder();
        sb.append("Here are photos of **").append(clean(query)).append("** from the internet (Openverse, safe search on):\n\n");
        for (Hit h : hits) {
            String t = clean(h.title);
            if (t.length() > 70) t = t.substring(0, 69) + "\u2026";
            sb.append("![").append(t).append("](").append(h.thumb.replace(")", "%29").replace(" ", "%20")).append(")\n");
            StringBuilder cr = new StringBuilder();
            if (!h.creator.isEmpty()) cr.append("by ").append(clean(h.creator));
            if (!h.license.isEmpty()) cr.append(cr.length() > 0 ? " \u00B7 " : "").append(h.license);
            if (!h.source.isEmpty()) cr.append(cr.length() > 0 ? " \u00B7 " : "").append(clean(h.source));
            if (cr.length() > 0) sb.append("_").append(cr).append("_\n");
            if (h.page.startsWith("https://")) sb.append(h.page).append("\n");
            sb.append("\n");
        }
        return sb.toString().trim();
    }
}
