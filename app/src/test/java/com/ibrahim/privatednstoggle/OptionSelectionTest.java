package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class OptionSelectionTest {
    @Test public void turnOnTargetsOnlyProviderNeverAutomaticOrOff() {
        assertEquals(SettingsLabels.Category.PROVIDER,
                OptionSelection.targetCategory(true));
        assertEquals(SettingsLabels.Category.OFF,
                OptionSelection.targetCategory(false));
        assertTrue(OptionSelection.isForbidden(true,
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(OptionSelection.isForbidden(true,
                SettingsLabels.Category.OFF));
        assertTrue(OptionSelection.isForbidden(false,
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(OptionSelection.isForbidden(false,
                SettingsLabels.Category.PROVIDER));
        assertFalse(OptionSelection.isForbidden(true,
                SettingsLabels.Category.PROVIDER));
        assertFalse(OptionSelection.isForbidden(false,
                SettingsLabels.Category.OFF));
    }
}
