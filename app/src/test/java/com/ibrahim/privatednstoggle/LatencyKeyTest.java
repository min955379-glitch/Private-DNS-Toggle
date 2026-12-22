package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class LatencyKeyTest {
    @Test public void rejectsOutdatedStateNetworkAndGeneration() {
        DnsState on = new DnsState("hostname", "DNS.AdGuard-DNS.com");
        String host = "dns.adguard-dns.com";
        assertTrue(LatencyKey.mayPublish(on, host, "net1", "net1", 3, 3));
        assertFalse(LatencyKey.mayPublish(on, host, "net1", "net2", 3, 3));
        assertFalse(LatencyKey.mayPublish(on, host, "net1", "net1", 2, 3));
        assertFalse(LatencyKey.mayPublish(new DnsState("off", host), host, "net1", "net1", 3, 3));
        assertFalse(LatencyKey.mayPublish(new DnsState("opportunistic", host), host, "net1", "net1", 3, 3));
        assertFalse(LatencyKey.mayPublish(on, "different.example", "net1", "net1", 3, 3));
        assertFalse(LatencyKey.mayPublish(on, host, "", "", 3, 3));
    }
}
