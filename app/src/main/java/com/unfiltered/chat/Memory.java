package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** v4.6: facts the user asked the assistant to remember. Stored on the phone only, sent with every conversation. */
public final class Memory {
    private Memory() {}

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("memory", Context.MODE_PRIVATE); }

    public static List<String> all(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) { String s = a.optString(i, "").trim(); if (!s.isEmpty()) out.add(s); }
        } catch (Exception ignored) {}
        return out;
    }

    private static void save(Context c, List<String> l) {
        JSONArray a = new JSONArray();
        for (String s : l) a.put(s);
        p(c).edit().putString("items", a.toString()).apply();
    }

    /** Adds a fact (no exact duplicates). Returns false if it was already there or empty. */
    public static boolean add(Context c, String fact) {
        String f = clean(fact);
        if (f.isEmpty()) return false;
        List<String> l = all(c);
        for (String s : l) if (s.equalsIgnoreCase(f)) return false;
        l.add(f);
        while (l.size() > 100) l.remove(0);
        save(c, l);
        return true;
    }

    public static void remove(Context c, int index) {
        List<String> l = all(c);
        if (index >= 0 && index < l.size()) { l.remove(index); save(c, l); }
    }

    public static boolean has(Context c, String fact) {
        String f = clean(fact);
        for (String s : all(c)) if (s.equalsIgnoreCase(f)) return true;
        return false;
    }

    static String clean(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        if (t.length() > 300) t = t.substring(0, 300);
        if (!t.isEmpty()) t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        return t;
    }

    /** Block added to the system prompt; empty when nothing is saved. */
    public static String promptBlock(Context c) {
        List<String> l = all(c);
        if (l.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("What you remember about the user (saved at their request; use it naturally when relevant, don't recite it):\n");
        for (String s : l) sb.append("- ").append(s).append('\n');
        return sb.toString().trim();
    }

    private static final Pattern CMD = Pattern.compile(
            "^\\s*(?:hey[,\\s]+)?(?:please\\s+)?(?:remember(?:\\s+that)?|don'?t\\s+forget(?:\\s+that)?|note\\s+that)\\s*[:,\\-]?\\s+(.{3,})$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** The fact in "remember that …" style messages, or null. "Remember when …" is not a command. */
    public static String command(String text) {
        if (text == null) return null;
        Matcher m = CMD.matcher(text.trim());
        if (!m.find()) return null;
        String f = m.group(1).trim();
        String low = f.toLowerCase(Locale.US);
        if (low.startsWith("when ") || low.startsWith("what ") || low.startsWith("how ") || low.startsWith("the time")) return null;
        f = f.replaceAll("[\\s.!]+$", "");
        // first person -> about the user
        f = f.replaceAll("(?i)^i am ", "I am ").replaceAll("(?i)^i'm ", "I'm ");
        return f.isEmpty() ? null : f;
    }

    private static final Pattern[] HINTS = {
            Pattern.compile("\\b(my name is [A-Za-z][\\w' -]{1,30})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(call me [A-Za-z][\\w' -]{1,20})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i live in [A-Za-z][\\w', -]{1,40})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i'?m allergic to [\\w', -]{2,40})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i am allergic to [\\w', -]{2,40})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(my birthday is [\\w', -]{2,30})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(my favou?rite [\\w ]{2,20} is [\\w', -]{2,30})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i work as [\\w', -]{2,40})", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i prefer [\\w', -]{2,40})", Pattern.CASE_INSENSITIVE),
    };

    /** A fact worth offering to remember from an ordinary message, or null. */
    public static String suggestion(Context c, String text) {
        if (text == null || command(text) != null) return null;
        for (Pattern p : HINTS) {
            Matcher m = p.matcher(text);
            if (m.find()) {
                String f = clean(m.group(1).replaceAll("[\\s.,!]+$", ""));
                if (f.length() >= 6 && !has(c, f)) return f;
            }
        }
        return null;
    }
}
