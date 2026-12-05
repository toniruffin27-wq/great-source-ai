package com.unfiltered.chat;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen usage: today's free requests vs the daily limit, gold progress bar, reset time. */
public class UsageWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "com.unfiltered.chat.action.USAGE_REFRESH";

    public static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, UsageWidget.class));
            if (ids != null && ids.length > 0) draw(c, m, ids);
        } catch (Exception ignored) {}
    }

    static void draw(Context c, AppWidgetManager m, int[] ids) {
        int used = Usage.used(c), limit = Usage.limit(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_usage);
            v.setTextViewText(R.id.u_count, used + " / " + limit);
            v.setProgressBar(R.id.u_bar, limit, Math.min(used, limit), false);
            v.setTextViewText(R.id.u_reset, "Resets " + Usage.resetLocal() + " (00:00 UTC) · " + Usage.updatedText(c));
            v.setOnClickPendingIntent(R.id.u_root, QuickWidget.open(c, Intent.ACTION_MAIN, 20));
            Intent r = new Intent(c, UsageWidget.class).setAction(ACTION_REFRESH);
            v.setOnClickPendingIntent(R.id.u_refresh, PendingIntent.getBroadcast(c, 21, r, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        draw(c, m, ids);
        refreshAsync(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (ACTION_REFRESH.equals(i.getAction())) refreshAsync(c);
    }

    private void refreshAsync(Context ctx) {
        final Context c = ctx.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                String key = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("apiKey", "");
                if (key.isEmpty()) key = BuildConfig.PRESET_API_KEY;
                Usage.refresh(c, key);
                updateAll(c);
            } finally { pr.finish(); }
        }).start();
    }
}
