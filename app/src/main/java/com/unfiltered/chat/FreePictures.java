package com.unfiltered.chat;

import java.io.File;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * v1.0.11: free, no-key picture fallback used only when no Cloudflare FLUX credentials are set (or FLUX fails).
 * Pollinations (image.pollinations.ai), FLUX model, 1024x1024, with its safe=true filter always on.
 * MediaSafety (adult + minor checks) runs before every call; nothing is spent and no key is sent.
 */
public final class FreePictures {
    private FreePictures() {}

    public static final String HOST = "image.pollinations.ai";
    public static final int SIZE = 1024;

    /** Request URL: safe=true and nologo are always part of it. */
    public static String url(String prompt, long seed) throws Exception {
        String p = prompt.trim();
        if (p.length() > 900) p = p.substring(0, 900);
        return "https://" + HOST + "/prompt/" + URLEncoder.encode(p, "UTF-8").replace("+", "%20")
                + "?width=" + SIZE + "&height=" + SIZE + "&model=flux&nologo=true&safe=true&private=true&seed=" + (seed & 0x7FFFFFFF);
    }

    static boolean isJpeg(byte[] d) { return d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF; }
    static boolean isPng(byte[] d) { return d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'; }

    /** Downloads one picture into tmp and returns its bytes (background thread only). */
    public static byte[] generate(File tmp, String prompt) throws Exception {
        if (prompt == null || prompt.trim().isEmpty()) throw new Exception("No picture prompt.");
        String no = MediaSafety.refusal(prompt);
        if (no != null) throw new Exception(no);
        if (NetPolicy.privateMode()) throw new Exception("Private mode is on, so picture creation is paused.");
        Net.PURPOSE.set("freepic");
        try { Net.download(url(prompt, System.nanoTime()), null, tmp, 12L * 1024 * 1024); } finally { Net.PURPOSE.remove(); }
        byte[] d = ChatStore.read(tmp);
        tmp.delete();
        if (!isJpeg(d) && !isPng(d)) throw new Exception("the free picture service did not return an image");
        return d;
    }

    public static String ext(byte[] d) { return isPng(d) ? "png" : "jpg"; }
    public static String mime(byte[] d) { return isPng(d) ? "image/png" : "image/jpeg"; }
    public static String fileName(byte[] d) {
        return "GreatSourceAI-free-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new java.util.Date())
                + "-" + Integer.toHexString((int) (System.nanoTime() & 0xFFFFF)) + "." + ext(d);
    }
}
