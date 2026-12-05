package com.unfiltered.chat;

import org.json.JSONArray;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Free HTTPS lookup for MUI: whole-web search plus a plain-page read.
 * Tries DuckDuckGo HTML, then DuckDuckGo Lite, then Brave, Bing, or Mojeek,
 * and always keeps Wikipedia OpenSearch as a supplement. Used only when web
 * tools are on and Private mode is off. Results are capped and stripped to text.
 */
public final class WebTools {
    private WebTools() {}
    static final int MAX_CHARS = 6000;
    static final int MAX_HITS = 8;

    // Distinct engine URLs so the built APK can be inspected for whole-web search.
    static final String DDG_HTML = "https://html.duckduckgo.com/html/";
    static final String DDG_LITE = "https://lite.duckduckgo.com/lite/";
    static final String BRAVE_SEARCH = "https://search.brave.com/search?q=";
    static final String BING_SEARCH = "https://www.bing.com/search?q=";
    static final String MOJEEK_SEARCH = "https://www.mojeek.com/search?q=";

    static final class Hit {
        final String title, url, source;
        Hit(String title, String url, String source) { this.title = title; this.url = url; this.source = source; }
    }

    public static String search(String query) throws Exception {
        if (query == null || query.trim().isEmpty()) return "No search query.";
        String q = query.trim();
        List<Hit> hits = new ArrayList<>();
        StringBuilder notes = new StringBuilder();
        collect(hits, notes, "DuckDuckGo", () -> parseDdgHtml(fetch(DDG_HTML + "?q=" + enc(q))));
        if (hits.size() < 3) {
            collect(hits, notes, "DuckDuckGo", () -> {
                String body = "q=" + enc(q) + "&b=";
                return parseDdgHtml(Net.webText("POST", DDG_HTML, "application/x-www-form-urlencoded", body.getBytes("UTF-8")));
            });
        }
        if (hits.size() < 3) collect(hits, notes, "DuckDuckGo Lite", () -> parseGeneric(fetch(DDG_LITE + "?q=" + enc(q)), "DuckDuckGo Lite"));
        if (hits.size() < 3) collect(hits, notes, "Brave", () -> parseGeneric(fetch(BRAVE_SEARCH + enc(q)), "Brave"));
        if (hits.size() < 3) collect(hits, notes, "Bing", () -> parseGeneric(fetch(BING_SEARCH + enc(q)), "Bing"));
        if (hits.size() < 5) collect(hits, notes, "Mojeek", () -> parseGeneric(fetch(MOJEEK_SEARCH + enc(q)), "Mojeek"));
        try { addWikipedia(hits, q); } catch (Exception e) { notes.append("Wikipedia: ").append(e.getMessage()).append('\n'); }

        if (hits.isEmpty()) {
            String msg = "No web results for: " + q;
            if (notes.length() > 0) msg += "\n" + notes;
            return msg;
        }
        StringBuilder sb = new StringBuilder("Web search results for \"").append(q).append("\":\n");
        int i = 0;
        for (Hit h : hits) {
            if (i >= MAX_HITS) break;
            i++;
            sb.append(i).append(". ").append(h.title);
            if (h.source != null && !h.source.isEmpty()) sb.append(" (").append(h.source).append(')');
            sb.append('\n');
            if (h.url != null && !h.url.isEmpty()) sb.append("   ").append(h.url).append('\n');
        }
        return trim(sb.toString());
    }

    public static String readPage(String url) throws Exception {
        if (url == null) throw new Exception("No URL");
        String u = url.trim();
        if (!u.toLowerCase(Locale.US).startsWith("https://")) throw new Exception("Only https pages can be read.");
        String raw = Net.webText("GET", u, null, null);
        String text = htmlToText(raw);
        if (text.isEmpty()) return "No readable text on that page.";
        return trim(text);
    }

    interface Source { List<Hit> run() throws Exception; }

    static void collect(List<Hit> hits, StringBuilder notes, String name, Source src) {
        try {
            List<Hit> found = src.run();
            if (found == null || found.isEmpty()) { notes.append(name).append(": no results\n"); return; }
            for (Hit h : found) addHit(hits, h);
        } catch (Exception e) {
            String m = e.getMessage();
            notes.append(name).append(" unavailable");
            if (m != null && !m.isEmpty()) notes.append(" (").append(m.length() > 80 ? m.substring(0, 80) : m).append(')');
            notes.append('\n');
        }
    }

    static void addHit(List<Hit> hits, Hit h) {
        if (h == null || h.url == null || h.url.isEmpty()) return;
        String u = unwrap(h.url);
        if (!u.toLowerCase(Locale.US).startsWith("https://")) return;
        if (isJunkUrl(u)) return;
        String title = (h.title == null || h.title.isEmpty()) ? u : tidy(h.title);
        for (Hit x : hits) if (x.url.equalsIgnoreCase(u) || (title.length() > 8 && x.title.equalsIgnoreCase(title))) return;
        hits.add(new Hit(title, u, h.source));
    }

    static String fetch(String url) throws Exception { return Net.webText("GET", url, null, null); }
    static String enc(String q) throws Exception { return URLEncoder.encode(q, "UTF-8"); }

    static List<Hit> parseDdgHtml(String html) {
        List<Hit> out = new ArrayList<>();
        if (html == null) return out;
        Pattern p = Pattern.compile("(?is)class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>");
        Matcher m = p.matcher(html);
        while (m.find() && out.size() < MAX_HITS) {
            out.add(new Hit(tidy(htmlToText(m.group(2))), m.group(1), "DuckDuckGo"));
        }
        if (out.isEmpty()) {
            // href before class
            p = Pattern.compile("(?is)href=\"([^\"]+)\"[^>]*class=\"result__a\"[^>]*>(.*?)</a>");
            m = p.matcher(html);
            while (m.find() && out.size() < MAX_HITS) {
                out.add(new Hit(tidy(htmlToText(m.group(2))), m.group(1), "DuckDuckGo"));
            }
        }
        return out;
    }

    static List<Hit> parseGeneric(String html, String source) {
        List<Hit> out = new ArrayList<>();
        if (html == null) return out;
        // Common result headings: <h2><a href>, <a class="result-title" or similar
        Pattern[] ps = new Pattern[] {
            Pattern.compile("(?is)<h2[^>]*>\\s*<a[^>]+href=\"([^\"]+)\"[^>]*>(.*?)</a>"),
            Pattern.compile("(?is)<a[^>]+class=\"[^\"]*(?:result__a|result-header|result-title|title)[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>"),
            Pattern.compile("(?is)<a[^>]+href=\"([^\"]+)\"[^>]*class=\"[^\"]*(?:result__a|result-header|result-title|title)[^\"]*\"[^>]*>(.*?)</a>")
        };
        for (Pattern p : ps) {
            Matcher m = p.matcher(html);
            while (m.find() && out.size() < MAX_HITS) {
                String href = m.group(1);
                String title = tidy(htmlToText(m.group(2)));
                if (title.length() < 3) continue;
                if (isJunkUrl(unwrap(href))) continue;
                out.add(new Hit(title, href, source));
            }
            if (!out.isEmpty()) return out;
        }
        // Last resort: https links with reasonably long link text
        Matcher m = Pattern.compile("(?is)<a[^>]+href=\"(https://[^\"]+)\"[^>]*>(.*?)</a>").matcher(html);
        while (m.find() && out.size() < MAX_HITS) {
            String href = m.group(1);
            String title = tidy(htmlToText(m.group(2)));
            if (title.length() < 8 || isJunkUrl(unwrap(href))) continue;
            out.add(new Hit(title, href, source));
        }
        return out;
    }

    static void addWikipedia(List<Hit> hits, String q) throws Exception {
        String url = "https://en.wikipedia.org/w/api.php?action=opensearch&limit=3&namespace=0&format=json&search=" + enc(q);
        Net.PURPOSE.set("web");
        try {
            String raw = Net.text("GET", url, null, null);
            JSONArray a = new JSONArray(raw);
            JSONArray titles = a.optJSONArray(1);
            JSONArray links = a.optJSONArray(3);
            if (titles == null) return;
            for (int i = 0; i < titles.length(); i++) {
                String title = titles.optString(i);
                String link = links != null ? links.optString(i, "") : "";
                if (title.isEmpty()) continue;
                addHit(hits, new Hit(title, link, "Wikipedia"));
            }
        } finally { Net.PURPOSE.remove(); }
    }

    static String unwrap(String href) {
        if (href == null) return "";
        String u = href.replace("&amp;", "&").trim();
        try {
            int i = u.indexOf("uddg=");
            if (i >= 0) {
                String rest = u.substring(i + 5);
                int amp = rest.indexOf('&');
                if (amp >= 0) rest = rest.substring(0, amp);
                u = URLDecoder.decode(rest, "UTF-8");
            }
        } catch (Exception ignored) {}
        return u;
    }

    static boolean isJunkUrl(String u) {
        String l = u.toLowerCase(Locale.US);
        if (l.contains("duckduckgo.com/y.js") || l.contains("/ads?") || l.contains("doubleclick") || l.contains("googleadservices")) return true;
        if (l.contains("javascript:") || l.contains("mailto:") || l.contains("apple.com/itunes")) return true;
        // skip the search engines' own chrome/help pages as "results"
        if (l.matches("https://(html\\.)?duckduckgo\\.com/html/?") || l.equals("https://lite.duckduckgo.com/lite/")
                || l.startsWith("https://search.brave.com/") && !l.contains("/search")
                || l.equals("https://www.bing.com/") || l.equals("https://www.mojeek.com/")) return true;
        return false;
    }

    static String tidy(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", " ").trim();
    }

    static String htmlToText(String html) {
        if (html == null) return "";
        String s = html;
        s = s.replaceAll("(?is)<script[^>]*>.*?</script>", " ");
        s = s.replaceAll("(?is)<style[^>]*>.*?</style>", " ");
        s = s.replaceAll("(?is)<noscript[^>]*>.*?</noscript>", " ");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</p>", "\n");
        s = s.replaceAll("(?i)</h[1-6]>", "\n");
        s = s.replaceAll("(?i)<[^>]+>", " ");
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"");
        Matcher m = Pattern.compile("&#(\\d+);").matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            try { m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1))))); }
            catch (Exception e) { m.appendReplacement(sb, ""); }
        }
        m.appendTail(sb);
        s = sb.toString().replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        return s;
    }

    static String trim(String s) {
        if (s.length() <= MAX_CHARS) return s;
        return s.substring(0, MAX_CHARS) + "\n…(truncated)";
    }
}
