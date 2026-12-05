package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.File;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads remote images: memory LRU + disk cache, 8 MB download cap, decoded down to <= 1600 px. */
public final class ImageCache {
    private ImageCache() {}
    public interface Callback { void done(Bitmap b, String error); }

    private static final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService pool = Executors.newFixedThreadPool(3);
    private static final Handler ui = new Handler(Looper.getMainLooper());

    public static Bitmap cached(String url) { return mem.get(url); }

    public static void load(Context ctx, String url, Callback cb) {
        Bitmap hit = mem.get(url);
        if (hit != null) { cb.done(hit, null); return; }
        final File dir = new File(ctx.getCacheDir(), "img");
        pool.execute(() -> {
            Bitmap b = null; String err = null;
            try {
                dir.mkdirs();
                File f = new File(dir, sha1(url));
                if (!f.exists() || f.length() == 0) {
                    File tmp = new File(dir, f.getName() + ".part");
                    Net.PURPOSE.set("webimage");
                    try { Net.download(url, null, tmp, 8L * 1024 * 1024); } finally { Net.PURPOSE.remove(); }
                    tmp.renameTo(f);
                }
                b = decode(f.getAbsolutePath(), 1600);
                if (b == null) { f.delete(); err = "not an image"; }
                else mem.put(url, b);
            } catch (Exception e) { err = e.getMessage() == null ? e.toString() : e.getMessage(); }
            final Bitmap fb = b; final String fe = err;
            ui.post(() -> cb.done(fb, fe));
        });
    }

    public static Bitmap decode(String path, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= max || o.outHeight / (s * 2) >= max) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        return BitmapFactory.decodeFile(path, o);
    }

    static String sha1(String s) {
        try {
            byte[] dg = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : dg) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return String.valueOf(s.hashCode()); }
    }
}
