package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

/** Tests the non-blocking HostWriteLogic.StepSession state machine used by
 *  DnsAccessibilityService to wait across Android UI frames without sleep(). */
public class HostWriteStepTest {

    @Test public void alreadyExactFinishesImmediately() {
        HostWriteLogic.StepSession s = new HostWriteLogic.StepSession("dns.adguard-dns.com");
        assertEquals(HostWriteLogic.StepOp.DONE,
                s.next("dns.adguard-dns.com", "Enter hostname"));
    }

    @Test public void clearThenSetSuccessPath() {
        HostWriteLogic.StepSession s = new HostWriteLogic.StepSession("one.one.one.one");
        assertEquals(HostWriteLogic.StepOp.CLEAR, s.next("old.dns.com", "hint"));
        assertEquals(HostWriteLogic.StepOp.SET_HOST, s.next("", "hint"));
        assertEquals(HostWriteLogic.StepOp.DONE, s.next("one.one.one.one", "hint"));
        assertFalse(s.pasteUsed());
    }

    @Test public void setFailsThenClearsAgainThenPastesOnce() {
        HostWriteLogic.StepSession s = new HostWriteLogic.StepSession("one.one.one.one");
        assertEquals(HostWriteLogic.StepOp.CLEAR, s.next("old.dns.com", "hint"));
        assertEquals(HostWriteLogic.StepOp.SET_HOST, s.next("hint", "hint")); // hint = empty
        // SET_HOST ignored by OEM field -> still empty.
        assertEquals(HostWriteLogic.StepOp.CLEAR_FOR_PASTE, s.next("", "hint"));
        assertEquals(HostWriteLogic.StepOp.PASTE_ONCE, s.next("", "hint"));
        assertTrue(s.pasteUsed());
        assertEquals(HostWriteLogic.StepOp.DONE, s.next("one.one.one.one", "hint"));
    }

    @Test public void refusesToPasteIfFieldNotEmptyAndFailsAfterMaxCycles() {
        HostWriteLogic.StepSession s = new HostWriteLogic.StepSession("one.one.one.one");
        for (int c = 1; c < HostWriteLogic.MAX_CYCLES; c++) {
            assertEquals(HostWriteLogic.StepOp.CLEAR, s.next("dirty.host", "hint"));
            // Still dirty -> retry CLEAR, NEVER PASTE!
        }
        assertEquals(HostWriteLogic.StepOp.CLEAR, s.next("dirty.host", "hint"));
        assertEquals(HostWriteLogic.StepOp.FAILED, s.next("dirty.host", "hint"));
        assertFalse(s.pasteUsed());
    }
}
