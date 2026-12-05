package com.unfiltered.chat;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Size;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Same picture creation as Sev (sev-image.py): Cloudflare Workers AI FLUX.1 schnell.
 * Native observed size is 1024x1024. Payload is only {prompt, steps}. No upscaling.
 * Pictures are written as the original bytes to Pictures/GreatSourceAI via MediaStore.
 */
public final class FluxPictures {
    private FluxPictures() {}

    public static final String MODEL = "@cf/black-forest-labs/flux-1-schnell";
    public static final String DEFAULT_BASE = "https://api.cloudflare.com/client/v4";
    public static final int DEFAULT_STEPS = 8;
    public static final int MAX_PROMPT = 2048;
    public static final int NATIVE = 1024;
    public static final String ENHANCE_WORDS = "highly detailed, sharp focus, crisp lighting";
    public static final String PIC_DIR = "Pictures/GreatSourceAI/";
    public static final String MISSING_CREDS =
            "Picture creation needs CF_ACCOUNT_ID and CF_API_TOKEN in Settings (Cloudflare Workers AI). Those are not the OpenRouter key.";

    public static final class Pic {
        public final Uri uri;
        public final String name;
        public final long added, size;
        public Pic(Uri uri, String name, long added, long size) {
            this.uri = uri; this.name = name; this.added = added; this.size = size;
        }
    }

    public static final class Result {
        public final byte[] data;
        public final String mime, ext, fileName;
        public final int width, height;
        public final boolean enhanced;
        public Uri uri;
        Result(byte[] data, String mime, String ext, String fileName, int width, int height, boolean enhanced) {
            this.data = data; this.mime = mime; this.ext = ext; this.fileName = fileName;
            this.width = width; this.height = height; this.enhanced = enhanced;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static String accountId(Context c) {
        String v = prefs(c).getString("cfAccountId", "");
        if (v == null || v.isEmpty()) v = BuildConfig.PRESET_CF_ACCOUNT_ID;
        return v == null ? "" : v.trim();
    }

    public static String apiToken(Context c) {
        String v = prefs(c).getString("cfApiToken", "");
        if (v == null || v.isEmpty()) v = BuildConfig.PRESET_CF_API_TOKEN;
        return v == null ? "" : v.trim();
    }

    public static boolean hasCreds(Context c) {
        String a = accountId(c), t = apiToken(c);
        return a.length() >= 8 && !t.isEmpty();
    }

    public static String enhance(String prompt, boolean enabled) {
        if (prompt == null) return "";
        String p = prompt.trim();
        if (!enabled) return p;
        String low = p.toLowerCase(Locale.US);
        if (low.contains("sharp focus") && low.contains("highly detailed")) return p;
        String add = ", " + ENHANCE_WORDS;
        if (p.length() + add.length() > MAX_PROMPT) return p;
        return p + add;
    }

    /** Calls FLUX.1 schnell and returns the original decoded bytes. Never resizes or recompresses. */
    public static Result generate(Context c, String prompt, boolean enhancePrompt) throws Exception {
        if (prompt == null || prompt.trim().isEmpty()) throw new Exception("No picture prompt.");
        String p = prompt.trim();
        if (p.length() > MAX_PROMPT) throw new Exception("Prompt longer than 2048 characters (API limit)");
        if (!hasCreds(c)) throw new Exception(MISSING_CREDS);
        if (NetPolicy.privateMode()) throw new Exception("Private mode is on, so picture creation is paused.");
        boolean didEnhance = false;
        String apiPrompt = enhance(p, enhancePrompt);
        if (!apiPrompt.equals(p)) didEnhance = true;
        String acct = accountId(c);
        if (!acct.matches("[0-9A-Za-z]{8,64}")) throw new Exception("CF_ACCOUNT_ID looks malformed. Check it in Settings.");
        String base = prefs(c).getString("cfBaseUrl", DEFAULT_BASE);
        if (base == null || base.trim().isEmpty()) base = DEFAULT_BASE;
        String url = base.replaceAll("/+$", "") + "/accounts/" + acct + "/ai/run/" + MODEL;
        JSONObject payload = new JSONObject().put("prompt", apiPrompt).put("steps", DEFAULT_STEPS);
        String raw = postWithRetry(url, apiToken(c), payload);
        JSONObject resp = new JSONObject(raw);
        if (resp.has("success") && !resp.optBoolean("success", true)) {
            JSONArray errs = resp.optJSONArray("errors");
            String msg = "API reported failure";
            if (errs != null && errs.length() > 0) {
                Object e0 = errs.opt(0);
                if (e0 instanceof JSONObject) msg = ((JSONObject) e0).optString("message", msg);
                else if (e0 != null) msg = e0.toString();
            }
            throw new Exception(msg);
        }
        JSONObject res = resp.optJSONObject("result");
        if (res == null) res = resp;
        String b64 = res.optString("image", "");
        if (b64.isEmpty() || "null".equals(b64)) throw new Exception("response had no image field");
        byte[] data = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
        String ext, mime;
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            ext = "jpg"; mime = "image/jpeg";
        } else if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            ext = "png"; mime = "image/png";
        } else {
            throw new Exception("decoded data is not a JPEG or PNG");
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int w = o.outWidth, h = o.outHeight;
        String name = "GreatSourceAI-flux-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new java.util.Date())
                + "-" + Integer.toHexString((int) (System.nanoTime() & 0xFFFFF)) + "." + ext;
        return new Result(data, mime, ext, name, w, h, didEnhance);
    }

    private static String postWithRetry(String url, String token, JSONObject body) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            Net.PURPOSE.set("flux");
            try {
                return Net.text("POST", url, token, body);
            } catch (Net.HttpError e) {
                if (e.code == 401 || e.code == 403)
                    throw new Exception("Cloudflare rejected the token (HTTP " + e.code + "). Check CF_API_TOKEN has Workers AI permission and CF_ACCOUNT_ID is right.");
                if (e.code == 400) throw new Exception("bad request (HTTP 400): " + e.getMessage());
                if (e.code == 429 || e.code >= 500) {
                    last = e;
                    try { Thread.sleep(2000L * (attempt + 1)); } catch (InterruptedException ignored) {}
                    continue;
                }
                throw new Exception("HTTP " + e.code + ": " + e.getMessage());
            } catch (Exception e) {
                last = e;
                try { Thread.sleep(2000L * (attempt + 1)); } catch (InterruptedException ignored) {}
            } finally {
                Net.PURPOSE.remove();
            }
        }
        String why = last != null ? last.getMessage() : "unknown";
        throw new Exception("gave up after 3 tries (" + why + "). The Workers AI free tier resets daily at 00:00 UTC.");
    }

    /** Writes the original bytes (no bitmap recompress / no upscale) into Pictures/GreatSourceAI. */
    public static Uri saveOriginal(Context c, byte[] data, String name, String mime) throws Exception {
        if (Build.VERSION.SDK_INT < 29) throw new Exception("Saving to the Gallery needs Android 10 or newer.");
        Uri have = find(c, name);
        if (have != null) return have;
        ContentResolver cr = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, PIC_DIR);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri col = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        Uri u = cr.insert(col, v);
        if (u == null) throw new Exception("Android didn't let me add it to the Gallery.");
        try {
            try (OutputStream o = cr.openOutputStream(u)) {
                if (o == null) throw new Exception("couldn't open the Gallery file");
                o.write(data);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(u, done, null, null);
            return u;
        } catch (Exception e) {
            try { cr.delete(u, null, null); } catch (Exception ignored) {}
            throw e;
        }
    }

    public static Uri find(Context c, String name) {
        if (Build.VERSION.SDK_INT < 29) return null;
        for (Pic s : list(c)) if (name.equals(s.name)) return s.uri;
        return null;
    }

    public static List<Pic> list(Context c) {
        List<Pic> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT < 29) return out;
        String[] cols = {MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.SIZE};
        // Match with or without a trailing slash (older GSAI copies used no slash).
        String sel = "(" + MediaStore.MediaColumns.RELATIVE_PATH + "=? OR " + MediaStore.MediaColumns.RELATIVE_PATH + "=?) AND "
                + MediaStore.MediaColumns.OWNER_PACKAGE_NAME + "=?";
        String[] args = {PIC_DIR, "Pictures/GreatSourceAI", c.getPackageName()};
        Uri col = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        try (Cursor cur = c.getContentResolver().query(col, cols, sel, args, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (cur != null) while (cur.moveToNext())
                out.add(new Pic(ContentUris.withAppendedId(col, cur.getLong(0)), cur.getString(1), cur.getLong(2), cur.getLong(3)));
        } catch (Exception ignored) {}
        return out;
    }

    public static Bitmap thumb(Context c, Uri u, int px) {
        if (Build.VERSION.SDK_INT < 29 || u == null) return null;
        try { return c.getContentResolver().loadThumbnail(u, new Size(px, px), null); } catch (Exception e) { return null; }
    }

    public static byte[] readOriginal(Context c, Uri u) throws Exception {
        try (java.io.InputStream in = c.getContentResolver().openInputStream(u);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            if (in == null) throw new Exception("couldn't read the picture");
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    public static boolean delete(Context c, Uri u) {
        try { return c.getContentResolver().delete(u, null, null) > 0; }
        catch (SecurityException e) { return false; }
    }
}
