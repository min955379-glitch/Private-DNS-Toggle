package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class SetupGuidePolicyTest {
    @Test public void directModeHidesGuideWhenDirectOrAccessibilityFallbackIsReady() {
        assertFalse(SetupGuidePolicy.shouldShow(true, LayerMode.DIRECT, true, false, false));
        assertFalse(SetupGuidePolicy.shouldShow(true, LayerMode.DIRECT, false, true, true));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.DIRECT, false, false, false));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.DIRECT, false, true, false));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.DIRECT, false, false, true));
    }

    @Test public void accessibilityModeRequiresAccessibilityEvenWithDirectPermission() {
        assertFalse(SetupGuidePolicy.shouldShow(true, LayerMode.ACCESSIBILITY, true, true, true));
        assertFalse(SetupGuidePolicy.shouldShow(true, LayerMode.ACCESSIBILITY, false, true, true));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.ACCESSIBILITY, true, false, false));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.ACCESSIBILITY, true, true, false));
        assertTrue(SetupGuidePolicy.shouldShow(true, LayerMode.ACCESSIBILITY, false, false, true));
    }

    @Test public void unsupportedAndroidDoesNotOfferAnUnusableSetupGuide() {
        for (LayerMode mode : LayerMode.values()) {
            assertFalse(SetupGuidePolicy.shouldShow(false, mode, false, false, false));
        }
    }
}
