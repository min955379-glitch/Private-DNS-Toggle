package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.content.SharedPreferences;

/** Saved app preferences: selected profile, theme, automation handoff. */
public final class Prefs {
    private Prefs() {}

    private static final String FILE = "dns";
    public static final String KEY_PROFILE = "profile";
    public static final String KEY_THEME = "theme"; // "dark" (default) | "light"
    public static final String KEY_PENDING = "pending"; // "on" | "off"
    public static final String KEY_PENDING_AT = "pending_at";
    public static final String KEY_ACTIVE_AT = "active_at";
    public static final String KEY_PENDING_HOST = "pending_host";
    public static final String KEY_DEBUG_LOG = "debug_log";
    public static final String KEY_DEBUG_DUMP = "debug_dump";

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int profile(Context c) {
        return DnsProfiles.clamp(get(c).getInt(KEY_PROFILE, DnsProfiles.DEFAULT_INDEX));
    }

    public static void setProfile(Context c, int index) {
        get(c).edit().putInt(KEY_PROFILE, DnsProfiles.clamp(index)).apply();
    }

    public static String host(Context c) { return DnsProfiles.host(profile(c)); }

    public static boolean isLightTheme(Context c) {
        return ThemePalette.isLight(get(c).getString(KEY_THEME, "dark"));
    }

    public static void setLightTheme(Context c, boolean light) {
        get(c).edit().putString(KEY_THEME, light ? "light" : "dark").apply();
    }

    public static String profileName(Context c) {
        return profileName(c, profile(c));
    }

    public static String profileName(Context c, int index) {
        String[] names = c.getResources().getStringArray(R.array.profile_names);
        int i = DnsProfiles.clamp(index);
        return i < names.length ? names[i] : DnsProfiles.id(i);
    }
}
