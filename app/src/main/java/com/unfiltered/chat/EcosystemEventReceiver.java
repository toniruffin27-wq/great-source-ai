package com.unfiltered.chat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** v1.0.16 real-time events from SEVZ / SourceBots (sender identity + cert pin verified in {@link EcosystemBus}). */
public class EcosystemEventReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !EcosystemEvents.ACTION_EVENT.equals(i.getAction())) return;
        String sender = EcosystemBus.sentFrom(this);
        EcosystemBus.get(c).onIncoming(i.getStringExtra(EcosystemEvents.EXTRA_EVENT), sender);
    }
}
