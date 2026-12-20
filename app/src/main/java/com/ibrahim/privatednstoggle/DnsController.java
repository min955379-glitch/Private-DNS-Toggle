package com.ibrahim.privatednstoggle;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;

/** Real Private DNS state (Settings.Global) and the direct
 *  WRITE_SECURE_SETTINGS path. Layer 1 of the toggle flow. */
public final class DnsController {
    private DnsController() {}

    public static final String ACTION_PRIVATE_DNS_SETTINGS =
            "android.settings.PRIVATE_DNS_SETTINGS";

    /** Read the real current state; never cached or assumed. */
    public static DnsState readState(Context c) {
        try {
            String mode = Settings.Global.getString(
                    c.getContentResolver(), DnsState.KEY_MODE);
            String specifier = Settings.Global.getString(
                    c.getContentResolver(), DnsState.KEY_SPECIFIER);
            return new DnsState(mode, specifier);
        } catch (Exception e) {
            return new DnsState(null, null);
        }
    }

    /** Human-readable real state for app + widget. */
    public static String statusText(Context c, DnsState s) {
        switch (s.mode) {
            case OFF: return c.getString(R.string.status_off);
            case AUTOMATIC: return c.getString(R.string.status_automatic);
            case HOSTNAME:
                return s.specifier.isEmpty()
                        ? c.getString(R.string.status_automatic)
                        : c.getString(R.string.status_on, s.specifier);
            default:
                return c.getString(R.string.status_unknown,
                        s.specifier.isEmpty() ? "?" : s.specifier);
        }
    }

    /** True when the user granted WRITE_SECURE_SETTINGS via ADB. */
    public static boolean hasDirectPermission(Context c) {
        return c.checkSelfPermission(
                android.Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Layer 1: set Private DNS directly and verify by reading it back.
     *  Returns true only when the verified real state matches the target. */
    public static boolean setDirect(Context c, boolean on, String host) {
        if (!hasDirectPermission(c)) return false;
        if (on && !DnsProfiles.isValidHostname(host)) return false;
        try {
            if (on) {
                // Specifier first, then mode, so the resolver never sees
                // hostname mode with a stale/empty provider.
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_SPECIFIER, host)) return false;
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_MODE, DnsState.VALUE_HOSTNAME)) return false;
            } else {
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_MODE, DnsState.VALUE_OFF)) return false;
            }
        } catch (SecurityException e) {
            return false;
        }
        return readState(c).verify(on, host);
    }

    public static boolean isAccessibilityOn(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    /** Real running state, not just the enabled-services setting. */
    public static boolean isAccessibilityRunning() {
        return DnsAccessibilityService.isConnected();
    }

    /** Open the official Private DNS settings screen; fall back to the
     *  Settings home screen, then the explicit Settings component. */
    public static boolean openPrivateDnsSettings(Context c) {
        String[] actions = {ACTION_PRIVATE_DNS_SETTINGS, Settings.ACTION_SETTINGS};
        for (String a : actions) {
            Intent i = new Intent(a);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            if (i.resolveActivity(c.getPackageManager()) != null) {
                try { c.startActivity(i); return true; }
                catch (Exception ignored) {}
            }
        }
        try {
            Intent j = new Intent();
            j.setComponent(new ComponentName(
                    "com.android.settings", "com.android.settings.Settings"));
            j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            c.startActivity(j);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void openAccessibilitySettings(Context c) {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Exception ignored) {}
    }
}
