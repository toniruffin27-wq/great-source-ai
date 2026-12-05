package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v4.8 her model list: the built-in models (MainActivity.MODEL_SLUGS, any of which she can hide) plus models she
 * added: OpenRouter models by id, and on-device GGUF files by Hugging Face URL. Stored in the "settings" prefs
 * ("customModels" JSON array, "hiddenModels" JSON array). The list can never become empty.
 */
public final class Models {
    private Models() {}

    public static final class Entry {
        public final String slug, label;
        public final boolean builtin, local;
        Entry(String slug, String label, boolean builtin, boolean local) { this.slug = slug; this.label = label; this.builtin = builtin; this.local = local; }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    private static JSONArray arr(Context c, String key) {
        try { return new JSONArray(prefs(c).getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void put(Context c, String key, JSONArray a) { prefs(c).edit().putString(key, a.toString()).apply(); }

    private static boolean contains(JSONArray a, String v) { for (int i = 0; i < a.length(); i++) if (v.equals(a.optString(i))) return true; return false; }

    public static List<String> hidden(Context c) {
        JSONArray h = arr(c, "hiddenModels"); List<String> l = new ArrayList<>();
        for (int i = 0; i < h.length(); i++) l.add(h.optString(i));
        return l;
    }

    /** Every model shown in Choose model, in order: visible built-ins, then her added ones. */
    public static List<Entry> visible(Context c) {
        List<Entry> l = new ArrayList<>();
        JSONArray h = arr(c, "hiddenModels");
        for (int i = 0; i < MainActivity.MODEL_SLUGS.length; i++) {
            String s = MainActivity.MODEL_SLUGS[i];
            if (contains(h, s)) continue;
            l.add(new Entry(s, MainActivity.MODEL_LABELS[i], true, LocalLlm.isLocal(s)));
        }
        JSONArray cm = arr(c, "customModels");
        for (int i = 0; i < cm.length(); i++) {
            JSONObject o = cm.optJSONObject(i);
            if (o == null) continue;
            boolean local = "local".equals(o.optString("type"));
            if (local && !Features.LOCAL) continue;
            String label;
            if (local) {
                long size = o.optLong("size", -1);
                label = o.optString("name") + " (on-device, added" + (size > 0 ? ", " + new LocalLlm.Spec("", "", "", "", null, size, false).sizeText() : "") + ")";
            } else label = o.optString("id") + " (added)";
            l.add(new Entry(o.optString("id"), label, false, local));
        }
        return l;
    }

    public static Entry find(Context c, String slug) {
        for (Entry e : visible(c)) if (e.slug.equals(slug)) return e;
        return null;
    }

    /** Adds an OpenRouter model id. Returns null on success, else a plain reason. */
    public static String addCloud(Context c, String id0) {
        String id = id0 == null ? "" : id0.trim();
        if (id.isEmpty()) return "Type a model id, e.g. meta-llama/llama-3.3-70b-instruct:free";
        if (id.startsWith("http")) return "That's a web address. For an on-device model, paste a Hugging Face link to a .gguf file.";
        if (!id.matches("[A-Za-z0-9._\\-]+/[A-Za-z0-9._\\-:/]+")) return "That doesn't look like an OpenRouter model id (it looks like provider/model-name, e.g. google/gemma-4-31b-it:free).";
        if (LocalLlm.isLocal(id)) return "Ids starting with local/ are reserved for on-device models.";
        if (find(c, id) != null) return "That model is already in your list.";
        try {
            JSONArray cm = arr(c, "customModels");
            cm.put(new JSONObject().put("type", "cloud").put("id", id));
            put(c, "customModels", cm);
            JSONArray h = arr(c, "hiddenModels");   // re-adding a hidden built-in just un-hides it
            JSONArray h2 = new JSONArray();
            for (int i = 0; i < h.length(); i++) if (!id.equals(h.optString(i))) h2.put(h.optString(i));
            put(c, "hiddenModels", h2);
        } catch (Exception e) { return "Couldn't save it: " + e.getMessage(); }
        return null;
    }

    /** Hugging Face file link -> direct download link (".../resolve/<rev>/<file>.gguf"), or null when it isn't one. */
    public static String normalizeHfUrl(String raw) {
        if (raw == null) return null;
        String u = raw.trim();
        int q = u.indexOf('?'); if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#'); if (h >= 0) u = u.substring(0, h);
        Uri p;
        try { p = Uri.parse(u); } catch (Exception e) { return null; }
        if (!"https".equals(p.getScheme()) || p.getHost() == null || !NetPolicy.isHf(p.getHost().toLowerCase(Locale.US))) return null;
        List<String> seg = p.getPathSegments();
        // org/repo/(blob|resolve)/rev/path.../file.gguf
        if (seg.size() < 5 || !(seg.get(2).equals("blob") || seg.get(2).equals("resolve"))) return null;
        if (!seg.get(seg.size() - 1).toLowerCase(Locale.US).endsWith(".gguf")) return null;
        StringBuilder sb = new StringBuilder("https://huggingface.co/").append(seg.get(0)).append('/').append(seg.get(1)).append("/resolve");
        for (int i = 3; i < seg.size(); i++) sb.append('/').append(Uri.encode(seg.get(i)));
        return sb.toString();
    }

    /** Adds an on-device GGUF by Hugging Face URL (sha256 optional). Returns its spec; throws with a plain reason. */
    public static LocalLlm.Spec addLocal(Context c, String url0, String sha0) throws Exception {
        String url = normalizeHfUrl(url0);
        if (url == null) throw new Exception("Paste a Hugging Face link to a .gguf file, e.g. https://huggingface.co/org/repo/blob/main/model.Q4_K_M.gguf");
        String sha = sha0 == null ? "" : sha0.trim().toLowerCase(Locale.US);
        if (!sha.isEmpty() && !sha.matches("[0-9a-f]{64}")) throw new Exception("The sha256 must be 64 hex characters (or leave it empty).");
        String name = Uri.decode(url.substring(url.lastIndexOf('/') + 1));
        String base = name.replaceAll("(?i)\\.gguf$", "");
        String slug = "local/custom-" + base.toLowerCase(Locale.US).replaceAll("[^a-z0-9._-]+", "-");
        if (find(c, slug) != null) throw new Exception("That model is already in your list.");
        String file = "custom-" + name.replaceAll("[^A-Za-z0-9._-]+", "-");
        JSONArray cm = arr(c, "customModels");
        cm.put(new JSONObject().put("type", "local").put("id", slug).put("name", base).put("url", url).put("file", file)
                .put("sha256", sha).put("size", -1));
        put(c, "customModels", cm);
        return customLocal(c, slug);
    }

    /** First on-device model in her list (downloaded only when onlyReady), or null. */
    public static String firstLocal(Context c, boolean onlyReady) {
        JSONArray cm = arr(c, "customModels");
        for (int i = 0; i < cm.length(); i++) {
            JSONObject o = cm.optJSONObject(i);
            if (o == null || !"local".equals(o.optString("type"))) continue;
            LocalLlm.Spec sp = customLocal(c, o.optString("id"));
            if (sp != null && (!onlyReady || LocalLlm.downloaded(c, sp))) return sp.slug;
        }
        return null;
    }

    public static LocalLlm.Spec customLocal(Context c, String slug) {
        JSONArray cm = arr(c, "customModels");
        for (int i = 0; i < cm.length(); i++) {
            JSONObject o = cm.optJSONObject(i);
            if (o != null && "local".equals(o.optString("type")) && slug.equals(o.optString("id"))) {
                String sha = o.optString("sha256", "");
                return new LocalLlm.Spec(slug, o.optString("name") + " (on-device, added)", o.optString("file"), o.optString("url"),
                        sha.isEmpty() ? null : sha, o.optLong("size", -1), false);
            }
        }
        return null;
    }

    public static void saveSize(Context c, String slug, long size) {
        try {
            JSONArray cm = arr(c, "customModels");
            for (int i = 0; i < cm.length(); i++) {
                JSONObject o = cm.optJSONObject(i);
                if (o != null && slug.equals(o.optString("id"))) o.put("size", size);
            }
            put(c, "customModels", cm);
        } catch (Exception ignored) {}
    }

    /** Result of a delete: freed bytes of a downloaded file, or why it wasn't deleted. */
    public static final class Removal { public String error; public long freed; }

    /**
     * Removes a model from her list: added models are dropped, built-ins are hidden. On-device models also lose
     * their downloaded file. Never removes the last model.
     */
    public static Removal remove(Context c, String slug) {
        Removal r = new Removal();
        List<Entry> vis = visible(c);
        Entry e = null;
        for (Entry x : vis) if (x.slug.equals(slug)) e = x;
        if (e == null) { r.error = "That model isn't in your list."; return r; }
        if (vis.size() <= 1) { r.error = "You need at least one model, so the last one can't be deleted. Add another model first."; return r; }
        if (e.local) {
            LocalLlm.Spec s = LocalLlm.spec(c, slug);
            if (s != null) r.freed = LocalLlm.deleteFiles(c, s);
        }
        if (e.builtin) {
            JSONArray h = arr(c, "hiddenModels");
            if (!contains(h, slug)) h.put(slug);
            put(c, "hiddenModels", h);
        } else {
            JSONArray cm = arr(c, "customModels"), out = new JSONArray();
            for (int i = 0; i < cm.length(); i++) { JSONObject o = cm.optJSONObject(i); if (o != null && !slug.equals(o.optString("id"))) out.put(o); }
            put(c, "customModels", out);
        }
        // the chosen model was deleted: switch to the first one left
        SharedPreferences p = prefs(c);
        for (String k : new String[]{"videoModel", "imageModel"}) if (slug.equals(p.getString(k, ""))) p.edit().remove(k).apply();   // back to that kind's default
        if (slug.equals(p.getString("model", ""))) p.edit().putString("model", visible(c).get(0).slug).apply();
        return r;
    }

    public static void restoreHidden(Context c) { put(c, "hiddenModels", new JSONArray()); }
}
