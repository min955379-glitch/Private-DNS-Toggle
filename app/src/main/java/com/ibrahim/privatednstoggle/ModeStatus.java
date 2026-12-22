package com.ibrahim.privatednstoggle;

/** Distinguish granted permission from an enabled and connected service. */
final class ModeStatus {
    enum Direct { READY, SETUP_NEEDED }
    enum Accessibility { OFF, NOT_CONNECTED, CONNECTED }
    private ModeStatus() { }
    static Direct direct(boolean supported, boolean permission) {
        return supported && permission ? Direct.READY : Direct.SETUP_NEEDED;
    }
    static Accessibility accessibility(boolean enabled, boolean connected) {
        return !enabled ? Accessibility.OFF : connected ? Accessibility.CONNECTED : Accessibility.NOT_CONNECTED;
    }
}
