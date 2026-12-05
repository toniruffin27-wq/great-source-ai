package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Free-model daily request usage: a local count (reset 00:00 UTC) plus OpenRouter's own numbers from GET /api/v1/key. */
public final class Usage {
    private Usage() {}
    public static final int DEFAULT_LIMIT = 50;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("usage", Context.MODE_PRIVATE); }

    static String utcDay() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date());
    }

    /** Local count of free-model requests made by this app today (UTC). */
    public static int localCount(Context c) {
        SharedPreferences p = prefs(c);
        return utcDay().equals(p.getString("day", "")) ? p.getInt("count", 0) : 0;
    }

    public static void countRequest(Context c, String model) {
        if (model == null || !model.endsWith(":free")) return;
        SharedPreferences p = prefs(c);
        String day = utcDay();
        int n = day.equals(p.getString("day", "")) ? p.getInt("count", 0) : 0;
        p.edit().putString("day", day).putInt("count", n + 1).apply();
    }

    /** Next 00:00 UTC as local wall-clock time, e.g. "7:00 PM". */
    public static String resetLocal() {
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.add(Calendar.DAY_OF_MONTH, 1);
        u.set(Calendar.HOUR_OF_DAY, 0); u.set(Calendar.MINUTE, 0); u.set(Calendar.SECOND, 0); u.set(Calendar.MILLISECOND, 0);
        return new SimpleDateFormat("h:mm a", Locale.US).format(u.getTime());
    }

    /** Fetch remote usage + credits (free GET calls). Stores results in prefs. Returns true on success. */
    public static boolean refresh(Context c, String key) {
        if (key == null || key.isEmpty()) return false;
        SharedPreferences.Editor ed = prefs(c).edit();
        boolean ok = false;
        try {
            JSONObject d = Net.json("GET", "https://openrouter.ai/api/v1/key", key, null).optJSONObject("data");
            if (d != null) {
                JSONObject f = d.optJSONObject("free_model_daily_requests");
                if (f != null) {
                    ed.putInt("rUsed", f.optInt("used", -1)).putInt("rLimit", f.optInt("limit", DEFAULT_LIMIT))
                            .putInt("rRemaining", f.optInt("remaining", -1));
                }
                ed.putBoolean("freeTier", d.optBoolean("is_free_tier", true));
                ok = true;
            }
        } catch (Exception ignored) {}
        try {
            JSONObject d = Net.json("GET", "https://openrouter.ai/api/v1/credits", key, null).optJSONObject("data");
            if (d != null) {
                double rem = d.optDouble("total_credits", 0) - d.optDouble("total_usage", 0);
                ed.putFloat("credits", (float) rem);
            }
        } catch (Exception ignored) {}
        if (ok) ed.putLong("rTime", System.currentTimeMillis()).putString("rDay", utcDay());
        ed.apply();
        return ok;
    }

    /** Used today: OpenRouter's figure when fetched today, else the local count. */
    public static int used(Context c) {
        SharedPreferences p = prefs(c);
        int local = localCount(c);
        if (utcDay().equals(p.getString("rDay", "")) && p.getInt("rUsed", -1) >= 0) return Math.max(p.getInt("rUsed", 0), 0);
        return local;
    }

    public static int limit(Context c) { return Math.max(1, prefs(c).getInt("rLimit", DEFAULT_LIMIT)); }

    public static String creditsText(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("credits")) return "Credits: –";
        return String.format(Locale.US, "Credits: $%.2f", p.getFloat("credits", 0));
    }

    public static String updatedText(Context c) {
        long t = prefs(c).getLong("rTime", 0);
        return t == 0 ? "not synced yet" : "synced " + new SimpleDateFormat("h:mm a", Locale.US).format(new Date(t));
    }
}
