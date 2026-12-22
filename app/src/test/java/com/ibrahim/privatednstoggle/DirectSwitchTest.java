package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class DirectSwitchTest {
    private static class Fake implements DirectSwitch.Backend {
        boolean granted = true, reject, security, readFailure;
        String mode = "off", host = "";
        final List<String> writes = new ArrayList<>();
        @Override public boolean permissionGranted() { return granted; }
        @Override public boolean write(String key, String value) {
            writes.add(key + "=" + value);
            if (security) throw new SecurityException();
            if (reject) return false;
            if (key.equals(DnsState.KEY_MODE)) mode = value; else host = value;
            return true;
        }
        @Override public DnsState read() { return readFailure ? new DnsState("unreadable", null) : new DnsState(mode, host); }
    }
    @Test public void allTargetsReadBackAndHostnameWrittenFirst() {
        Fake f = new Fake();
        assertEquals(DirectSwitch.Result.SUCCESS, DirectSwitch.execute(f, DnsState.Target.ON, "DNS.ADGUARD-DNS.COM"));
        assertEquals("private_dns_specifier=dns.adguard-dns.com", f.writes.get(0));
        assertEquals("private_dns_mode=hostname", f.writes.get(1));
        assertEquals(DirectSwitch.Result.SUCCESS, DirectSwitch.execute(f, DnsState.Target.AUTOMATIC, ""));
        assertEquals(DirectSwitch.Result.SUCCESS, DirectSwitch.execute(f, DnsState.Target.OFF, ""));
    }
    @Test public void permissionFailureDoesNotWrite() {
        Fake f = new Fake(); f.granted = false;
        assertEquals(DirectSwitch.Result.NO_PERMISSION, DirectSwitch.execute(f, DnsState.Target.ON, "dns.adguard-dns.com"));
        assertTrue(f.writes.isEmpty());
    }
    @Test public void failedWritesSecurityAndUnreadableStateAreNotSuccess() {
        Fake f = new Fake(); f.reject = true;
        assertEquals(DirectSwitch.Result.WRITE_REJECTED, DirectSwitch.execute(f, DnsState.Target.OFF, ""));
        f.reject = false; f.security = true;
        assertEquals(DirectSwitch.Result.SECURITY_ERROR, DirectSwitch.execute(f, DnsState.Target.OFF, ""));
        f.security = false; f.readFailure = true;
        assertEquals(DirectSwitch.Result.READ_FAILED, DirectSwitch.execute(f, DnsState.Target.AUTOMATIC, ""));
    }
    @Test public void mismatchedStateAndInvalidHostFail() {
        Fake f = new Fake() { @Override public DnsState read() { return new DnsState("off", ""); } };
        assertEquals(DirectSwitch.Result.VERIFY_MISMATCH, DirectSwitch.execute(f, DnsState.Target.ON, "dns.adguard-dns.com"));
        assertEquals(DirectSwitch.Result.INVALID_HOST, DirectSwitch.execute(f, DnsState.Target.ON, "127.0.0.1"));
    }
}
