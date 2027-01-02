package com.unfiltered.chat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** v1.0.16 real-time events from SEVZ / SourceBots (sender identity + cert pin verified in {@link EcosystemBus}). */
public class EcosystemEventReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !EcosystemEvents.ACTION_EVENT.equals(i.getAction())) return;
        String raw = i.getStringExtra(EcosystemEvents.EXTRA_EVENT);
        if (raw == null || raw.isEmpty()) raw = i.getStringExtra("envelope");
        if (raw == null || raw.isEmpty()) return;
        String sender = EcosystemBus.sentFrom(this);
        if (sender == null) {
            String named = EcosystemEvents.peekSender(raw);
            if (named != null && EcosystemBus.pinned(c, named)) sender = named;
        }
        EcosystemBus.get(c).onIncoming(raw, sender);
    }
}
