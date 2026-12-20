package com.ibrahim.privatednstoggle;

import java.util.Locale;

/** Pure-Java DNS profile catalogue (no Android dependencies, unit-testable).
 *  AdGuard DNS is the default (index 0). All built-in hostnames were verified
 *  against official provider docs / 2026 DoT measurements; discontinued
 *  Mullvad DNS and legacy dns.adguard.com are intentionally excluded. */
public final class DnsProfiles {
    private DnsProfiles() {}

    public static final int CUSTOM_INDEX = -1;
    public static final int DEFAULT_INDEX = 0;

    public static final String[] IDS = {
        "adguard_default",
        "adguard_family",
        "adguard_unfiltered",
        "cloudflare_fast",
        "cloudflare_security",
        "cloudflare_family",
        "google",
        "quad9",
        "dns4eu_child_noads",
        "controld_ads"
    };

    public static final String[] HOSTS = {
        "dns.adguard-dns.com",            // 0: AdGuard DNS (default)
        "family.adguard-dns.com",         // 1: AdGuard Family
        "unfiltered.adguard-dns.com",     // 2: AdGuard Non-filtering
        "one.one.one.one",                // 3: Cloudflare Fast
        "security.cloudflare-dns.com",    // 4: Cloudflare Security
        "family.cloudflare-dns.com",      // 5: Cloudflare Family
        "dns.google",                     // 6: Google Public DNS
        "dns.quad9.net",                  // 7: Quad9 Security
        "child-noads.joindns4.eu",        // 8: DNS4EU Child + NoAds
        "p2.freedns.controld.com"         // 9: Control D Ads & Tracking
    };

    public static final String[] TEST_URLS = {
        "https://adguard-dns.io/en/support/make_sure.html",
        "https://adguard-dns.io/en/support/make_sure.html",
        "https://adguard-dns.io/en/support/make_sure.html",
        "https://1.1.1.1/help",
        "https://1.1.1.1/help",
        "https://1.1.1.1/help",
        "https://dns.google/",
        "https://quad9.net/",
        "https://www.joindns4.eu/",
        "https://controld.com/"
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
