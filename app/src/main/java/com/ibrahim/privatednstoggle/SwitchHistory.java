package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.content.SharedPreferences;

/** Local per-method last attempted switch; never changes routing. */
final class SwitchHistory {
    private SwitchHistory() { }
    private static String prefix(LayerMode mode) { return mode == LayerMode.DIRECT ? "direct_" : "accessibility_"; }
    static void record(Context c, LayerMode mode, boolean success, String reason) {
        String key = prefix(mode);
        c.getSharedPreferences("switch_history", Context.MODE_PRIVATE).edit()
                .putBoolean(key + "success", success).putLong(key + "time", System.currentTimeMillis())
                .putString(key + "reason", reason == null ? "" : reason).apply();
    }
    static long time(Context c, LayerMode mode) { return prefs(c).getLong(prefix(mode) + "time", 0); }
    static boolean success(Context c, LayerMode mode) { return prefs(c).getBoolean(prefix(mode) + "success", false); }
    static String reason(Context c, LayerMode mode) { return prefs(c).getString(prefix(mode) + "reason", ""); }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("switch_history", Context.MODE_PRIVATE); }
}
