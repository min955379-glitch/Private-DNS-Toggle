package com.ibrahim.privatednstoggle;
import static org.junit.Assert.*;
import org.junit.Test;
public class LatencyBandTest {
    @Test public void boundariesAndNoReply() {
        assertEquals(LatencyBand.Band.PENDING, LatencyBand.of(-2));
        assertEquals(LatencyBand.Band.RED, LatencyBand.of(-1));
        assertEquals(LatencyBand.Band.GREEN, LatencyBand.of(0));
        assertEquals(LatencyBand.Band.GREEN, LatencyBand.of(100));
        assertEquals(LatencyBand.Band.YELLOW, LatencyBand.of(101));
        assertEquals(LatencyBand.Band.YELLOW, LatencyBand.of(200));
        assertEquals(LatencyBand.Band.RED, LatencyBand.of(201));
    }
}
