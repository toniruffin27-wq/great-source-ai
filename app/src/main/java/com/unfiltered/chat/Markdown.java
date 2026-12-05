package com.unfiltered.chat;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

/** Strips common Markdown for display, read-aloud and saving. Bold becomes real bold in display. */
public final class Markdown {
    private static final char B_ON = '\u0001', B_OFF = '\u0002';
    private Markdown() {}

    /** Cleaned text with bold markers (internal). */
    static String clean(String raw) {
        if (raw == null) return "";
        String[] lines = raw.replace("\r\n", "\n").split("\n", -1);
        StringBuilder out = new StringBuilder();
        boolean fence = false;
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("```") || t.startsWith("~~~")) { fence = !fence; continue; }
            if (fence) { out.append(line).append('\n'); continue; }
            if (t.matches("([-*_])(\\s*\\1){2,}")) { out.append('\n'); continue; } // horizontal rule
            String l = line;
            l = l.replaceFirst("^\\s{0,3}#{1,6}\\s+", "");          // headings
            l = l.replaceFirst("\\s+#+\\s*$", "");
            l = l.replaceFirst("^(\\s*>\\s?)+", "");                 // quotes
            l = l.replaceFirst("^(\\s*)[-*+]\\s+", "$1\u2022 ");     // bullets
            l = l.replace("`", "");                                  // inline code
            l = l.replaceAll("\\*\\*(.+?)\\*\\*", B_ON + "$1" + B_OFF);
            l = l.replaceAll("(?<!\\w)__(.+?)__(?!\\w)", B_ON + "$1" + B_OFF);
            l = l.replaceAll("(?<![\\w*])\\*(?=\\S)(.+?)(?<=\\S)\\*(?![\\w*])", "$1");
            l = l.replaceAll("(?<!\\w)_(?=\\S)(.+?)(?<=\\S)_(?!\\w)", "$1");
            out.append(l).append('\n');
        }
        String s = out.toString().replaceAll("\n[ \t]*\n([ \t]*\n)+", "\n\n");
        return s.trim();
    }

    /** Plain cleaned text (for TTS and saving). */
    static String plain(String raw) {
        return clean(raw).replace(String.valueOf(B_ON), "").replace(String.valueOf(B_OFF), "");
    }

    /** Cleaned text with bold spans (for display). */
    static CharSequence display(String raw) {
        String s = clean(raw);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == B_ON) start = sb.length();
            else if (ch == B_OFF) {
                if (start >= 0 && sb.length() > start)
                    sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                start = -1;
            } else sb.append(ch);
        }
        return sb;
    }
}
