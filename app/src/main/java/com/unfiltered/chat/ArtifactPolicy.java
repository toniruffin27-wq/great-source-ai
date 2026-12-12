package com.unfiltered.chat;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.15 artifact panel rules (pure Java, unit-tested). Finds the newest previewable block in a reply
 * (HTML, SVG, or code) and wraps it in a locked-down document: a strict CSP with no network, no frames,
 * no forms. The panel's WebView loads it with an opaque origin and these settings (never relaxed):
 * file access off, content access off, DOM storage off, no JavaScript bridge objects.
 */
final class ArtifactPolicy {
    private ArtifactPolicy() {}

    static final boolean ALLOW_FILE_ACCESS = false, ALLOW_CONTENT_ACCESS = false, DOM_STORAGE = false,
            DATABASE = false, JS_BRIDGES = false, SAVE_FORM_DATA = false, GEOLOCATION = false;
    /** Scripts may run inside the sealed preview (live HTML), but CSP blocks every network/frame/form route out. */
    static final String CSP = "default-src 'none'; img-src data: blob:; media-src data: blob:; style-src 'unsafe-inline'; "
            + "font-src data:; script-src 'unsafe-inline'; connect-src 'none'; frame-src 'none'; child-src 'none'; "
            + "form-action 'none'; base-uri 'none'; object-src 'none'";
    static final int MIN_CODE_LINES = 6;

    static final class Artifact {
        final String kind, lang, body, title;
        Artifact(String kind, String lang, String body, String title) { this.kind = kind; this.lang = lang; this.body = body; this.title = title; }
    }

    private static final Pattern FENCE = Pattern.compile("(?s)\u0060\u0060\u0060\\s*([A-Za-z0-9+#._-]*)[^\\n]*\\n(.*?)\u0060\u0060\u0060");

    /** Newest previewable block, or null. */
    static Artifact extract(String reply) {
        if (reply == null) return null;
        Matcher m = FENCE.matcher(reply);
        Artifact last = null;
        while (m.find()) {
            String lang = m.group(1).toLowerCase(Locale.US), body = m.group(2);
            if (body.trim().isEmpty()) continue;
            if (lang.equals("html") || lang.equals("htm") || (lang.isEmpty() && body.trim().toLowerCase(Locale.US).startsWith("<!doctype html")))
                last = new Artifact("html", "html", body, titleOf(body, "HTML preview"));
            else if (lang.equals("svg") || (lang.equals("xml") && body.contains("<svg")))
                last = new Artifact("svg", "svg", body, "SVG preview");
            else if (lines(body) >= MIN_CODE_LINES)
                last = new Artifact("code", lang.isEmpty() ? "text" : lang, body, (lang.isEmpty() ? "Code" : lang) + " \u00B7 " + lines(body) + " lines");
        }
        return last;
    }

    static int lines(String s) { int n = 1; for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') n++; return s.endsWith("\n") ? n - 1 : n; }

    private static String titleOf(String html, String dflt) {
        Matcher t = Pattern.compile("(?is)<title>(.*?)</title>").matcher(html);
        return t.find() && !t.group(1).trim().isEmpty() ? t.group(1).trim() : dflt;
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Full sealed document for the WebView. */
    static String document(Artifact a, boolean night) {
        String meta = "<meta charset=\"utf-8\"><meta http-equiv=\"Content-Security-Policy\" content=\"" + CSP + "\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">";
        String bg = night ? "#16161A" : "#FFFDF8", fg = night ? "#F2F2F2" : "#1A1A1A";
        if ("html".equals(a.kind)) {
            String body = a.body.replaceAll("(?is)<meta[^>]+http-equiv[^>]*>", "");
            if (body.toLowerCase(Locale.US).contains("<head>")) return body.replaceFirst("(?i)<head>", "<head>" + meta);
            return "<!doctype html><html><head>" + meta + "</head><body>" + body + "</body></html>";
        }
        if ("svg".equals(a.kind)) {
            String svg = a.body.replaceAll("(?is)<script\\b.*?</script>", "");
            return "<!doctype html><html><head>" + meta + "<style>html,body{margin:0;height:100%;background:" + bg
                    + "}body{display:flex;align-items:center;justify-content:center}svg{max-width:100%;max-height:100%}</style></head><body>" + svg + "</body></html>";
        }
        return "<!doctype html><html><head>" + meta + "<style>body{margin:0;background:" + bg + ";color:" + fg
                + "}pre{margin:0;padding:16px;font:13px/1.5 monospace;white-space:pre-wrap;word-break:break-word}</style></head><body><pre>"
                + escape(a.body) + "</pre></body></html>";
    }
}
