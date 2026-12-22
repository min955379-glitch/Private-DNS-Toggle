package com.ibrahim.privatednstoggle;

/** Deadline for an automation run, including time spent waiting for Settings events. */
final class AccessibilityRunPolicy {
    static final long TIMEOUT_MS = 45_000;

    private AccessibilityRunPolicy() { }

    static long remainingMillis(long startedAt, long now) {
        long elapsed = Math.max(0, now - startedAt);
        return Math.max(0, TIMEOUT_MS - elapsed);
    }
}
