package com.unfiltered.chat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.11: picture requests in Kate's own words (pure Java, unit tested).
 * DRAW = make a new picture ("draw a portrait of my grandma", "generate an image of a castle at night").
 * FIND = photos from the internet ("show me photos of the Eiffel Tower", "find pictures of red foxes").
 */
public final class PicAsk {
    private PicAsk() {}

    public static final int DRAW = 1, FIND = 2;

    public static final class Ask {
        public final int kind; public final String subject;
        Ask(int kind, String subject) { this.kind = kind; this.subject = subject; }
    }

    private static final String LEAD = "^\\s*(?:hey\\s+\\w+[,!]?\\s+)?(?:ok(?:ay)?[,!]?\\s+)?(?:please\\s+)?(?:can you\\s+|could you\\s+|would you\\s+|will you\\s+|i want you to\\s+|i'd like you to\\s+)?(?:please\\s+)?";
    private static final String NOUN = "(?:picture|pic|image|drawing|painting|portrait|illustration|sketch|artwork|art|photo|render|wallpaper)s?";

    private static final Pattern DRAW_VERB = Pattern.compile(
            LEAD + "(?:draw|paint|sketch|illustrate)\\s+(?:me\\s+|us\\s+)?(?:a|an|another|one more|some)?\\s*(?:" + NOUN + "\\s+(?:of|showing|with)\\s+)?(.+?)[.!?]*\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern DRAW_MAKE = Pattern.compile(
            LEAD + "(?:make|create|generate|render|design|produce|give me)\\s+(?:me\\s+|us\\s+)?(?:a|an|another|one more|some)?\\s*(?:new\\s+|realistic\\s+|ai\\s+|quick\\s+)?"
            + "(?:picture|pic|image|drawing|painting|portrait|illustration|sketch|artwork|wallpaper|render)s?\\s+(?:of|showing|with|for)\\s+(.+?)[.!?]*\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern FIND_P = Pattern.compile(
            LEAD + "(?:show|find|search|look up|pull up|get|fetch|bring up|google)\\s+(?:me\\s+|us\\s+)?(?:for\\s+)?(?:a|an|some|real|actual|more)?\\s*(?:real\\s+|actual\\s+)?"
            + "(?:photo|photograph|picture|pic|image)s?\\s+(?:of|from|showing|with)\\s+(.+?)[.!?]*\\s*(?:online|from the (?:internet|web))?[.!?]*\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern LOOK = Pattern.compile(
            "^\\s*(?:hey\\s+\\w+[,!]?\\s+)?what\\s+(?:does|do)\\s+(.+?)\\s+look\\s+like[.!?]*\\s*$", Pattern.CASE_INSENSITIVE);

    public static Ask parse(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty() || t.length() > 1500) return null;
        Matcher m = FIND_P.matcher(t);
        if (m.find()) return ok(FIND, m.group(1));
        m = LOOK.matcher(t);
        if (m.find()) return ok(FIND, m.group(1));
        m = DRAW_MAKE.matcher(t);
        if (m.find()) return ok(DRAW, m.group(1));
        m = DRAW_VERB.matcher(t);
        if (m.find()) {
            String s = m.group(1).trim();
            if (s.matches("(?i)(a\\s+)?(conclusion|line|breath|map|blank|bath|card|lots?)\\b.*")) return null;   // "draw a conclusion", "draw a bath"
            return ok(DRAW, s);
        }
        return null;
    }

    private static Ask ok(int kind, String s) {
        if (s == null) return null;
        s = s.trim().replaceAll("^[\"\u201C']+|[\"\u201D']+$", "").trim();
        if (s.isEmpty() || s.length() < 2) return null;
        return new Ask(kind, s);
    }
}
