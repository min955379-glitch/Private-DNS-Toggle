package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class DnsStateTest {
    @Test public void offState() {
        DnsState s = new DnsState("off", "dns.adguard-dns.com");
        assertEquals(DnsState.Mode.OFF, s.mode);
        assertTrue(s.isOff());
        assertFalse(s.isOn());
        assertTrue(s.matchesTarget(false, "dns.adguard-dns.com"));
        assertFalse(s.matchesTarget(true, "dns.adguard-dns.com"));
    }

    @Test public void hostnameState() {
        DnsState s = new DnsState("hostname", "dns.quad9.net");
        assertTrue(s.isOn());
        assertTrue(s.verify(true, "DNS.QUAD9.NET"));
        assertFalse(s.verify(true, "one.one.one.one"));
        assertFalse(s.verify(false, "dns.quad9.net"));
    }

    @Test public void automaticAndDefault() {
        assertEquals(DnsState.Mode.AUTOMATIC,
                new DnsState("opportunistic", "").mode);
        assertEquals(DnsState.Mode.AUTOMATIC, new DnsState(null, null).mode);
        assertFalse(new DnsState("opportunistic", "").isOn());
    }

    @Test public void hostnameWithoutSpecifierIsNotOn() {
        assertFalse(new DnsState("hostname", "").isOn());
        assertFalse(new DnsState("hostname", null).isOn());
    }

    @Test public void retainedSpecifierWithOffOrAutomaticIsNotAlreadyOn() {
        // Exact v5.3 dump situation: hostname retained in the field /
        // specifier while the dialog shows Off. Shortcut must not fire.
        assertFalse(new DnsState("off", "dns.adguard-dns.com")
                .matchesTarget(true, "dns.adguard-dns.com"));
        assertFalse(new DnsState("opportunistic", "dns.adguard-dns.com")
                .matchesTarget(true, "dns.adguard-dns.com"));
        assertFalse(new DnsState(null, "dns.adguard-dns.com")
                .matchesTarget(true, "dns.adguard-dns.com"));
        assertTrue(new DnsState("hostname", "dns.adguard-dns.com")
                .matchesTarget(true, "dns.adguard-dns.com"));
        assertTrue(new DnsState("off", "dns.adguard-dns.com")
                .describe().contains("mode=off"));
    }

    @Test public void unknownMode() {
        assertEquals(DnsState.Mode.UNKNOWN, new DnsState("weird", "x").mode);
    }
}
