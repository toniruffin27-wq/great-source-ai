package com.unfiltered.chat;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * v1.0.15 Bots screen (Streamline interop with SourceBots on 127.0.0.1:8097 and SEVZ's auth broker contract).
 * Lists SourceBots' bots and deletes one only after Kate's single confirmation (tap "Yes, delete it" once, or say
 * "yes, delete it" on the live transcript screen). The TrustTokens data:delete scope must answer CONFIRM first.
 * Every delete request is written to an on-device audit log; SourceBots keeps its own deletions.log.
 */
final class BotManagerScreen extends FrameLayout {
    interface Host {
        String sourceBotsToken();
        void saveSourceBotsToken(String token);
        TrustTokens.Verdict deleteVerdict();
        void popup(String msg);
        void closed();
    }

    private final Theme th;
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LinearLayout list;
    private final TextView streamline;
    private EcosystemClient.Bot pending;

    BotManagerScreen(Context c, Theme th, float dens, Host host) {
        super(c);
        this.th = th; this.host = host;
        setBackground(new Backdrop(th, Backdrop.Kind.PLAIN, dens, null).setMotion(c.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE).getBoolean("bgAnim", true)));
        setClickable(true);
        setFocusable(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = LuxeUi.dp(c, 16);
        col.setPadding(pad, pad, pad, pad);
        addView(col, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(LuxeUi.goldTitle(c, th, "Bots \u00B7 SourceBots"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView refresh = LuxeUi.chip(c, th, "Refresh");
        refresh.setOnClickListener(v -> load());
        bar.addView(refresh);
        TextView close = LuxeUi.chip(c, th, "\u2715");
        close.setContentDescription("Close bots");
        close.setOnClickListener(v -> { setVisibility(GONE); host.closed(); });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(LuxeUi.dp(c, 48), LuxeUi.dp(c, 48));
        cl.leftMargin = LuxeUi.dp(c, 6);
        bar.addView(close, cl);
        col.addView(bar);

        streamline = LuxeUi.text(c, th, "", LuxeTokens.T_CAPTION + 1, false);
        streamline.setTextColor(th.hint);
        streamline.setPadding(LuxeUi.dp(c, 4), LuxeUi.dp(c, 6), 0, LuxeUi.dp(c, 8));
        col.addView(streamline);

        LinearLayout tokenRow = new LinearLayout(c);
        tokenRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText tok = new EditText(c);
        tok.setHint("SourceBots runtime token (auto-linked; paste only to override)");
        tok.setHintTextColor(th.hint);
        tok.setTextColor(th.fieldText);
        tok.setSingleLine(true);
        tok.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tok.setText(host.sourceBotsToken());
        tok.setBackground(LuxeUi.outline(c, th, th.fieldBg, StyleTokens.R_INPUT));
        tok.setPadding(LuxeUi.dp(c, 14), LuxeUi.dp(c, 10), LuxeUi.dp(c, 14), LuxeUi.dp(c, 10));
        tokenRow.addView(tok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView save = LuxeUi.chip(c, th, "Save");
        save.setOnClickListener(v -> { host.saveSourceBotsToken(tok.getText().toString().trim()); load(); });
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svp.leftMargin = LuxeUi.dp(c, 8);
        tokenRow.addView(save, svp);
        col.addView(tokenRow);
        TextView tokenNote = LuxeUi.text(c, th, "The runtime token comes from SourceBots automatically when SourceBots is installed. Save an override here, or leave it blank and Save to return to automatic linking.", LuxeTokens.T_CAPTION, false);
        tokenNote.setTextColor(th.hint);
        tokenNote.setPadding(LuxeUi.dp(c, 4), LuxeUi.dp(c, 6), 0, LuxeUi.dp(c, 4));
        col.addView(tokenNote);

        ScrollView sv = new ScrollView(c);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, LuxeUi.dp(c, 12), 0, 0);
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setVisibility(GONE);
    }

    void open() { LuxeUi.reveal(this); bringToFront(); refreshStreamline(); load(); }
    boolean showing() { return getVisibility() == VISIBLE; }

    private void refreshStreamline() {
        PackageManager pm = getContext().getPackageManager();
        boolean sevz = installed(pm, EcosystemClient.SEVZ_PACKAGE), sb = installed(pm, EcosystemClient.SOURCEBOTS_PACKAGE);
        boolean perm = getContext().checkSelfPermission(EcosystemClient.AUTH_PERMISSION) == PackageManager.PERMISSION_GRANTED;
        streamline.setText("SourceBots app: " + (sb ? "installed" : "not installed") + "  \u00B7  SEVZ: " + (sevz ? "installed" : "not installed")
                + "  \u00B7  Ecosystem auth: " + (perm ? "granted (same signing key)" : "not granted (apps need the shared release key)"));
    }

    private static boolean installed(PackageManager pm, String pkg) {
        try { pm.getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }

    private EcosystemClient client() { return new EcosystemClient(EcosystemClient.SOURCEBOTS_BASE, host.sourceBotsToken(), EcosystemClient.HTTP); }

    void load() {
        list.removeAllViews();
        list.addView(LuxeUi.statePanel(getContext(), th, LuxeUi.State.LOADING, "Connecting to SourceBots", "Local bot runtime on 127.0.0.1:8097", null, null));
        new Thread(() -> {
            EcosystemClient cl = client();
            List<EcosystemClient.Bot> bots = null; String err = null;
            if (!cl.health()) err = "SourceBots isn't answering on 127.0.0.1:8097. Open SourceBots once so its bot runtime starts.";
            else try { bots = cl.listBots(); } catch (Exception e) { err = e.getMessage(); }
            final List<EcosystemClient.Bot> fb = bots; final String fe = err;
            ui.post(() -> render(fb, fe));
        }, "bots-load").start();
    }

    private void render(List<EcosystemClient.Bot> bots, String err) {
        list.removeAllViews();
        Context c = getContext();
        if (err != null) { list.addView(LuxeUi.statePanel(c, th, LuxeUi.State.ERROR, "Can't reach your bots", err, "Try again", this::load)); return; }
        if (bots == null || bots.isEmpty()) { list.addView(LuxeUi.statePanel(c, th, LuxeUi.State.EMPTY, "No bots yet", "Bots you make in SourceBots show up here.", null, null)); return; }
        for (final EcosystemClient.Bot b : bots) {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(LuxeUi.card(c, th));
            row.setPadding(LuxeUi.dp(c, 16), LuxeUi.dp(c, 12), LuxeUi.dp(c, 12), LuxeUi.dp(c, 12));
            LinearLayout txt = new LinearLayout(c);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.addView(LuxeUi.text(c, th, b.name, LuxeTokens.T_HEADLINE, true));
            TextView sub = LuxeUi.text(c, th, b.status + (b.lastActive > 0 ? "  \u00B7  last active " + new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(b.lastActive)) : ""), LuxeTokens.T_CAPTION, false);
            sub.setTextColor(th.hint);
            txt.addView(sub);
            row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView del = LuxeUi.dangerButton(c, th, "Delete");
            del.setContentDescription("Delete bot " + b.name);
            del.setOnClickListener(v -> askDelete(b));
            row.addView(del);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.bottomMargin = LuxeUi.dp(c, 10);
            list.addView(row, rl);
        }
    }

    /** Opens the single confirmation for a bot by name (used by the voice path). Returns false if not found. */
    boolean askDeleteByName(final String name) {
        new Thread(() -> {
            EcosystemClient.Bot b = null;
            try { b = EcosystemClient.findByName(client().listBots(), name); } catch (Exception ignored) {}
            final EcosystemClient.Bot fb = b;
            ui.post(() -> { if (fb != null) askDelete(fb); else host.popup("No bot named " + name); });
        }, "bots-find").start();
        return true;
    }

    private void askDelete(final EcosystemClient.Bot b) {
        TrustTokens.Verdict v = host.deleteVerdict();
        if (v == TrustTokens.Verdict.DENY) { host.popup("Unlock Great Source AI first"); return; }
        pending = b;
        Context c = getContext();
        final LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LuxeUi.card(c, th));
        card.setPadding(LuxeUi.dp(c, 22), LuxeUi.dp(c, 18), LuxeUi.dp(c, 22), LuxeUi.dp(c, 18));
        card.setTag("confirm");
        card.addView(LuxeUi.goldTitle(c, th, "Delete " + b.name + "?"));
        TextView body = LuxeUi.text(c, th, "This removes " + b.name + " from SourceBots: its registry entry, transcripts, memory, attached files, schedules and trust tokens. It can't be undone. Say \u201Cyes, delete it\u201D on the live transcript screen, or tap once below.", LuxeTokens.T_CALLOUT, false);
        body.setPadding(0, LuxeUi.dp(c, 8), 0, LuxeUi.dp(c, 12));
        card.addView(body);
        LinearLayout btns = new LinearLayout(c);
        TextView yes = LuxeUi.dangerButton(c, th, "Yes, delete it");
        yes.setOnClickListener(x -> confirmPending("tap"));
        btns.addView(yes);
        TextView no = LuxeUi.chip(c, th, "Cancel");
        no.setOnClickListener(x -> { pending = null; list.removeView(card); });
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.leftMargin = LuxeUi.dp(c, 10);
        btns.addView(no, nl);
        card.addView(btns);
        View old = list.findViewWithTag("confirm");
        if (old != null) list.removeView(old);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = LuxeUi.dp(c, 12);
        list.addView(card, 0, lp);
        card.announceForAccessibility("Delete " + b.name + "? Confirm once.");
    }

    boolean hasPending() { return pending != null; }

    /** Kate's single confirmation (tap or spoken "yes, delete it"). */
    void confirmPending(final String via) {
        final EcosystemClient.Bot b = pending;
        if (b == null) return;
        pending = null;
        if (host.deleteVerdict() != TrustTokens.Verdict.CONFIRM) { host.popup("Delete blocked: session locked"); return; }
        new Thread(() -> {
            String res = null, err = null;
            try { res = client().deleteBot(b.id, true); } catch (Exception e) { err = e.getMessage(); }
            audit(b, via, err == null);
            final String fe = err;
            ui.post(() -> { host.popup(fe == null ? "Deleted " + b.name : "Delete failed: " + fe); load(); });
        }, "bots-delete").start();
    }

    private void audit(EcosystemClient.Bot b, String via, boolean ok) {   // v1.0.16: shared readable audit format (DeletionAudit)
        try (FileWriter w = new FileWriter(new File(getContext().getFilesDir(), DeletionAudit.FILE), true)) {
            w.write(DeletionAudit.line("bot", b.name, b.id, via, ok, new Date()));
        } catch (Exception ignored) {}
        if (ok) EcosystemBus.get(getContext()).itemDeleted("bot", b.name);
    }
}
