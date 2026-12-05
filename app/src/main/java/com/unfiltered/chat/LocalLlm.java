package com.unfiltered.chat;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * On-device models she adds by Hugging Face .gguf link (v4.8), run with llama.cpp through our own
 * small JNI bridge (libgsllm.so). Free, offline, no daily limit. No model is built in.
 */
public final class LocalLlm {
    private LocalLlm() {}

    static final int N_CTX = 3072;          // ~350 MB KV cache; prompt budget ~6,000 chars + 768-token reply
    static final int MAX_REPLY_TOKENS = 768;
    static final int PROMPT_BUDGET_CHARS = 6000;

    /** v4.8: one on-device model she added by Hugging Face URL. size <= 0 = not known yet. */
    public static final class Spec {
        public final String slug, label, file, url, sha256;   // sha256 may be null (not given)
        public long size;
        public final boolean builtin;
        public Spec(String slug, String label, String file, String url, String sha256, long size, boolean builtin) {
            this.slug = slug; this.label = label; this.file = file; this.url = url; this.sha256 = sha256; this.size = size; this.builtin = builtin;
        }
        public String sizeText() { return size <= 0 ? "size shown when the download starts" : size >= 1000L * 1000 * 1000 ? String.format(java.util.Locale.US, "%.1f GB", size / 1e9) : String.format(java.util.Locale.US, "%,d MB", size / 1048576); }
    }

    /** The spec for a "local/..." slug she added; null when it isn't in her list. */
    public static Spec spec(Context c, String slug) {
        return Models.customLocal(c, slug);
    }

    private static String loadedSlug = null;

    public interface Piece { void onPiece(byte[] utf8); }

    private static boolean libLoaded = false;
    private static String libError = null;
    private static long handle = 0;
    private static final Object LOCK = new Object();

    static native long nLoad(String path, int nCtx, int nThreads);
    static native int nGenerate(long h, String prompt, int maxTokens, float temp, Piece cb);
    static native void nCancel(long h);
    static native void nFree(long h);

    public static boolean isLocal(String model) { return model != null && model.startsWith("local/"); }

    public static File modelFile(Context c, Spec s) { return new File(new File(c.getFilesDir(), "models"), s.file); }

    /** The file is only renamed into place after every check passed, so for added models existence is enough. */
    public static boolean downloaded(Context c, Spec s) { File f = modelFile(c, s); return f.isFile() && (s.size <= 0 || f.length() == s.size); }

    /** Deletes the downloaded file (and any partial download). Returns the bytes freed. */
    public static long deleteFiles(Context c, Spec s) {
        synchronized (LOCK) { if (handle != 0 && s.slug.equals(loadedSlug)) { nFree(handle); handle = 0; loadedSlug = null; } }
        long freed = 0;
        for (File f : new File[]{modelFile(c, s), new File(modelFile(c, s).getPath() + ".part")})
            if (f.exists()) { long n = f.length(); if (f.delete()) freed += n; }
        return freed;
    }

    /** Null when this phone can run the model, else a plain reason. */
    public static synchronized String unsupportedReason() {
        if (!libLoaded && libError == null) {
            try { System.loadLibrary("gsllm"); libLoaded = true; }
            catch (Throwable t) { libError = "The on-device engine isn't built for this phone's processor (" + android.os.Build.SUPPORTED_ABIS[0] + ")."; }
        }
        if (!libLoaded) return libError;
        if ("arm64-v8a".equals(android.os.Build.SUPPORTED_ABIS[0]) && !cpuHas("asimddp"))
            return "This phone's processor is too old for the on-device model (it needs ARMv8.2 dot-product support, phones from about 2018 on).";
        return null;
    }

    private static boolean cpuHas(String flag) {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            String l;
            while ((l = r.readLine()) != null) if (l.startsWith("Features") && (" " + l + " ").contains(" " + flag + " ")) return true;
        } catch (Exception ignored) { return true; } // can't tell: let it try
        return false;
    }

    public static long totalRamMb(Context c) {
        android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.totalMem / (1024 * 1024);
    }

    public interface Progress { void onProgress(long done, long total); boolean cancelled(); }

    /** Downloads the GGUF (resumable) into app storage. Runs on a background thread. */

    /** Size of the file behind a model URL (HEAD, following HF's redirect), or -1. Background thread only. */
    public static long probeSize(String url0) {
        String url = url0;
        try {
            for (int hop = 0; hop < 6; hop++) {
                NetPolicy.check(url, "model");
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("HEAD");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "GreatSourceAI/0.5.0");
                int code = conn.getResponseCode();
                String linked = conn.getHeaderField("X-Linked-Size");
                String loc = conn.getHeaderField("Location");
                long len = conn.getContentLengthLong();
                conn.disconnect();
                if (linked != null) try { return Long.parseLong(linked.trim()); } catch (NumberFormatException ignored) {}
                if (code >= 300 && code < 400 && loc != null) { url = new URL(new URL(url), loc).toString(); continue; }
                return code == 200 ? len : -1;
            }
        } catch (Exception ignored) {}
        return -1;
    }

    public static void download(Context c, Spec spec, Progress p) throws Exception {
        File out = modelFile(c, spec);
        File dir = out.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) throw new Exception("Couldn't create the models folder");
        File part = new File(out.getPath() + ".part");
        long have = part.exists() ? part.length() : 0;
        if (spec.size > 0 && have > spec.size) { part.delete(); have = 0; }
        if (spec.size > 0 && dir != null && dir.getUsableSpace() < (spec.size - have) + 200L * 1024 * 1024)
            throw new Exception("Not enough free space: the model needs " + spec.sizeText() + " plus some room.");
        String url = spec.url;
        HttpURLConnection conn = null;
        for (int hop = 0; hop < 6; hop++) {     // follow redirects (HF -> CDN) manually so Range survives
            NetPolicy.check(url, "model");   // only huggingface.co / its CDN, only while this download runs
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("User-Agent", "GreatSourceAI/0.5.0");
            if (have > 0) conn.setRequestProperty("Range", "bytes=" + have + "-");
            int code = conn.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null) throw new Exception("Download redirect without a location");
                url = new URL(new URL(url), loc).toString();
                continue;
            }
            if (code == 200 && have > 0) { have = 0; part.delete(); }   // server ignored Range: restart
            else if (code != 200 && code != 206) { conn.disconnect(); throw new Net.HttpError(code, "model download failed"); }
            break;
        }
        if (conn == null) throw new Exception("Download failed");
        if (spec.size <= 0) {   // added model with unknown size: learn it from this response
            long total = -1;
            String cr = conn.getHeaderField("Content-Range");
            if (cr != null && cr.contains("/")) try { total = Long.parseLong(cr.substring(cr.lastIndexOf('/') + 1).trim()); } catch (NumberFormatException ignored) {}
            if (total <= 0 && conn.getContentLengthLong() > 0) total = conn.getContentLengthLong() + have;
            if (total > 0) {
                spec.size = total;
                if (!spec.builtin) Models.saveSize(c, spec.slug, total);
                if (dir != null && dir.getUsableSpace() < (total - have) + 200L * 1024 * 1024) { conn.disconnect(); throw new Exception("Not enough free space: the model needs " + spec.sizeText() + " plus some room."); }
            }
        }
        final long total = spec.size;
        try (InputStream in = conn.getInputStream(); FileOutputStream fo = new FileOutputStream(part, have > 0)) {
            byte[] buf = new byte[256 * 1024];
            long done = have, lastTick = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                if (p.cancelled()) throw new InterruptedException("cancelled");
                fo.write(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (now - lastTick > 250) { lastTick = now; p.onProgress(done, total); }
            }
            p.onProgress(done, total);
        } finally { conn.disconnect(); }
        if (total > 0 && part.length() != total) throw new Exception("The download was incomplete (" + part.length() / (1024 * 1024) + " MB). Tap again to resume.");
        if (!checkMagic(part)) { part.delete(); throw new Exception("The downloaded file isn't a valid model. Try again."); }
        if (spec.sha256 != null && !spec.sha256.isEmpty() && !spec.sha256.equalsIgnoreCase(sha256(part))) { part.delete(); throw new Exception("The downloaded model didn't pass its checksum (it may be damaged, or the sha256 you entered is for another file). It was removed; tap Download to fetch it again."); }
        if (!part.renameTo(out)) throw new Exception("Couldn't save the model file");
    }

    static String sha256(File f) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[1 << 20]; int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest()) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private static boolean checkMagic(File f) {
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            byte[] m = new byte[4]; r.readFully(m);
            return m[0] == 'G' && m[1] == 'G' && m[2] == 'U' && m[3] == 'F';
        } catch (Exception e) { return false; }
    }

    /** Loads the model once (a few seconds); later calls reuse it. Background thread only. */

    public static void ensureLoaded(Context c, Spec spec) throws Exception {
        synchronized (LOCK) {
            if (handle != 0 && spec.slug.equals(loadedSlug)) return;
            if (handle != 0) { nFree(handle); handle = 0; loadedSlug = null; }   // only one on-device model in memory at a time
            String why = unsupportedReason();
            if (why != null) throw new Exception(why);
            if (!downloaded(c, spec)) throw new Exception("The on-device model isn't downloaded yet. Pick it again in Settings to download it.");
            int cores = Runtime.getRuntime().availableProcessors();
            int threads = Math.max(2, Math.min(4, cores <= 4 ? cores : cores / 2));
            handle = nLoad(modelFile(c, spec).getAbsolutePath(), N_CTX, threads);
            if (handle == 0) throw new Exception(spec.builtin ? "The on-device model couldn't be loaded (the phone may be low on memory)."
                    : "This model couldn't be loaded: the phone may be low on memory, or the file uses a model type this engine doesn't support.");
            loadedSlug = spec.slug;
        }
    }

    public static boolean loaded(String slug) { return handle != 0 && slug != null && slug.equals(loadedSlug); }

    public static boolean loaded() { return handle != 0; }

    public static void cancel() { long h = handle; if (h != 0) nCancel(h); }

    public static void unload() { synchronized (LOCK) { if (handle != 0) { nFree(handle); handle = 0; loadedSlug = null; } } }

    /** Streams a reply for a ChatML prompt. Returns the native result code (0 done, 1 cancelled, 2 length). */
    public static int generate(String prompt, int maxTokens, Piece cb) throws Exception {
        synchronized (LOCK) {
            if (handle == 0) throw new Exception("Model not loaded");
            int rc = nGenerate(handle, prompt, maxTokens, 0.7f, cb);
            if (rc == -3) throw new Exception("This chat is too long for the on-device model. Start a new chat.");
            if (rc < 0) throw new Exception("The on-device model hit an error (" + rc + ").");
            return rc;
        }
    }

    static String utf8(byte[] b) { return new String(b, StandardCharsets.UTF_8); }

    /**
     * ChatML prompt from OpenAI-style messages (system first). Keeps the newest turns that fit the budget;
     * photos are replaced by a note (this small model is text-only). Thinking is switched off with an empty
     * think block, as Qwen-style ChatML templates do for enable_thinking=false (much faster on a phone).
     */
    static String chatml(org.json.JSONArray msgs, boolean think) {
        String sys = "";
        java.util.List<String> turns = new java.util.ArrayList<>();
        for (int i = 0; i < msgs.length(); i++) {
            org.json.JSONObject m = msgs.optJSONObject(i);
            if (m == null) continue;
            String role = m.optString("role");
            String text;
            Object c = m.opt("content");
            if (c instanceof org.json.JSONArray) {
                StringBuilder sb = new StringBuilder();
                org.json.JSONArray parts = (org.json.JSONArray) c;
                boolean img = false;
                for (int k = 0; k < parts.length(); k++) {
                    org.json.JSONObject pt = parts.optJSONObject(k);
                    if (pt == null) continue;
                    if ("text".equals(pt.optString("type"))) sb.append(pt.optString("text"));
                    else img = true;
                }
                if (img) sb.append("\n[A photo was attached, but the on-device model can't see images.]");
                text = sb.toString();
            } else text = c == null ? "" : String.valueOf(c);
            if ("system".equals(role)) { sys = sys.isEmpty() ? text : sys + "\n\n" + text; continue; }   // v4.7: all system messages kept, owner rules first
            if (!"user".equals(role) && !"assistant".equals(role)) continue;
            turns.add("<|im_start|>" + role + "\n" + text.trim() + "<|im_end|>\n");
        }
        StringBuilder body = new StringBuilder();
        int used = sys.length();
        for (int i = turns.size() - 1; i >= 0; i--) {
            String t = turns.get(i);
            if (used + t.length() > PROMPT_BUDGET_CHARS && i < turns.size() - 1) break;
            if (t.length() > PROMPT_BUDGET_CHARS) t = "<|im_start|>user\n" + t.substring(t.length() - PROMPT_BUDGET_CHARS + 40);
            body.insert(0, t);
            used += t.length();
        }
        return "<|im_start|>system\n" + sys.trim() + "<|im_end|>\n" + body + "<|im_start|>assistant\n" + (think ? "" : "<think>\n\n</think>\n\n");
    }
}
