package com.unfiltered.chat;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** Foreground service so a long reply, download, or Talk can continue when Kate leaves the screen. The 0110 lock is not bypassed. */
public class MuiService extends Service {
    public static final String CHANNEL = EcoNotify.CHANNEL_STATUS;
    public static final int ID = 16;

    @Override public void onCreate() {
        super.onCreate();
        EcoNotify.ensureChannels(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notification.Builder b = EcoNotify.builder(this, CHANNEL, "Great Source AI is running",
                "MUI can keep a long reply or Talk going. Tap to return.", true);
        if (Build.VERSION.SDK_INT >= 34) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        startForeground(ID, b.build());
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
