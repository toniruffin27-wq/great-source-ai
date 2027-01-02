package com.unfiltered.chat;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognises "play <song> on Source Music", "send this to Source Music" and "hand off to Source Music".
 * Pure Java, unit-tested. The whole message must be the command so normal questions are not taken over.
 */
final class MusicHandoff {
    private MusicHandoff() {}

    static final String PACKAGE = "com.sourcemusic.app";
    static final String ACTION = "com.unfiltered.chat.action.SEND_TO_MUSIC";
    static final String EXTRA_QUERY = "query";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_AUTOSAVE = "autosave";

    static final class Request {
        final String query;
        final boolean useLast;
        Request(String q, boolean last) { query = q; useLast = last; }
    }

    private static final String PREFIX =
            "^(?:(?:hey|ok|okay|please|now|and|so|great source|mui)[,\\s]+)*"
            + "(?:(?:can|could|would|will)\\s+you\\s+)?(?:please\\s+)?";

    private static final Pattern PLAY = Pattern.compile(
            PREFIX + "(?:play|put\\s+on|listen\\s+to|queue|find|search(?:\\s+for)?|look\\s+up)\\s+(.+?)\\s+"
            + "(?:on|in|with|using)\\s+source\\s*music(?:\\s+and\\s+(?:save|add|download)(?:\\s+(?:it|that|the\\s+song))?(?:\\s+to\\s+(?:my\\s+)?library)?)?\\s*[.!?]*\\s*$", Pattern.CASE_INSENSITIVE);

    private static final Pattern SEND = Pattern.compile(
            PREFIX + "(?:send|pass|share|give|take)\\s+(.+?)(?:\\s+(?:over|along))?\\s+"
            + "to\\s+source\\s*music\\s*[.!?]*\\s*$", Pattern.CASE_INSENSITIVE);

    private static final Pattern HANDOFF = Pattern.compile(
            PREFIX + "(?:hand\\s+off|switch)\\s+to\\s+source\\s*music\\s*[.!?]*\\s*$", Pattern.CASE_INSENSITIVE);

    private static final Pattern YT_URL = Pattern.compile(
            "https?://(?:[A-Za-z0-9-]+\\.)*(?:youtube\\.com|youtu\\.be)/[^\\s<>\\\"]+", Pattern.CASE_INSENSITIVE);

    /** Returns null when the text is not a Source Music command. */
    static Request parse(String raw) {
        if (raw == null) return null;
        String s = raw.replace('\u2019', '\'').replace('\n', ' ').trim();
        if (s.isEmpty() || s.length() > 4000) return null;
        if (HANDOFF.matcher(s).matches()) return new Request("", true);
        Matcher play = PLAY.matcher(s);
        if (play.matches()) {
            String q = cleanQuery(play.group(1));
            return q.isEmpty() ? null : new Request(q, false);
        }
        Matcher send = SEND.matcher(s);
        if (send.matches()) {
            String c = cleanQuery(send.group(1));
            if (c.isEmpty()) return null;
            if (isReference(c)) return new Request("", true);
            return new Request(c, false);
        }
        return null;
    }

    private static boolean isReference(String s) {
        String l = s.toLowerCase(Locale.US).replaceAll("[.!?]+$", "").trim();
        return l.equals("this") || l.equals("that") || l.equals("it") || l.equals("this one") || l.equals("that one")
                || l.equals("the song") || l.equals("this song") || l.equals("that song")
                || l.equals("the track") || l.equals("this track") || l.equals("that track")
                || l.equals("the chat") || l.equals("this chat") || l.equals("our chat");
    }

    static String cleanQuery(String raw) {
        String s = raw == null ? "" : raw.trim();
        s = s.replaceAll("^[\\\"'\\u201C\\u2018]+|[\\\"'\\u201D\\u2019]+$", "").trim();
        if (s.length() > 400) s = s.substring(0, 400).trim();
        return s;
    }

    /** What gets sent: inline query, or a YouTube link from the last reply, else a short text request. */
    static String content(Request r, String lastReply, String lastUser) {
        if (r != null && !r.useLast && r.query != null && !r.query.isEmpty()) return r.query;
        String reply = lastReply == null ? "" : lastReply.trim();
        String fromReply = extractYouTubeUrl(reply);
        if (!fromReply.isEmpty()) return fromReply;
        String shortReply = cleanQuery(reply.replaceAll("\\s+", " "));
        if (!shortReply.isEmpty() && shortReply.length() <= 300) return shortReply;
        String user = cleanQuery((lastUser == null ? "" : lastUser).replaceAll("\\s+", " "));
        if (!user.isEmpty()) return user;
        return shortReply;
    }

    static String extractYouTubeUrl(String text) {
        if (text == null || text.isEmpty()) return "";
        Matcher m = YT_URL.matcher(text);
        if (!m.find()) return "";
        String u = m.group();
        while (!u.isEmpty() && ".,;:!?)]}".indexOf(u.charAt(u.length() - 1)) >= 0) u = u.substring(0, u.length() - 1);
        return u;
    }
}
