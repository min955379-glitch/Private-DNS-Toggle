package com.ibrahim.privatednstoggle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Handles home-screen widget ON/OFF button taps directly via broadcast
 *  so the app UI (MainActivity / ToggleActivity) never opens. */
public class WidgetToggleReceiver extends BroadcastReceiver {
    public static final String EXTRA_TARGET = "target";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        DnsState.Target target = Prefs.parsePendingTarget(
                intent.getStringExtra(EXTRA_TARGET));
        if (target == null) return;
        DnsAction.start(context, target);
        LatencyStore.request(context, true);
        DnsWidget.updateAll(context);
    }
}
