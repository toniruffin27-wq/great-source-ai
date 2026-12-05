package com.unfiltered.chat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Optional restart after reboot. Off by default (settings: startOnBoot). */
public class MuiBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        boolean on = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("startOnBoot", false);
        if (!on) return;
        Intent s = new Intent(c, MuiService.class);
        if (android.os.Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
        else c.startService(s);
    }
}
