package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.content.SharedPreferences;

/** Saved app preferences: selected profile, custom DNS, theme, automation handoff,
 *  and self-update state (incl. auto-update toggle). Debug logs live in a
 *  separate file so large screen dumps never slow down normal preference reads. */
public final class Prefs {
    private Prefs() {}

    private static final String FILE = "dns";
    private static final String DEBUG_FILE = "dns_debug";

    public static final String KEY_PROFILE = "profile"; // legacy catalogue
    public static final String KEY_PROFILE_V2 = "profile_v2";
    public static final String KEY_CUSTOM_HOST = "custom_host";
    public static final String KEY_LAYER_MODE = "layer_mode";
    public static final String KEY_THEME = "theme"; // "dark" (default) | "light"
    public static final String KEY_PENDING = "pending"; // "on" | "auto" | "off"
    public static final String KEY_PENDING_AT = "pending_at";
    public static final String KEY_ACTIVE_AT = "active_at";
    public static final String KEY_PENDING_HOST = "pending_host";
    public static final String KEY_DEBUG_LOG = "debug_log";
    public static final String KEY_DEBUG_DUMP = "debug_dump";

    public static final String KEY_AUTO_UPDATE = "auto_update";
    public static final String KEY_LAST_CHECK_AT = "last_update_check_at";
    public static final String KEY_PENDING_INSTALL_NAME = "pending_install_name";
    public static final String KEY_PENDING_INSTALL_SHA = "pending_install_sha";
    public static final String KEY_PENDING_INSTALL_CODE = "pending_install_code";
    public static final String KEY_PENDING_USER_CONFIRM = "pending_user_confirm";
    public static final String KEY_LAST_VERSION_CODE = "last_version_code";
    public static final String KEY_JUST_UPDATED_NAME = "just_updated_name";
    public static final String KEY_UPDATE_ERROR = "update_error";

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static SharedPreferences debug(Context c) {
        return c.getSharedPreferences(DEBUG_FILE, Context.MODE_PRIVATE);
    }

    public static int profile(Context c) {
        SharedPreferences p = get(c);
        if (p.contains(KEY_PROFILE_V2)) {
            return DnsProfiles.clamp(p.getInt(KEY_PROFILE_V2, DnsProfiles.DEFAULT_INDEX));
        }
        return DnsProfiles.fromLegacyIndex(p.getInt(KEY_PROFILE, DnsProfiles.DEFAULT_INDEX));
    }

    public static void setProfile(Context c, int index) {
        get(c).edit().putInt(KEY_PROFILE_V2, DnsProfiles.clamp(index)).apply();
    }

    public static String customHost(Context c) {
        return get(c).getString(KEY_CUSTOM_HOST, "");
    }

    public static void setCustomHost(Context c, String host) {
        String clean = DnsProfiles.normalizeHostname(host);
        get(c).edit()
                .putString(KEY_CUSTOM_HOST, clean)
                .putInt(KEY_PROFILE, DnsProfiles.CUSTOM_INDEX)
                .apply();
    }

    public static String host(Context c) {
        return DnsProfiles.host(profile(c));
    }

    public static LayerMode layerMode(Context c) {
        return LayerMode.fromIndex(get(c).getInt(KEY_LAYER_MODE, 0));
    }

    public static void setLayerMode(Context c, LayerMode mode) {
        get(c).edit().putInt(KEY_LAYER_MODE, mode.index()).apply();
    }

    public static boolean isLightTheme(Context c) {
        return ThemePalette.isLight(get(c).getString(KEY_THEME, "dark"));
    }

    public static void setLightTheme(Context c, boolean light) {
        get(c).edit().putString(KEY_THEME, light ? "light" : "dark").apply();
    }

    /** Auto-update defaults to ON so every new release downloads and installs automatically. */
    public static boolean autoUpdateEnabled(Context c) {
        return get(c).getBoolean(KEY_AUTO_UPDATE, true);
    }

    public static void setAutoUpdateEnabled(Context c, boolean enabled) {
        get(c).edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply();
    }

    public static String profileName(Context c) {
        return profileName(c, profile(c));
    }

    public static String profileName(Context c, int index) {
        if (index == DnsProfiles.CUSTOM_INDEX) {
            return c.getString(R.string.custom_dns_name);
        }
        String[] names = c.getResources().getStringArray(R.array.profile_names);
        int i = DnsProfiles.clamp(index);
        return i < names.length ? names[i] : DnsProfiles.id(i);
    }

    public static DnsState.Target parsePendingTarget(String pending) {
        if ("on".equals(pending)) return DnsState.Target.ON;
        if ("auto".equals(pending)) return DnsState.Target.AUTOMATIC;
        if ("off".equals(pending)) return DnsState.Target.OFF;
        return null;
    }

    public static String targetToString(DnsState.Target t) {
        if (t == DnsState.Target.ON) return "on";
        if (t == DnsState.Target.AUTOMATIC) return "auto";
        return "off";
    }
}
