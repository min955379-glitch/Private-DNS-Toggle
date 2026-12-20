package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Local-only last-run log for the Copy debug report button. Never uploaded.
 *  Stored in a dedicated SharedPreferences file (dns_debug). */
public final class DebugLog {
    private DebugLog() {}

    public static synchronized void start(Context c, String what) {
        Prefs.debug(c).edit()
                .putString(Prefs.KEY_DEBUG_LOG, "")
                .putString(Prefs.KEY_DEBUG_DUMP, "")
                .apply();
        add(c, "start " + what);
    }

    public static synchronized void add(Context c, String msg) {
        String old = Prefs.debug(c).getString(Prefs.KEY_DEBUG_LOG, "");
        String t = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
        String next = old + t + " " + msg + "\n";
        if (next.length() > 12000) next = next.substring(next.length() - 12000);
        Prefs.debug(c).edit().putString(Prefs.KEY_DEBUG_LOG, next).apply();
    }

    public static void dump(Context c, String dump) {
        if (dump == null) return;
        if (dump.length() > 20000) dump = dump.substring(0, 20000);
        Prefs.debug(c).edit().putString(Prefs.KEY_DEBUG_DUMP, dump).apply();
    }

    public static String report(Context c) {
        PhoneBrandMap.BrandProfile brand = PhoneBrandStore.currentBrand(c);
        return "Private DNS Toggle debug report\n"
                + "Version: " + versionName(c) + "\n"
                + "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                + " (Android " + Build.VERSION.RELEASE + ", SDK " + Build.VERSION.SDK_INT + ")\n"
                + "Brand profile: " + brand.id + " (" + brand.skin + ")\n"
                + "Expected path: " + brand.pathText() + "\n"
                + "Locale: " + Locale.getDefault().toLanguageTag() + "\n"
                + "Real state: " + DnsController.statusText(c, DnsController.readState(c)) + "\n"
                + "Direct permission: " + DnsController.hasDirectPermission(c) + "\n"
                + "VPN active: " + DnsController.hasActiveVpn(c) + "\n"
                + "Admin locked: " + DnsController.isPrivateDnsDisallowed(c) + "\n"
                + "Accessibility setting on: " + DnsController.isAccessibilityOn(c) + "\n"
                + "Accessibility running: " + DnsAccessibilityService.isConnected() + "\n"
                + "\nLast run log:\n"
                + Prefs.debug(c).getString(Prefs.KEY_DEBUG_LOG, "(empty)")
                + "\nLast Settings screen structure:\n"
                + Prefs.debug(c).getString(Prefs.KEY_DEBUG_DUMP, "(empty)");
    }

    @SuppressWarnings("deprecation")
    private static String versionName(Context c) {
        try {
            PackageInfo info = Build.VERSION.SDK_INT >= 33
                    ? c.getPackageManager().getPackageInfo(
                            c.getPackageName(),
                            android.content.pm.PackageManager.PackageInfoFlags.of(0))
                    : c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return info.versionName == null ? "?" : info.versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    /** Pure helper: hint text is never treated as a typed hostname value. */
    public static boolean hostTextMatches(String text, String hint, String host) {
        if (text == null || host == null) return false;
        String t = text.trim();
        if (t.isEmpty()) return false;
        if (hint != null && t.equalsIgnoreCase(hint.trim())
                && !t.equalsIgnoreCase(host.trim())) return false;
        return t.equalsIgnoreCase(host.trim());
    }
}
