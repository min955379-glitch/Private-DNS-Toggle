package com.ibrahim.privatednstoggle;

/** Pure-Java DNS profile catalogue (no Android dependencies, unit-testable).
 *  Display names live in strings.xml (R.array.profile_names) in the same
 *  order; hosts are the single source of truth here. */
public final class DnsProfiles {
    private DnsProfiles() {}

    public static final String[] IDS = {
        "ad_blocking", "family", "fast_web", "all_tracking", "security"
    };
    public static final String[] HOSTS = {
        "dns.adguard-dns.com",       // Ad Blocking (default)
        "family.dns.mullvad.net",    // Family / Adult Blocking
        "one.one.one.one",           // Fast Web Loading
        "all.dns.mullvad.net",       // All Tracking Blocking
        "dns.quad9.net"              // Security / Malware Blocking
    };
    public static final int DEFAULT_INDEX = 0;

    public static int count() { return HOSTS.length; }

    /** Clamp any stored index into range; corrupt values fall back to default. */
    public static int clamp(int index) {
        return (index < 0 || index >= HOSTS.length) ? DEFAULT_INDEX : index;
    }

    public static String host(int index) { return HOSTS[clamp(index)]; }
    public static String id(int index) { return IDS[clamp(index)]; }

    public static int indexOfHost(String host) {
        if (host == null) return -1;
        String h = host.trim();
        for (int i = 0; i < HOSTS.length; i++) {
            if (HOSTS[i].equalsIgnoreCase(h)) return i;
        }
        return -1;
    }

    /** Basic hostname sanity check for a Private DNS specifier. */
    public static boolean isValidHostname(String host) {
        if (host == null) return false;
        String h = host.trim();
        if (h.length() < 3 || h.length() > 253) return false;
        if (h.startsWith(".") || h.endsWith(".") || h.contains("..")) return false;
        if (h.contains(" ") || h.contains("/") || h.contains(":")
                || h.contains("_") || h.contains("@")) return false;
        if (!h.contains(".")) return false;
        for (int i = 0; i < h.length(); i++) {
            char c = h.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '.';
            if (!ok) return false;
        }
        String[] labels = h.split("\\.");
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) return false;
            if (label.startsWith("-") || label.endsWith("-")) return false;
        }
        return true;
    }
}
