package com.ibrahim.privatednstoggle;

/** Show setup only when the chosen mode cannot use an enabled, running route. */
final class SetupGuidePolicy {
    private SetupGuidePolicy() { }

    static boolean shouldShow(boolean supported, LayerMode mode, boolean directGranted,
                              boolean accessibilityEnabled, boolean accessibilityRunning) {
        if (!supported) return false;
        boolean accessibilityReady = accessibilityEnabled && accessibilityRunning;
        if (mode == LayerMode.ACCESSIBILITY) return !accessibilityReady;
        // Direct mode retains the existing accessibility fallback.
        return !directGranted && !accessibilityReady;
    }
}
