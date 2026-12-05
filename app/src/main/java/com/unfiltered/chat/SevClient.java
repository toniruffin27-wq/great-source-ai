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
}
