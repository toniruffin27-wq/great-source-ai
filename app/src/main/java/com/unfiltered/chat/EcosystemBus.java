package com.unfiltered.chat;

import android.app.ActivityOptions;
import android.app.BroadcastOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.util.Date;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * v1.0.16 Android side of the single-ecosystem bus (logic + tests in {@link EcosystemEvents}).
 *
 * Outgoing: explicit-package broadcasts of com.sourceai.action.ECOSYSTEM_EVENT, only to peers that are installed AND
 * whose signing certificate matches the pin. SEVZ (same release key) must also hold the signature permission
 * com.sourceai.permission.ECOSYSTEM_AUTH to receive; SourceBots (own key) is reached by exact package + pin. On
 * Android 14+ every broadcast / hand-off shares this app's identity so the receiver can verify who sent it.
 *
 * Incoming: {@link EcosystemEventReceiver} accepts an event only when Android reports the sending package
 * (getSentFromPackage) and that package's current certificate matches the pin; then the hub updates long-term memory,
 * the deletion audit log and the in-app banner at once.
 */
final class EcosystemBus {
    interface Listener { void onBanner(String text); }

    private static EcosystemBus inst;
    static synchronized EcosystemBus get(Context c) { if (inst == null) inst = new EcosystemBus(c.getApplicationContext()); return inst; }

    final EcosystemEvents.Hub hub;
    private final Context ctx;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "eco-bus"); t.setDaemon(true); return t; });
    private volatile String lastBanner = "";

    private EcosystemBus(Context c) {
        ctx = c;
        EcosystemEvents.Transport transport = (pkg, perm, json) -> {
            try {
                Intent i = new Intent(EcosystemEvents.ACTION_EVENT).setPackage(pkg).putExtra(EcosystemEvents.EXTRA_EVENT, json);
                if (Build.VERSION.SDK_INT >= 34) {
                    Bundle opts = BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle();
                    ctx.sendBroadcast(i, perm, opts);
                } else ctx.sendBroadcast(i, perm);
                return true;
            } catch (Exception e) { return false; }
        };
        EcosystemEvents.Trust trust = new EcosystemEvents.Trust() {
            @Override public boolean pinnedAndInstalled(String pkg) { return pinned(ctx, pkg); }
            @Override public boolean sameKey(String pkg) { return EcosystemPins.sameKey(EcosystemPins.GSAI, pkg); }
        };
        EcosystemEvents.Sink sink = new EcosystemEvents.Sink() {
            @Override public void memory(String fromApp, String text, long ts) { LongTermMemory.get(ctx).rememberFromAsync(fromApp, "fact", text, ts); }
            @Override public void deleted(String fromApp, String kind, String item) {
                try (FileWriter w = new FileWriter(new File(ctx.getFilesDir(), DeletionAudit.FILE), true)) {
                    w.write(DeletionAudit.line(kind, item, null, "from " + LtmCore.appLabel(fromApp), true, new Date()));
                } catch (Exception ignored) {}
            }
            @Override public void banner(String text) { lastBanner = text; main.post(() -> { for (Listener l : listeners) l.onBanner(text); }); }
            @Override public void handoffNotice(String fromApp, String title) {}
        };
        hub = new EcosystemEvents.Hub(EcosystemPins.GSAI, transport, trust, sink);
    }

    void addListener(Listener l) { if (l != null && !listeners.contains(l)) listeners.add(l); }
    void removeListener(Listener l) { listeners.remove(l); }
    String lastBanner() { return lastBanner; }

    private void publish(EcosystemEvents.Type t, Object... kv) {
        final EcosystemEvents.Event e = EcosystemEvents.make(EcosystemPins.GSAI, t, System.currentTimeMillis(), kv);
        io.execute(() -> hub.publish(e));
    }

    void memoryFact(String text) { publish(EcosystemEvents.Type.MEMORY_FACT, "text", LtmCore.clip(text)); }
    void turnUpdated(String chatId, String title, String role) { publish(EcosystemEvents.Type.TURN_UPDATED, "chatId", chatId, "title", title == null ? "" : title, "role", role); }
    void attachmentParsed(String name, int pages, boolean read) { publish(EcosystemEvents.Type.ATTACHMENT_PARSED, "name", name, "pages", pages, "read", read); }
    void itemDeleted(String kind, String item) { publish(EcosystemEvents.Type.ITEM_DELETED, "kind", kind, "item", item == null ? "" : item); }
    void handoffSent(String to, String title) { publish(EcosystemEvents.Type.HANDOFF, "to", to, "title", title == null ? "" : title); }

    /** v1.1.1: sends a validated IssueEvent straight to Source Hub over the ecosystem bus. Returns deliveries. */
    int issueReportedSync(JSONObject issueEvent) {
        if (issueEvent == null) return 0;
        EcosystemEvents.Event e = new EcosystemEvents.Event(
                EcosystemPins.GSAI + ":issue:" + System.currentTimeMillis() + ":" + Long.toHexString(System.nanoTime()),
                EcosystemPins.GSAI, EcosystemEvents.Type.ISSUE_EVENT, System.currentTimeMillis(), issueEvent);
        return hub.publish(e);
    }

    /** Called by the receiver (main thread): verifies the sender and applies the event. */
    boolean onIncoming(String json, String sender) { return hub.receive(json, sender, System.currentTimeMillis()); }

    /** The sending package Android vouches for (Android 14+, sender shared its identity), or null. */
    static String sentFrom(BroadcastReceiver r) {
        if (Build.VERSION.SDK_INT >= 34) { try { return r.getSentFromPackage(); } catch (Throwable ignored) {} }
        return null;
    }

    /** Opens the peer app with this conversation's summary + memory cursor (Android 14+: identity shared for verification). */
    boolean handOff(Context activity, String pkg, EcosystemEvents.Handoff h) {
        if (!pinned(ctx, pkg)) return false;
        Intent i = new Intent(EcosystemEvents.ACTION_HANDOFF).setPackage(pkg)
                .putExtra(EcosystemEvents.EXTRA_HANDOFF, h.encode())
                .putExtra("handoff", h.encode())
                .putExtra("source", EcosystemPins.GSAI)
                .putExtra("summary", h.summary == null ? "" : h.summary)
                .putExtra("title", h.title == null ? "" : h.title);
        if (i.resolveActivity(ctx.getPackageManager()) == null) return false;
        try {
            if (Build.VERSION.SDK_INT >= 34) activity.startActivity(i, ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
            else activity.startActivity(i);
            handoffSent(pkg, h.title);
            return true;
        } catch (Exception e) { return false; }
    }

    /** Sends a song request to Source Music. Android 14+ shares identity so Source Music can cert-check the sender. */
    boolean sendMusic(Context activity, String query, boolean autoSave) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty() || !pinned(ctx, EcosystemPins.SOURCEMUSIC)) return false;
        Intent i = new Intent(MusicHandoff.ACTION).setPackage(EcosystemPins.SOURCEMUSIC)
                .putExtra(MusicHandoff.EXTRA_QUERY, q)
                .putExtra(MusicHandoff.EXTRA_AUTOSAVE, autoSave)
                .putExtra("source", EcosystemPins.GSAI);
        if (i.resolveActivity(ctx.getPackageManager()) == null) return false;
        try {
            if (Build.VERSION.SDK_INT >= 34) activity.startActivity(i, ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
            else activity.startActivity(i);
            handoffSent(EcosystemPins.SOURCEMUSIC, "Song request");
            return true;
        } catch (Exception e) { return false; }
    }

    static boolean installed(Context c, String pkg) { try { c.getPackageManager().getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; } }

    /** Installed, exactly one current signer, SHA-256 equal to the pin. */
    @SuppressWarnings("deprecation")
    static boolean pinned(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            Signature[] sig;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo == null || pi.signingInfo.hasMultipleSigners()) return false;
                Signature[] h = pi.signingInfo.getSigningCertificateHistory();
                sig = h == null || h.length == 0 ? null : new Signature[]{h[h.length - 1]};
            } else sig = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures;
            return sig != null && sig.length == 1 && EcosystemPins.pinned(pkg, EcosystemPins.sha256Hex(sig[0].toByteArray()));
        } catch (Exception e) { return false; }
    }
}
