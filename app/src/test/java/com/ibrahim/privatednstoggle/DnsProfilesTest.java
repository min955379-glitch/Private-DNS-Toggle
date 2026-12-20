package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class DnsProfilesTest {
    @Test public void defaultIsAdGuardDns() {
        assertEquals("dns.adguard-dns.com", DnsProfiles.host(0));
        assertEquals("adguard_default", DnsProfiles.id(0));
        assertEquals(0, DnsProfiles.clamp(-5));
        assertEquals(0, DnsProfiles.clamp(999));
        assertEquals("custom", DnsProfiles.id(DnsProfiles.CUSTOM_INDEX));
    }

    @Test public void allBuiltInHostsAreValidAndNoMullvadOrLegacyAdGuard() {
        assertEquals(10, DnsProfiles.count());
        assertEquals(DnsProfiles.IDS.length, DnsProfiles.HOSTS.length);
        assertEquals(DnsProfiles.TEST_URLS.length, DnsProfiles.HOSTS.length);
        for (int i = 0; i < DnsProfiles.count(); i++) {
            String h = DnsProfiles.host(i);
            assertTrue("invalid host: " + h, DnsProfiles.isValidHostname(h));
            assertEquals(i, DnsProfiles.indexOfHost(h));
            assertFalse("discontinued Mullvad must be absent", h.contains("mullvad"));
            assertNotEquals("legacy deprecated host", "dns.adguard.com", h);
        }
    }

    @Test public void rejectsRawIpsSchemesPortsSpacesAndBadLabels() {
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("1.1.1.1"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("8.8.8.8"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("999.999.999.999"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("2606:4700:4700::1111"));
        assertEquals(DnsProfiles.HostError.NUMERIC_TLD, DnsProfiles.validateHostname("dns.123"));
        assertEquals(DnsProfiles.HostError.SCHEME, DnsProfiles.validateHostname("https://dns.google"));
        assertEquals(DnsProfiles.HostError.SCHEME, DnsProfiles.validateHostname("tls://one.one.one.one"));
        assertEquals(DnsProfiles.HostError.PATH_OR_PORT, DnsProfiles.validateHostname("dns.google:853"));
        assertEquals(DnsProfiles.HostError.PATH_OR_PORT, DnsProfiles.validateHostname("dns.google/dns-query"));
        assertEquals(DnsProfiles.HostError.SPACES, DnsProfiles.validateHostname("dns. google"));
        assertEquals(DnsProfiles.HostError.EMPTY, DnsProfiles.validateHostname("   "));
        assertEquals(DnsProfiles.HostError.NO_DOT, DnsProfiles.validateHostname("localhost"));
        assertEquals(DnsProfiles.HostError.BAD_LABEL, DnsProfiles.validateHostname("-bad.dns.com"));
        assertEquals(DnsProfiles.HostError.BAD_LABEL, DnsProfiles.validateHostname("dns..google"));
        assertFalse(DnsProfiles.isValidHostname("1.1.1.1"));
        assertFalse(DnsProfiles.isValidHostname("https://dns.adguard-dns.com"));
    }

    @Test public void acceptsValidCustomAndNextDnsHostnames() {
        assertTrue(DnsProfiles.isValidHostname("abc123.dns.nextdns.io"));
        assertTrue(DnsProfiles.isValidHostname("  dns.google  "));
        assertEquals("dns.google", DnsProfiles.normalizeHostname("  DNS.GOOGLE "));
        assertEquals(DnsProfiles.HostError.NONE, DnsProfiles.validateHostname("my-phone-1.dns.nextdns.io"));
    }
}
