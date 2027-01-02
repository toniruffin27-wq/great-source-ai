package com.unfiltered.chat;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** One notification helper for Great Source AI: three shared channels, no secrets in text. */
public final class EcoNotify {
    private EcoNotify() {}

    public static final String CHANNEL_STATUS = "source_status";
    public static final String CHANNEL_ISSUES = "ecosystem_issues";
    public static final String CHANNEL_PLAYBACK = "playback";
    public static final int STATUS_ID = 4100;
    public static final int ISSUE_ID = 4200;
    public static final int PLAYBACK_ID = 4300;

    private static final String PREFS = "eco_notify";
    private static final String ASKED = "notification_permission_asked";

    public static boolean validChannel(String channel) {
        return CHANNEL_STATUS.equals(channel) || CHANNEL_ISSUES.equals(channel) || CHANNEL_PLAYBACK.equals(channel);
    }

    public static int importanceFor(String channel) {
        if (CHANNEL_ISSUES.equals(channel)) return NotificationManager.IMPORTANCE_HIGH;
        if (CHANNEL_PLAYBACK.equals(channel)) return NotificationManager.IMPORTANCE_LOW;
        return NotificationManager.IMPORTANCE_DEFAULT;
    }

    public static String channelTitle(String channel) {
        if (CHANNEL_ISSUES.equals(channel)) return "Source ecosystem issues";
        if (CHANNEL_PLAYBACK.equals(channel)) return "Playback";
        return "Source status";
    }

    public static void ensureChannels(Context context) {
        if (context == null || Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) context.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        for (String id : new String[]{CHANNEL_STATUS, CHANNEL_ISSUES, CHANNEL_PLAYBACK}) {
            if (nm.getNotificationChannel(id) != null) continue;
            NotificationChannel ch = new NotificationChannel(id, channelTitle(id), importanceFor(id));
            if (CHANNEL_ISSUES.equals(id)) {
                ch.setDescription("Warnings, errors and new triaged issues from the Source ecosystem.");
            } else if (CHANNEL_PLAYBACK.equals(id)) {
                ch.setDescription("Ongoing media notifications only.");
            } else {
                ch.setDescription("Long replies, image and video results, handoffs and task status.");
            }
            nm.createNotificationChannel(ch);
        }
    }

    public static boolean canNotify(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) context.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    /** True once on Android 13+ when the permission has not been asked yet. */
    public static boolean shouldAskPermission(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 33) return false;
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false;
        return !activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ASKED, false);
    }

    public static void markPermissionAsked(Context context) {
        if (context == null) return;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ASKED, true).apply();
    }

    public static void status(Context context, int id, String title, String text) {
        post(context, CHANNEL_STATUS, id, title, text, false, false);
    }

    public static void issue(Context context, int id, String title, String text) {
        post(context, CHANNEL_ISSUES, id, title, text, false, true);
    }

    public static void playback(Context context, int id, String title, String text, boolean ongoing) {
        post(context, CHANNEL_PLAYBACK, id, title, text, ongoing, false);
    }

    public static Notification.Builder builder(Context context, String channel, String title, String text, boolean ongoing) {
        ensureChannels(context);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, validChannel(channel) ? channel : CHANNEL_STATUS)
                : new Notification.Builder(context);
        b.setContentTitle(title == null ? "" : title)
                .setContentText(text == null ? "" : text)
                .setSmallIcon(R.drawable.ic_launcher)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing);
        boolean issue = CHANNEL_ISSUES.equals(channel);
        Intent open = null;
        if (issue) {
            try { open = context.getPackageManager().getLaunchIntentForPackage("com.source.hub"); } catch (Exception ignored) {}
            if (open != null) open.putExtra("openPage", 13);
        }
        if (open == null) open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(context, issue ? 1 : 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        b.setContentIntent(pi);
        return b;
    }

    private static void post(Context context, String channel, int id, String title, String text, boolean ongoing, boolean high) {
        if (context == null || !canNotify(context)) return;
        try {
            NotificationManager nm = (NotificationManager) context.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification.Builder b = builder(context, channel, title, text, ongoing);
            if (Build.VERSION.SDK_INT < 26) {
                b.setPriority(high ? Notification.PRIORITY_HIGH : Notification.PRIORITY_DEFAULT);
            }
            nm.notify(id, b.build());
        } catch (Exception ignored) {}
    }
}
