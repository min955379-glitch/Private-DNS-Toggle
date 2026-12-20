package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class OptionSelectionTest {
    @Test public void mapsAllThreeTargetsStrictly() {
        assertEquals(SettingsLabels.Category.OFF,
                OptionSelection.targetCategory(DnsState.Target.OFF));
        assertEquals(SettingsLabels.Category.AUTOMATIC,
                OptionSelection.targetCategory(DnsState.Target.AUTOMATIC));
        assertEquals(SettingsLabels.Category.PROVIDER,
                OptionSelection.targetCategory(DnsState.Target.ON));
        assertEquals(0, OptionSelection.targetIndex(DnsState.Target.OFF));
        assertEquals(1, OptionSelection.targetIndex(DnsState.Target.AUTOMATIC));
        assertEquals(2, OptionSelection.targetIndex(DnsState.Target.ON));
        assertTrue(OptionSelection.isForbidden(DnsState.Target.ON, SettingsLabels.Category.OFF));
        assertTrue(OptionSelection.isForbidden(DnsState.Target.ON, SettingsLabels.Category.AUTOMATIC));
        assertFalse(OptionSelection.isForbidden(DnsState.Target.ON, SettingsLabels.Category.PROVIDER));
        assertFalse(OptionSelection.isForbidden(DnsState.Target.AUTOMATIC, SettingsLabels.Category.AUTOMATIC));
        assertTrue(OptionSelection.isForbidden(DnsState.Target.AUTOMATIC, SettingsLabels.Category.PROVIDER));
    }
}
