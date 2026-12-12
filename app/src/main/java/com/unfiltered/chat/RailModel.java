package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.0.15 left-rail grouping (pure Java, unit-tested): Pinned first, then projects (a chat titled
 * "[Project] title" or "Project: title" belongs to that project), then recency groups from ChatFlow.
 * Untitled chats get an auto-title from their first message.
 */
final class RailModel {
    private RailModel() {}

    static final class Item {
        final String id, title, firstUserText; final long updated; final boolean pinned;
        Item(String id, String title, String firstUserText, long updated, boolean pinned) {
            this.id = id; this.title = title; this.firstUserText = firstUserText; this.updated = updated; this.pinned = pinned;
        }
    }

    private static final Pattern BRACKET = Pattern.compile("^\\s*\\[([^\\]]{1,30})\\]\\s*(.*)$");
    private static final Pattern COLON = Pattern.compile("^\\s*([A-Z][\\w &'-]{1,24}):\\s+(.+)$");

    /** Project name for a title, or null. */
    static String projectOf(String title) {
        if (title == null) return null;
        Matcher b = BRACKET.matcher(title);
        if (b.matches()) return b.group(1).trim();
        Matcher c = COLON.matcher(title);
        if (c.matches()) return c.group(1).trim();
        return null;
    }

    static String displayTitle(Item it) {
        String t = it.title == null ? "" : it.title.trim();
        if (t.isEmpty() || t.equals("New chat")) return ChatFlow.autoTitle(it.firstUserText);
        return t;
    }

    /** Ordered groups (header to items). Items are kept newest-first inside each group. */
    static Map<String, List<Item>> group(List<Item> items, long nowMs) {
        List<Item> sorted = new ArrayList<>(items);
        java.util.Collections.sort(sorted, (a, b) -> Long.compare(b.updated, a.updated));
        Map<String, List<Item>> pinned = new LinkedHashMap<>(), projects = new LinkedHashMap<>(), recent = new LinkedHashMap<>();
        String[] order = {"Today", "Yesterday", "Previous 7 days", "Previous 30 days", "Older"};
        for (String o : order) recent.put(o, new ArrayList<Item>());
        for (Item it : sorted) {
            if (it.pinned) { put(pinned, "Pinned", it); continue; }
            String p = projectOf(it.title);
            if (p != null) { put(projects, "Project \u00B7 " + p, it); continue; }
            recent.get(ChatFlow.recencyGroup(it.updated, nowMs)).add(it);
        }
        Map<String, List<Item>> out = new LinkedHashMap<>();
        out.putAll(pinned);
        out.putAll(projects);
        for (Map.Entry<String, List<Item>> e : recent.entrySet()) if (!e.getValue().isEmpty()) out.put(e.getKey(), e.getValue());
        return out;
    }

    private static void put(Map<String, List<Item>> m, String k, Item it) {
        List<Item> l = m.get(k);
        if (l == null) { l = new ArrayList<>(); m.put(k, l); }
        l.add(it);
    }
}
