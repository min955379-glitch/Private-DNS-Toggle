package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class WidgetStatusTest {
    private static final String[] NAMES = {
        "Ad Blocking", "Family / Adult Blocking", "Fast Web Loading",
        "All Tracking Blocking", "Security / Malware Blocking"
    };

    @Test public void displaysNameForEachActualConfiguredHost() {
        for (int i = 0; i < DnsProfiles.count(); i++) {
            DnsState state = new DnsState("hostname", DnsProfiles.host(i));
            assertEquals(NAMES[i], WidgetStatus.activeProviderName(state, NAMES, "Other provider"));
        }
        DnsState mixedCase = new DnsState("hostname", " DNS.ADGUARD-DNS.COM ");
        assertEquals("Ad Blocking", WidgetStatus.activeProviderName(mixedCase, NAMES, "Other provider"));
    }

    @Test public void unknownActiveHostnameIsNotExposedOrMisidentified() {
        DnsState state = new DnsState("hostname", "private.example.com");
        assertEquals("Other provider", WidgetStatus.activeProviderName(state, NAMES, "Other provider"));
        assertEquals("Other provider", WidgetStatus.activeProviderName(
                new DnsState("hostname", DnsProfiles.host(4)), new String[]{"Ad Blocking"}, "Other provider"));
    }

    @Test public void offAutomaticAndEmptyHostDoNotShowAProvider() {
        assertNull(WidgetStatus.activeProviderName(new DnsState("off", DnsProfiles.host(0)), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("opportunistic", DnsProfiles.host(0)), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("hostname", ""), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("unknown", DnsProfiles.host(0)), NAMES, "Other"));
    }
}
