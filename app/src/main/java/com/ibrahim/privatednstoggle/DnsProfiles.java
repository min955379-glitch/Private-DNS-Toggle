package com.ibrahim.privatednstoggle;

import java.util.Locale;

/** Pure-Java DNS profile catalogue (no Android dependencies, unit-testable).
 *  Short curated list (5 profiles); Ad Blocking (dns.adguard-dns.com) is the
 *  default (index 0). Names only are displayed in the app dropdown while
 *  hostnames remain hidden in the background. */
public final class DnsProfiles {
    private DnsProfiles() {}

    public static final int CUSTOM_INDEX = -1;
    public static final int DEFAULT_INDEX = 0;

    public static final String[] IDS = {
        "ad_blocking",
        "family_adult_blocking",
        "fast_web_loading",
        "all_tracking_blocking",
        "security_malware_blocking"
    };

    public static final String[] HOSTS = {
        "dns.adguard-dns.com",            // 0: Ad Blocking (default)
        "family.adguard-dns.com",         // 1: Family / Adult Blocking
        "one.one.one.one",                // 2: Fast Web Loading
        "p2.freedns.controld.com",        // 3: Ads & Tracking Blocking
        "dns.quad9.net"                   // 4: Security / Malware Blocking
    };

    public static final String[] TEST_URLS = {
        "https://adguard-dns.io/en/support/make_sure.html",
        "https://adguard-dns.io/en/support/make_sure.html",
        "https://1.1.1.1/help",
        "https://controld.com/",
        "https://quad9.net/"
    };

    public enum HostError {
        NONE, EMPTY, SCHEME, PATH_OR_PORT, SPACES, IP_ADDRESS,
        NO_DOT, TOO_LONG, BAD_CHARS, BAD_LABEL, NUMERIC_TLD
    }

    public static int count() { return HOSTS.length; }

    /** Clamp built-in profile index; corrupt values fall back to default. */
    public static int clamp(int index) {
        return (index < 0 || index >= HOSTS.length) ? DEFAULT_INDEX : index;
    }

    /** Map the pre-6.0.5 catalogue by hostname, never by the new positions. */
    public static int fromLegacyIndex(int index) {
        switch (index) {
            case 1: return 1; // AdGuard Family
            case 3: return 2; // Cloudflare
            case 7: return 4; // Quad9
            case 9: return 3; // Control D
            default: return DEFAULT_INDEX; // removed or custom profile
        }
    }

    public static boolean isCustomIndex(int index) { return index == CUSTOM_INDEX; }

    public static String host(int index) { return HOSTS[clamp(index)]; }

    public static String id(int index) {
        return index == CUSTOM_INDEX ? "custom" : IDS[clamp(index)];
    }

    public static String testUrlForHost(String hostname) {
        int idx = indexOfHost(hostname);
        if (idx >= 0 && idx < TEST_URLS.length) return TEST_URLS[idx];
        if (hostname != null && hostname.toLowerCase(Locale.ROOT).endsWith("adguard-dns.com")) {
            return "https://adguard-dns.io/en/support/make_sure.html";
        }
        return "https://1.1.1.1/help";
    }

    public static int indexOfHost(String host) {
        if (host == null) return -1;
        String h = normalizeHostname(host);
        for (int i = 0; i < HOSTS.length; i++) {
            if (HOSTS[i].equalsIgnoreCase(h)) return i;
        }
        return -1;
    }

    /** Trim and lowercase user-supplied hostname without stripping syntax errors
     *  so validation can explain schemes/paths/ports clearly. */
    public static String normalizeHostname(String host) {
        return host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
    }

    /** Strict Android Private DNS hostname validation: rejects IPv4/IPv6 literals,
     *  numeric-only TLDs, schemes (https://, tls://), ports, paths, spaces, and
     *  invalid DNS labels. */
    public static HostError validateHostname(String host) {
        if (host == null) return HostError.EMPTY;
        String h = host.trim();
        if (h.isEmpty()) return HostError.EMPTY;
        String lower = h.toLowerCase(Locale.ROOT);
        if (lower.contains("://")) return HostError.SCHEME;
        if (h.contains(" ") || h.contains("\t") || h.contains("\n") || h.contains("\r")) {
            return HostError.SPACES;
        }
        if (h.contains("/") || h.contains("?") || h.contains("#") || h.contains("@")) {
            return HostError.PATH_OR_PORT;
        }
        if (h.contains(":")) {
            // Could be IPv6 literal or host:port.
            return isLikelyIpv6(h) ? HostError.IP_ADDRESS : HostError.PATH_OR_PORT;
        }
        if (h.length() < 3 || h.length() > 253) return HostError.TOO_LONG;
        if (!h.contains(".")) return HostError.NO_DOT;
        if (h.startsWith(".") || h.endsWith(".") || h.contains("..")) return HostError.BAD_LABEL;

        for (int i = 0; i < h.length(); i++) {
            char c = h.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '.';
            if (!ok) return HostError.BAD_CHARS;
        }

        String[] labels = h.split("\\.");
        boolean allNumericLabels = true;
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) return HostError.BAD_LABEL;
            if (label.startsWith("-") || label.endsWith("-")) return HostError.BAD_LABEL;
            if (!isDigitsOnly(label)) allNumericLabels = false;
        }
        if (allNumericLabels) return HostError.IP_ADDRESS;
        if (isDigitsOnly(labels[labels.length - 1])) return HostError.NUMERIC_TLD;
        return HostError.NONE;
    }

    public static boolean isValidHostname(String host) {
        return validateHostname(host) == HostError.NONE;
    }

    private static boolean isDigitsOnly(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static boolean isLikelyIpv6(String s) {
        int colons = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ':') colons++;
            else if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F') || c == '.' || c == '[' || c == ']')) {
                return false;
            }
        }
        return colons >= 2;
    }
}
