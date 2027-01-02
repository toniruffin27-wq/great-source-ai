package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.File;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Emits validated, redacted IssueEvents to a durable outbox and flushes them to GitHub Issues on
 * toniruffin27-wq/Source-Hub. Missing PAT or network failure keeps events and warns once per fingerprint.
 * Never logs tokens, messages, prompts or response bodies.
 */
public final class EcoIssueReporter {
    private EcoIssueReporter() {}

    private static final String WARN_PREFS = "eco_issue_warn";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "eco-issues");
        t.setDaemon(true);
        return t;
    });

    private static IssueOutbox outbox(Context context) {
        return new IssueOutbox(new File(context.getApplicationContext().getFilesDir(), "ecosystem/issue-outbox.json"));
    }

    public static void install(Context context) {
        EcoNotify.ensureChannels(context);
        flushAsync(context);
    }

    public static void reportAsync(Context context, String severity, String category, String code,
                                   String message, String screen, String operation, String stack, long durationMs) {
        reportAsync(context, EcosystemProtocol.APP_GSAI, ReleaseInfo.VERSION, severity, category, code, message,
                screen, operation, stack, durationMs);
    }

    public static void reportAsync(Context context, String app, String appVersion, String severity, String category,
                                   String code, String message, String screen, String operation, String stack,
                                   long durationMs) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        final JSONObject contextObj = new JSONObject();
        try {
            contextObj.put("screen", screen == null ? "" : screen);
            contextObj.put("operation", operation == null ? "" : operation);
        } catch (Exception ignored) {}
        final JSONObject ev = EcosystemProtocol.issueEvent(app, appVersion, severity, category, code, message,
                contextObj, stack, durationMs, System.currentTimeMillis());
        if (!EcosystemProtocol.validateIssueEvent(ev).isEmpty()) return;
        IO.execute(() -> {
            try {
                IssueOutbox box = outbox(appCtx);
                if (box.add(ev)) {
                    int delivered = 0;
                    try { delivered = EcosystemBus.get(appCtx).issueReportedSync(ev); } catch (Throwable ignored) {}
                    if (delivered > 0) warnDelivered(appCtx, ev);
                    else if (!GitHubPatStore.has(appCtx)) warnOnce(appCtx, ev);
                    flushNow(appCtx);
                }
            } catch (Exception ignored) {}
        });
    }

    /** Flush queued events now on a background thread. */
    public static void flushAsync(Context context) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        IO.execute(() -> {
            try { flushNow(appCtx); } catch (Exception ignored) {}
        });
    }

    public static int pendingCount(Context context) {
        if (context == null) return 0;
        try { return outbox(context).size(); } catch (Exception e) { return 0; }
    }

    private static void flushNow(Context context) {
        final IssueOutbox box = outbox(context);
        final String pat = GitHubPatStore.get(context);
        if (pat.isEmpty()) {
            for (JSONObject ev : box.pending()) warnOnce(context, ev);
            return;
        }
        box.flush(ev -> post(context, pat, ev), System.currentTimeMillis());
        List<JSONObject> left = box.pending();
        if (!left.isEmpty()) for (JSONObject ev : left) warnOnce(context, ev);
    }

    private static boolean post(Context context, String pat, JSONObject ev) {
        HttpURLConnection c = null;
        try {
            JSONObject req = EcosystemProtocol.issueRequest(ev);
            byte[] payload = req.toString().getBytes("UTF-8");
            Net.PURPOSE.set("issue");
            c = Net.open("POST", EcosystemProtocol.ISSUE_API, pat, 30000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            try (OutputStream os = c.getOutputStream()) { os.write(payload); }
            int code = c.getResponseCode();
            if (code == 201 || code == 200) return true;
            try { if (c.getErrorStream() != null) Net.readAll(c.getErrorStream()); } catch (Exception ignored) {}
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            Net.PURPOSE.remove();
        }
    }

    /** v1.1.1: honest notice when Source Hub accepted the issue over the live bus. */
    private static void warnDelivered(Context context, JSONObject ev) {
        try {
            String fp = ev.optString("fingerprint", "");
            if (fp.isEmpty()) return;
            SharedPreferences p = context.getSharedPreferences(WARN_PREFS, Context.MODE_PRIVATE);
            String key = "w_" + fp;
            if (p.getBoolean(key, false)) return;
            p.edit().putBoolean(key, true).apply();
            int id = EcoNotify.ISSUE_ID + Math.abs(fp.hashCode() % 500);
            EcoNotify.issue(context, id, "Issue sent to Source Hub",
                    "Great Source AI sent a " + ev.optString("severity", "warning") + " issue to Source Hub. Tap to open Issue & Health.");
            Log.i("GSAI-Eco", "issue delivered " + ev.optString("code", ""));
        } catch (Exception ignored) {}
    }

    /** One local warning per fingerprint; text contains no secret, prompt or personal data. */
    private static void warnOnce(Context context, JSONObject ev) {
        try {
            String fp = ev.optString("fingerprint", "");
            if (fp.isEmpty()) return;
            SharedPreferences p = context.getSharedPreferences(WARN_PREFS, Context.MODE_PRIVATE);
            String key = "w_" + fp;
            if (p.getBoolean(key, false)) return;
            p.edit().putBoolean(key, true).apply();
            String app = EcosystemProtocol.APP_GSAI.equals(ev.optString("app")) ? "Great Source AI" : "Source app";
            int id = EcoNotify.ISSUE_ID + Math.abs(fp.hashCode() % 500);
            EcoNotify.issue(context, id, "Issue saved for Source Hub",
                    app + " saved a " + ev.optString("severity", "warning") + " issue. It will send when GitHub access is ready.");
            Log.i("GSAI-Eco", "issue queued " + ev.optString("code", ""));
        } catch (Exception ignored) {}
    }
}
