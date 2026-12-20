package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class DnsProfilesTest {
    @Test public void fiveProfilesWithExpectedHosts() {
        assertEquals(5, DnsProfiles.count());
        assertEquals("dns.adguard-dns.com", DnsProfiles.host(0));
        assertEquals("family.adguard-dns.com", DnsProfiles.host(1));
        assertEquals("one.one.one.one", DnsProfiles.host(2));
        assertEquals("child-noads.joindns4.eu", DnsProfiles.host(3));
        assertEquals("dns.quad9.net", DnsProfiles.host(4));
    }

    @Test public void defaultIsAdBlocking() {
        assertEquals(0, DnsProfiles.DEFAULT_INDEX);
        assertEquals("dns.adguard-dns.com",
                DnsProfiles.host(DnsProfiles.DEFAULT_INDEX));
    }

    @Test public void clampFallsBackToDefault() {
        assertEquals(0, DnsProfiles.clamp(-1));
        assertEquals(0, DnsProfiles.clamp(5));
        assertEquals(0, DnsProfiles.clamp(999));
        assertEquals(3, DnsProfiles.clamp(3));
    }

    @Test public void indexOfHost() {
        assertEquals(2, DnsProfiles.indexOfHost("ONE.ONE.ONE.ONE"));
        assertEquals(-1, DnsProfiles.indexOfHost("example.com"));
        assertEquals(-1, DnsProfiles.indexOfHost(null));
    }

    @Test public void hostnameValidation() {
        for (String h : DnsProfiles.HOSTS) {
            assertTrue(h, DnsProfiles.isValidHostname(h));
        }
        assertFalse(DnsProfiles.isValidHostname(null));
        assertFalse(DnsProfiles.isValidHostname(""));
        assertFalse(DnsProfiles.isValidHostname("nodot"));
        assertFalse(DnsProfiles.isValidHostname("-bad.example.com"));
        assertFalse(DnsProfiles.isValidHostname("bad..example.com"));
        assertFalse(DnsProfiles.isValidHostname("exa mple.com"));
        assertFalse(DnsProfiles.isValidHostname("example.com/path"));
        assertFalse(DnsProfiles.isValidHostname(".example.com"));
    }
}
