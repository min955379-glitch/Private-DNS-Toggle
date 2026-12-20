package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class DnsStateTest {
    @Test public void parsesAllThreeModesAndPlatformDefault() {
        DnsState off = new DnsState("off", "dns.adguard-dns.com");
        assertTrue(off.isOff());
        assertFalse(off.isOn());
        assertTrue(off.matchesTarget(DnsState.Target.OFF, null));
        assertFalse(off.matchesTarget(DnsState.Target.ON, "dns.adguard-dns.com"));

        DnsState auto = new DnsState("opportunistic", "");
        assertTrue(auto.isAutomatic());
        assertFalse(auto.isOn());
        assertTrue(auto.matchesTarget(DnsState.Target.AUTOMATIC, null));

        DnsState missing = new DnsState(null, null);
        assertEquals(DnsState.Mode.AUTOMATIC, missing.mode);
        assertTrue(missing.isAutomatic());

        DnsState on = new DnsState("hostname", "dns.adguard-dns.com");
        assertTrue(on.isOn());
        assertTrue(on.matchesTarget(DnsState.Target.ON, "DNS.ADGUARD-DNS.COM"));
        assertFalse(on.matchesTarget(DnsState.Target.ON, "one.one.one.one"));
        assertTrue(on.verify(true, "dns.adguard-dns.com"));

        DnsState emptyHost = new DnsState("hostname", "  ");
        assertFalse(emptyHost.isOn());

        DnsState unknown = new DnsState("weird_vendor_mode", "x");
        assertEquals(DnsState.Mode.UNKNOWN, unknown.mode);
        assertFalse(unknown.isOn());
    }
}
