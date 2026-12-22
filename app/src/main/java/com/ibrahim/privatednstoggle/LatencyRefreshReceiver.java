package com.ibrahim.privatednstoggle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Refresh widgets without launching the app or polling. */
public class LatencyRefreshReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        LatencyStore.request(c, true);
        DnsWidget.updateAll(c);
    }
}
