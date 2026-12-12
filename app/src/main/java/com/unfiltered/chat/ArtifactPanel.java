package com.unfiltered.chat;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.util.Base64;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/**
 * v1.0.15 right-hand artifact panel: live HTML / SVG / code preview in a strictly sandboxed WebView.
 * Opaque origin (base64 data load), file + content access off, DOM storage off, no JavaScript bridge objects,
 * network loads blocked, every navigation and sub-request refused, strict CSP inside the document.
 */
final class ArtifactPanel extends LinearLayout {
    private final Theme th;
    private final TextView title;
    private WebView web;
    private ArtifactPolicy.Artifact current;
    private final Runnable onClose;

    ArtifactPanel(Context c, Theme th, Runnable onClose) {
        super(c);
        this.th = th; this.onClose = onClose;
        setOrientation(VERTICAL);
        setBackground(LuxeUi.card(c, th));
        int p = LuxeUi.dp(c, 10);
        setPadding(p, p, p, p);
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        title = LuxeUi.goldTitle(c, th, "Preview");
        title.setTextSize(LuxeTokens.T_HEADLINE);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView copy = LuxeUi.chip(c, th, "Copy");
        copy.setContentDescription("Copy the previewed code");
        copy.setOnClickListener(v -> copyCode());
        bar.addView(copy);
        TextView close = LuxeUi.chip(c, th, "\u2715");
        close.setContentDescription("Close preview");
        close.setOnClickListener(v -> { hidePanel(); if (onClose != null) onClose.run(); });
        LayoutParams cl = new LayoutParams(LuxeUi.dp(c, 48), LuxeUi.dp(c, 48));
        cl.leftMargin = LuxeUi.dp(c, 6);
        bar.addView(close, cl);
        addView(bar);
        TextView note = LuxeUi.text(c, th, "Sealed preview \u00B7 no network, files or storage", LuxeTokens.T_CAPTION, false);
        note.setTextColor(th.hint);
        note.setPadding(LuxeUi.dp(c, 4), LuxeUi.dp(c, 2), 0, LuxeUi.dp(c, 6));
        addView(note);
        setVisibility(GONE);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView ensureWeb() {
        if (web != null) return web;
        web = new WebView(getContext());
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);                       // live previews only; CSP + blocked loads keep it sealed
        s.setAllowFileAccess(ArtifactPolicy.ALLOW_FILE_ACCESS);
        s.setAllowContentAccess(ArtifactPolicy.ALLOW_CONTENT_ACCESS);
        s.setDomStorageEnabled(ArtifactPolicy.DOM_STORAGE);
        s.setDatabaseEnabled(ArtifactPolicy.DATABASE);
        s.setSaveFormData(ArtifactPolicy.SAVE_FORM_DATA);
        s.setGeolocationEnabled(ArtifactPolicy.GEOLOCATION);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setBlockNetworkLoads(true);
        s.setBlockNetworkImage(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        if (android.os.Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        try { CookieManager.getInstance().setAcceptThirdPartyCookies(web, false); } catch (Exception ignored) {}
        // no addJavascriptInterface: zero JS bridges, no tokens reachable from the page
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String u = r.getUrl() == null ? "" : r.getUrl().toString();
                if (u.startsWith("data:")) return null;
                return new WebResourceResponse("text/plain", "utf-8", 403, "Blocked", null, new ByteArrayInputStream(new byte[0]));
            }
        });
        web.setBackgroundColor(Color.TRANSPARENT);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        addView(web, lp);
        return web;
    }

    void show(ArtifactPolicy.Artifact a) {
        if (a == null) return;
        current = a;
        title.setText(a.title);
        String doc = ArtifactPolicy.document(a, th.night);
        String b64 = Base64.encodeToString(doc.getBytes(StandardCharsets.UTF_8), Base64.NO_PADDING);
        ensureWeb().loadData(b64, "text/html; charset=utf-8", "base64");   // opaque origin
        if (getVisibility() != VISIBLE) LuxeUi.reveal(this);
        announceForAccessibility("Preview open: " + a.title);
    }

    void hidePanel() {
        setVisibility(GONE);
        if (web != null) web.loadUrl("about:blank");
    }

    boolean showing() { return getVisibility() == VISIBLE; }

    void release() { if (web != null) { web.destroy(); web = null; } }

    private void copyCode() {
        if (current == null) return;
        ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("code", current.body));
        announceForAccessibility("Code copied");
    }
}
