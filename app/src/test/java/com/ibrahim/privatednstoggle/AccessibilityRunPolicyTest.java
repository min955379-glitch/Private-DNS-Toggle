package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class AccessibilityRunPolicyTest {
    @Test public void timeoutIncludesTimeBeforeFirstSettingsEvent() {
        assertEquals(45_000, AccessibilityRunPolicy.remainingMillis(1_000, 1_000));
        assertEquals(30_000, AccessibilityRunPolicy.remainingMillis(1_000, 16_000));
        assertEquals(0, AccessibilityRunPolicy.remainingMillis(1_000, 46_000));
        assertEquals(0, AccessibilityRunPolicy.remainingMillis(1_000, 100_000));
    }

    @Test public void clockMovingBackDoesNotExtendBeyondFullTimeout() {
        assertEquals(45_000, AccessibilityRunPolicy.remainingMillis(10_000, 1_000));
    }

    @Test public void onlySettingsPackagesCanSupplyAutomationRoots() {
        assertTrue(DnsAccessibilityService.isSettingsPackage("com.android.settings"));
        assertTrue(DnsAccessibilityService.isSettingsPackage("com.infinix.settings"));
        assertFalse(DnsAccessibilityService.isSettingsPackage("com.android.launcher3"));
        assertFalse(DnsAccessibilityService.isSettingsPackage(null));
    }
}
