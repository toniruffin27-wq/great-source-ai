package com.unfiltered.chat;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * v1.0.7: talks to Sev's llama-server on this tablet over HTTP only (127.0.0.1:8081).
 * No shared code with the Sevz app.
 */
public final class SevClient {
    private SevClient() {}

    /** True when something is accepting connections on Sev's port. Short timeout so the UI does not stall. */
    public static boolean isReachable() {
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress(SevBrain.HOST, SevBrain.PORT), 1500);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (s != null) try { s.close(); } catch (Exception ignored) {}
        }
    }

    private static volatile int cachedCtx = 0;
    private static volatile long cachedAt = 0;

    /** The context size llama-server reports on GET /props (cached for a minute); falls back to Sev's default 2048. Call off the UI thread. */
    public static int contextSize() {
        long now = System.currentTimeMillis();
        if (cachedCtx > 0 && now - cachedAt < 60_000L) return cachedCtx;
        int n = 0;
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(SevBrain.PROPS_URL).openConnection();
            c.setConnectTimeout(1000); c.setReadTimeout(1500);
            if (c.getResponseCode() == 200) {
                java.io.InputStream in = c.getInputStream();
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096]; int r, total = 0;
                while ((r = in.read(buf)) > 0 && total < 262144) { bo.write(buf, 0, r); total += r; }
                n = SevBrain.parseNCtx(bo.toString("UTF-8"));
            }
        } catch (Exception ignored) {
        } finally { if (c != null) c.disconnect(); }
        if (n < 512 || n > 65536) n = SevBrain.DEFAULT_N_CTX;
        cachedCtx = n; cachedAt = now;
        return n;
    }
}
