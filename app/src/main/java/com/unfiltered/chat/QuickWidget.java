package com.unfiltered.chat;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen quick launch: logo, "Ask the Great Source", mic and new-chat buttons. */
public class QuickWidget extends AppWidgetProvider {
    static PendingIntent open(Context c, String action, int req) {
        Intent i = new Intent(c, MainActivity.class);
        if (action != null) i.setAction(action);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_quick);
            v.setOnClickPendingIntent(R.id.w_root, open(c, Intent.ACTION_MAIN, 10));
            v.setOnClickPendingIntent(R.id.w_ask, open(c, Intent.ACTION_MAIN, 10));
            v.setOnClickPendingIntent(R.id.w_logo, open(c, Intent.ACTION_MAIN, 10));
            v.setOnClickPendingIntent(R.id.w_mic, open(c, MainActivity.ACTION_MIC, 11));
            v.setOnClickPendingIntent(R.id.w_new, open(c, MainActivity.ACTION_NEW_CHAT, 12));
            m.updateAppWidget(id, v);
        }
    }
}
