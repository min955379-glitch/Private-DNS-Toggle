package com.ibrahim.privatednstoggle;

/** Negative values mean no measurement / no reply, never a successful zero. */
final class LatencyBand {
    enum Band { PENDING, GREEN, YELLOW, RED }
    private LatencyBand() { }
    static Band of(long ms) {
        if (ms == -2) return Band.PENDING;
        if (ms < 0 || ms > 200) return Band.RED;
        return ms <= 100 ? Band.GREEN : Band.YELLOW;
    }
}
