package com.unfiltered.chat;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.9: "send that to my bot Robert" (typed or spoken). Pure Java, unit-tested.
 * The whole message must be the command (optionally with inline content after a colon), so ordinary questions
 * that merely contain "send it to" are not taken over. Matches never go to the chat model.
 */
public final class BotCommand {
    private BotCommand() {}

    /** Contract with SourceBots (0.7.9+). */
    public static final String ACTION = "com.sourcebots.action.SEND_TO_BOT";
    public static final String EXTRA_BOT_NAME = "bot_name";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_SOURCE = "source";
    public static final String EXTRA_START = "start";
    public static final String EXTRA_REQUEST_ID = "request_id";
    public static final String SOURCE = "great_source";

    public static final class Parsed {
        public final String botName;   // as spoken / typed, trimmed, without "my bot"
        public final String inline;    // content given after a colon / dash, or "" (then: last reply, else her idea)
        public final boolean saidBot;  // "bot" was said ("my bot Robert")
        Parsed(String n, String i, boolean b) { botName = n; inline = i; saidBot = b; }
    }

    private static final Pattern CMD = Pattern.compile(
            "^(?:(?:hey|ok|okay|please|now|and|so|great source|mui)[,\\s]+)*"
            + "(?:(?:can|could|would|will) you\\s+)?(?:please\\s+)?"
            + "(?:send|give|pass)\\s+(?:(?:this|that|it)(?:\\s+(?:one|reply|answer|response|idea|message|over|along|on))?)\\s+"
            + "(?:over\\s+|along\\s+|on\\s+)?to\\s+"
            + "(?:(my|the)\\s+)?(?:(bot|sourcebot|source bot)s?\\s+(?:called\\s+|named\\s+)?)?"
            + "(.+?)"
            + "(?:\\s+(?:in|on)\\s+source\\s*bots?)?"
            + "(?:[,\\s]+please)?\\s*[.!?]*\\s*$",
            Pattern.CASE_INSENSITIVE);

    private static final Set<String> NOT_NAMES = new HashSet<>(Arrays.asList(
            "me", "us", "you", "him", "her", "them", "it", "everyone", "everybody", "someone", "somebody", "anyone",
            "the", "a", "an", "my", "your", "our", "their", "his", "this", "that",
            "chat", "model", "function", "next", "list", "end", "top", "bottom", "printer", "email", "clipboard"));

    /** Returns null when the text is not a send-to-bot command. */
    public static Parsed parse(String raw) {
        if (raw == null) return null;
        String s = raw.replace('\u2019', '\'').replace('\n', ' ').trim();
        if (s.isEmpty() || s.length() > 4000) return null;
        String inline = "";
        // "send this to my bot Robert: <content>"  /  "... Robert - <content>"
        Matcher sep = Pattern.compile("^(.{1,120}?)\\s*(?::|\\s[-\u2013\u2014]\\s)\\s*(.+)$", Pattern.DOTALL).matcher(s);
        String head = s;
        if (sep.matches() && CMD.matcher(sep.group(1).trim()).matches()) { head = sep.group(1).trim(); inline = sep.group(2).trim(); }
        Matcher m = CMD.matcher(head);
        if (!m.matches()) return null;
        String owner = m.group(1);
        boolean saidBot = m.group(2) != null;
        String name = m.group(3).trim().replaceAll("^[\"'\u201C]+|[\"'\u201D]+$", "").trim();
        if (name.isEmpty()) return null;
        String[] words = name.split("\\s+");
        if (words.length > (saidBot ? 4 : 3)) return null;
        if (!name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} '._-]*")) return null;
        if (!saidBot) {
            // without the word "bot", be strict so normal requests are not taken over
            if (owner != null && "the".equalsIgnoreCase(owner)) return null;
            if (NOT_NAMES.contains(words[0].toLowerCase(Locale.US))) return null;
        } else if (NOT_NAMES.contains(name.toLowerCase(Locale.US)) && !"model".equalsIgnoreCase(name)) {
            return null;
        }
        return new Parsed(name, inline, saidBot);
    }

    /**
     * What gets sent: inline content if given; else the last assistant reply (cleaned like the button);
     * else the idea she described just before (her previous message). "" when there is nothing.
     */
    public static String content(Parsed p, String lastReply, String previousUserText) {
        if (p != null && p.inline != null && !p.inline.isEmpty()) return SbLink.clean(p.inline);
        String r = SbLink.clean(lastReply);
        if (!r.isEmpty()) return r;
        return SbLink.clean(previousUserText);
    }

    /** Short confirm line shown in the chat (and spoken in live chat). */
    public static String confirmLine(String botName) {
        return "Sent to your SourceBots bot \u201C" + botName + "\u201D.";
    }
}
