package com.ibrahim.privatednstoggle;
import static org.junit.Assert.*;
import org.junit.Test;
public class ModeStatusTest {
    @Test public void directReadyRequiresPermissionAndPlatformSupport() {
        assertEquals(ModeStatus.Direct.READY, ModeStatus.direct(true, true));
        assertEquals(ModeStatus.Direct.SETUP_NEEDED, ModeStatus.direct(true, false));
        assertEquals(ModeStatus.Direct.SETUP_NEEDED, ModeStatus.direct(false, true));
    }
    @Test public void accessibilityMustBeEnabledAndConnected() {
        assertEquals(ModeStatus.Accessibility.OFF, ModeStatus.accessibility(false, false));
        assertEquals(ModeStatus.Accessibility.OFF, ModeStatus.accessibility(false, true));
        assertEquals(ModeStatus.Accessibility.NOT_CONNECTED, ModeStatus.accessibility(true, false));
        assertEquals(ModeStatus.Accessibility.CONNECTED, ModeStatus.accessibility(true, true));
    }
}
