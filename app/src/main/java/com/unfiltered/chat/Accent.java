package com.unfiltered.chat;

import android.graphics.Color;

/**
 * Per-chat / per-persona accent colors. The sidebar avatar and Kate's user bubbles in that chat
 * use this color. Assistant bubbles stay the theme's dark gray (or light gray).
 */
public final class Accent {
    private Accent() {}

    public static final class Swatch {
        public final String id, label;
        public final int color;
        Swatch(String id, String label, int color) { this.id = id; this.label = label; this.color = color; }
    }

    /** Screenshot orange first, then a short readable palette. */
    public static final Swatch[] ALL = {
            new Swatch("ember", "Ember", Color.parseColor("#C75A0E")),
            new Swatch("gold", "Gold", Color.parseColor("#C9A227")),
            new Swatch("teal", "Teal", Color.parseColor("#0E7C7B")),
            new Swatch("plum", "Plum", Color.parseColor("#6B3FA0")),
            new Swatch("rust", "Rust", Color.parseColor("#A33B20")),
            new Swatch("steel", "Steel", Color.parseColor("#3D5A80")),
            new Swatch("forest", "Forest", Color.parseColor("#2D6A4F")),
            new Swatch("rose", "Rose", Color.parseColor("#9B3D5A")),
    };

    public static final String DEFAULT = "ember";

    public static Swatch get(String id) {
        if (id == null) id = DEFAULT;
        for (Swatch s : ALL) if (s.id.equalsIgnoreCase(id) || s.label.equalsIgnoreCase(id)) return s;
        if (id.startsWith("#") && id.length() == 7) {
            try { return new Swatch("custom", "Custom", Color.parseColor(id)); } catch (Exception ignored) {}
        }
        return ALL[0];
    }

    public static String ofChat(ChatStore.Chat c) {
        if (c == null) return DEFAULT;
        String a = c.accent;
        return a == null || a.isEmpty() ? DEFAULT : a;
    }

    /** White text on mid/dark accents; near-black on lighter ones. */
    public static int textOn(int bg) {
        double r = Color.red(bg) / 255.0, g = Color.green(bg) / 255.0, b = Color.blue(bg) / 255.0;
        double L = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        return L > 0.55 ? Color.parseColor("#1A1208") : Color.WHITE;
    }

    public static int stroke(int bg) {
        int r = Math.max(0, (int) (Color.red(bg) * 0.72));
        int g = Math.max(0, (int) (Color.green(bg) * 0.72));
        int b = Math.max(0, (int) (Color.blue(bg) * 0.72));
        return Color.rgb(r, g, b);
    }
}
