package com.unfiltered.chat;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

/**
 * Reads tokens already saved by another installed Source app through its cert-pinned,
 * signature-permission provider. No token is pasted, logged or stored in source.
 */
final class EcosystemTokenSync {
    private EcosystemTokenSync() {}

    private static final String[][] GITHUB_PROVIDERS = {
            {"com.source.hub.ecosystem", "Source Hub"},
            {"com.sourcebots.app.ecosystem", "SourceBots"},
    };
    private static final String BOTS_AUTHORITY = "com.sourcebots.app.ecosystem";

    private static String callToken(Context context, String authority, String method) {
        if (context == null || authority == null) return "";
        try {
            Bundle b = context.getContentResolver().call(
                    Uri.parse("content://" + authority), method, null, null);
            if (b == null || !b.getBoolean("ok", false)) return "";
            String token = b.getString("token", "");
            return token == null ? "" : token.trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    static String githubPat(Context context) {
        for (String[] p : GITHUB_PROVIDERS) {
            String t = callToken(context, p[0], "githubToken");
            if (!t.isEmpty()) return t;
        }
        return "";
    }

    static String githubPatSource(Context context) {
        for (String[] p : GITHUB_PROVIDERS) {
            if (!callToken(context, p[0], "githubToken").isEmpty()) return p[1];
        }
        return "";
    }

    static String sourceBotsRuntimeToken(Context context) {
        return callToken(context, BOTS_AUTHORITY, "runtimeToken");
    }
}
