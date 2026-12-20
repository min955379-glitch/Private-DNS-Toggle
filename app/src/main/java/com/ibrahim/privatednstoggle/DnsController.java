package com.ibrahim.privatednstoggle;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.UserManager;
import android.provider.Settings;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Real Private DNS state (Settings.Global), Layer 1 direct WRITE_SECURE_SETTINGS
 *  writes, environment checks (Android version, VPN, work-profile lock), DNS
 *  diagnostics, and brand-aware Settings navigation. */
public final class DnsController {
    private DnsController() {}

    public static final String ACTION_PRIVATE_DNS_SETTINGS =
            "android.settings.PRIVATE_DNS_SETTINGS";
    private static final String DISALLOW_CONFIG_PRIVATE_DNS =
            "no_config_private_dns";

    /** Private DNS exists from Android 9 (API 28) onwards. */
    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P;
    }

    /** Read the real current state; never cached or assumed. */
    public static DnsState readState(Context c) {
        if (!isSupported()) return new DnsState(null, null);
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

    public static String statusText(Context c, DnsState s) {
        if (!isSupported()) return c.getString(R.string.status_unsupported);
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

    public static boolean hasDirectPermission(Context c) {
        return c.checkSelfPermission(
                android.Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Layer 1: write Private DNS directly and verify by reading it back. */
    public static boolean setDirect(Context c, DnsState.Target target, String host) {
        if (!isSupported() || !hasDirectPermission(c)) return false;
        String cleanHost = DnsProfiles.normalizeHostname(host);
        if (target == DnsState.Target.ON && !DnsProfiles.isValidHostname(cleanHost)) {
            return false;
        }
        try {
            if (target == DnsState.Target.ON) {
                // Specifier first, then mode, so Android never sees hostname mode empty.
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_SPECIFIER, cleanHost)) return false;
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_MODE, DnsState.VALUE_HOSTNAME)) return false;
            } else if (target == DnsState.Target.AUTOMATIC) {
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_MODE, DnsState.VALUE_AUTOMATIC)) return false;
            } else {
                if (!Settings.Global.putString(c.getContentResolver(),
                        DnsState.KEY_MODE, DnsState.VALUE_OFF)) return false;
            }
        } catch (SecurityException e) {
            return false;
        }
        return readState(c).verify(target, cleanHost);
    }

    public static boolean setDirect(Context c, boolean on, String host) {
        return setDirect(c, on ? DnsState.Target.ON : DnsState.Target.OFF, host);
    }

    /** Exact package match against ENABLED_ACCESSIBILITY_SERVICES (colon-separated). */
    public static boolean isAccessibilityOn(Context c) {
        try {
            String raw = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (raw == null || raw.isEmpty()) return false;
            String prefix = c.getPackageName() + "/";
            for (String entry : raw.split(":")) {
                if (entry.trim().startsWith(prefix)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isAccessibilityRunning() {
        return DnsAccessibilityService.isConnected();
    }

    public static boolean hasActiveVpn(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isNetworkConnected(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return false;
        }
    }

    /** True if a work profile / MDM / IT policy locks Private DNS. */
    public static boolean isPrivateDnsDisallowed(Context c) {
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            if (um == null) return false;
            return um.hasUserRestriction(DISALLOW_CONFIG_PRIVATE_DNS);
        } catch (Exception e) {
            return false;
        }
    }

    public static final class DnsTestResult {
        public final boolean connected;
        public final boolean activePrivateDns;
        public final String activeServer;
        public final boolean dnsResolved;
        public final boolean port853Reachable;
        public final long resolveMs;
        public final boolean vpnActive;

        public DnsTestResult(boolean connected, boolean activePrivateDns,
                             String activeServer, boolean dnsResolved,
                             boolean port853Reachable, long resolveMs,
                             boolean vpnActive) {
            this.connected = connected;
            this.activePrivateDns = activePrivateDns;
            this.activeServer = activeServer;
            this.dnsResolved = dnsResolved;
            this.port853Reachable = port853Reachable;
            this.resolveMs = resolveMs;
            this.vpnActive = vpnActive;
        }
    }

    /** Run real network diagnostics on a background thread. */
    public static DnsTestResult runDnsTest(Context c, String targetHost) {
        boolean connected = isNetworkConnected(c);
        boolean vpn = hasActiveVpn(c);
        boolean activePrivate = false;
        String activeServer = "";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                ConnectivityManager cm = (ConnectivityManager)
                        c.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (cm != null && cm.getActiveNetwork() != null) {
                    LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
                    if (lp != null) {
                        activePrivate = lp.isPrivateDnsActive();
                        String name = lp.getPrivateDnsServerName();
                        activeServer = name == null ? "" : name;
                    }
                }
            } catch (Exception ignored) {}
        }
        boolean resolved = false;
        long ms = 0;
        if (connected) {
            long start = System.currentTimeMillis();
            try {
                InetAddress addr = InetAddress.getByName("example.com");
                resolved = addr != null && addr.getHostAddress() != null;
                ms = System.currentTimeMillis() - start;
            } catch (Exception ignored) {
                ms = System.currentTimeMillis() - start;
            }
        }
        boolean port853 = false;
        String clean = DnsProfiles.normalizeHostname(targetHost);
        if (connected && DnsProfiles.isValidHostname(clean)) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(clean, 853), 3000);
                port853 = true;
            } catch (Exception ignored) {}
        }
        return new DnsTestResult(connected, activePrivate, activeServer,
                resolved, port853, ms, vpn);
    }

    /** Open the closest available Settings screen using the brand's intent list
     *  (PRIVATE_DNS_SETTINGS -> WIRELESS_SETTINGS -> SETTINGS -> explicit component). */
    public static boolean openPrivateDnsSettings(Context c) {
        PhoneBrandMap.BrandProfile brand = PhoneBrandStore.currentBrand(c);
        PackageManager pm = c.getPackageManager();
        for (String action : brand.intents) {
            if (tryStartAction(c, pm, action)) return true;
        }
        if (tryStartAction(c, pm, Settings.ACTION_WIRELESS_SETTINGS)) return true;
        if (tryStartAction(c, pm, Settings.ACTION_SETTINGS)) return true;
        try {
            Intent j = new Intent();
            j.setComponent(new ComponentName(
                    "com.android.settings", "com.android.settings.Settings"));
            j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            c.startActivity(j);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean tryStartAction(Context c, PackageManager pm, String action) {
        if (action == null || action.trim().isEmpty()) return false;
        Intent i = new Intent(action);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (i.resolveActivity(pm) != null) {
            try {
                c.startActivity(i);
                return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    public static void openAccessibilitySettings(Context c) {
        startSimple(c, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    public static void openAppInfoSettings(Context c) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + c.getPackageName()));
        startSimple(c, i);
    }

    public static void openBatterySettings(Context c) {
        Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        if (i.resolveActivity(c.getPackageManager()) != null) {
            startSimple(c, i);
        } else {
            openAppInfoSettings(c);
        }
    }

    public static void openDeveloperSettings(Context c) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        if (i.resolveActivity(c.getPackageManager()) != null) {
            startSimple(c, i);
        } else {
            startSimple(c, new Intent(Settings.ACTION_SETTINGS));
        }
    }

    public static void openUrl(Context c, String url) {
        if (!UpdateLogic.isHttpsUrl(url)) return;
        startSimple(c, new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    private static void startSimple(Context c, Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Exception ignored) {}
    }
}
