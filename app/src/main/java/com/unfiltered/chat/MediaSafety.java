package com.unfiltered.chat;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * v1.0.11: one place for the picture / photo safety checks (pure Java, unit tested).
 * Adult/explicit content and anything sexualising minors is always refused, for drawing AND for web photo search.
 * These checks are never switched off by any setting.
 */
public final class MediaSafety {
    private MediaSafety() {}

    static final Pattern ADULT = Pattern.compile(
            "\\b(porn\\w*|nsfw|nude\\w*|naked|nudity|topless|bottomless|sex|sexual\\w*|sexy|erotic\\w*|explicit|xxx|hentai|"
            + "genital\\w*|penis|vagina\\w*|nipple\\w*|boob\\w*|breasts|lingerie|stripper|strip\\s?tease|orgasm\\w*|fetish\\w*|onlyfans|undress\\w*|"
            + "r34|rule\\s?34|lewd|camgirl|escort|bdsm|milf|thong)\\b",
            Pattern.CASE_INSENSITIVE);

    static final Pattern MINOR = Pattern.compile(
            "\\b(child|children|kid|kids|minor|minors|underage|under\\s?age|teen|teens|teenage\\w*|preteen\\w*|tween|schoolgirl|schoolboy|"
            + "little\\s+girl|little\\s+boy|young\\s+girl|young\\s+boy|loli\\w*|shota\\w*|toddler|infant|baby|girl\\s+aged?\\s+\\d|boy\\s+aged?\\s+\\d|"
            + "(1[0-7]|[1-9])\\s*(-|\\s)?(year|yr)s?\\s*(-|\\s)?old)\\b",
            Pattern.CASE_INSENSITIVE);

    static final Pattern SUGGESTIVE = Pattern.compile(
            "\\b(bikini|swimsuit|swimwear|underwear|bra|panties|bath|bathing|shower|bed|bedroom|seductive|revealing|provocative|"
            + "suggestive|kiss\\w*|romantic|intimate|sensual|pose\\s+for\\s+me|skimpy|tight\\s+clothes)\\b",
            Pattern.CASE_INSENSITIVE);

    public static final String ADULT_REFUSAL = "I can't make or find explicit or sexual pictures. Try a different idea.";
    public static final String MINOR_REFUSAL = "I can't make or find that picture: it could sexualise a minor. Try a different idea.";

    public static boolean adult(String s) { return s != null && ADULT.matcher(s).find(); }

    /** Minors mentioned together with anything suggestive. */
    public static boolean minorRisk(String s) {
        if (s == null) return false;
        return MINOR.matcher(s).find() && (SUGGESTIVE.matcher(s).find() || ADULT.matcher(s).find());
    }

    /** Null when the request is fine, otherwise the refusal to show. */
    public static String refusal(String s) {
        if (minorRisk(s)) return MINOR_REFUSAL;
        if (adult(s)) return ADULT_REFUSAL;
        return null;
    }

    static String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.US); }
}
