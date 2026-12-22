package com.ibrahim.privatednstoggle;

import android.content.Context;

final class LatencyUi {
    private LatencyUi() { }
    static String label(Context c, long ms) {
        if (ms == LatencyStore.PENDING) return c.getString(R.string.latency_pending);
        if (ms < 0) return c.getString(R.string.latency_no_reply);
        return c.getString(R.string.latency_ms, ms);
    }
    static int color(Context c, long ms) {
        boolean light = Prefs.isLightTheme(c);
        switch (LatencyBand.of(ms)) {
            case GREEN: return c.getColor(light ? R.color.light_ok : R.color.dark_ok);
            case YELLOW: return c.getColor(light ? R.color.light_latency_yellow : R.color.dark_latency_yellow);
            case RED: return c.getColor(light ? R.color.light_err : R.color.dark_err);
            default: return c.getColor(light ? R.color.light_secondary : R.color.dark_secondary);
        }
    }
}
