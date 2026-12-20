package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;

/** Fake hostname field that reproduces the Samsung failure modes:
 *  paste APPENDS at the cursor when selection is not honoured, and
 *  SET_TEXT can silently fail. The algorithm must still end with the
 *  exact hostname once — never duplicated. */
public class HostWriteLogicTest {

    static class FakeField implements HostWriteLogic.Field {
        String text;
        String hint = "Enter hostname of DNS provider";
        String clipboard;
        boolean setTextWorks = true;
        boolean selectionHonoured = true;
        boolean clearWorks = true;
        int selStart, selEnd, pasteCount, setTextCount;
        final List<String> pasteSawText = new ArrayList<>();

        FakeField(String initial, String clipboard) {
            this.text = initial;
            this.clipboard = clipboard;
            this.selStart = this.selEnd = initial == null ? 0 : initial.length();
        }
        public boolean focus() { return true; }
        public boolean selectAll() {
            if (selectionHonoured) {
                selStart = 0;
                selEnd = text == null ? 0 : text.length();
            } else {
                // Samsung-like: selection ignored, cursor stays at end.
                selStart = selEnd = text == null ? 0 : text.length();
            }
            return true;
        }
        public boolean setText(String t) {
            setTextCount++;
            if (!setTextWorks) return false;
            if (t.isEmpty() && !clearWorks) return false;
            text = t;
            selStart = selEnd = t.length();
            return true;
        }
        public boolean paste() {
            pasteCount++;
            pasteSawText.add(text);
            String cur = text == null ? "" : text;
            int a = Math.min(selStart, cur.length());
            int b = Math.min(selEnd, cur.length());
            text = cur.substring(0, a) + clipboard + cur.substring(b);
            selStart = selEnd = a + clipboard.length();
            return true;
        }
        public String text() { return text; }
        public String hint() { return hint; }
    }

    @Test public void setTextExactAfterClearingOldHost() {
        FakeField f = new FakeField("dns.adguard-dns.com", "one.one.one.one");
        assertTrue(HostWriteLogic.writeExact(f, "one.one.one.one", null));
        assertEquals("one.one.one.one", f.text);
        assertEquals(0, f.pasteCount);
    }

    @Test public void pasteFallbackNeverAppendsToExistingText() {
        FakeField f = new FakeField("dns.adguard-dns.com", "one.one.one.one");
        f.setTextWorks = false; // SET_TEXT fails; clear also uses it...
        f.clearWorks = false;
        // Clear cannot be verified empty -> paste must never happen,
        // so no duplication can occur; honest failure instead.
        assertFalse(HostWriteLogic.writeExact(f, "one.one.one.one", null));
        assertEquals(0, f.pasteCount);
        assertEquals("dns.adguard-dns.com", f.text);
    }

    @Test public void pasteOnceOnVerifiedEmptyField() {
        FakeField f = new FakeField("one.one.one.oneone.one.one.one",
                "one.one.one.one") {
            @Override public boolean setText(String t) {
                // Clearing works, writing the host via SET_TEXT fails.
                if (!t.isEmpty()) { setTextCount++; return false; }
                return super.setText(t);
            }
        };
        assertTrue(HostWriteLogic.writeExact(f, "one.one.one.one", null));
        assertEquals("one.one.one.one", f.text);
        assertEquals(1, f.pasteCount);
        assertEquals("", f.pasteSawText.get(0)); // pasted onto empty only
    }

    @Test public void duplicatedReadbackClearsAndRetriesBounded() {
        // Paste appends because selection is ignored, but the field was
        // verified empty first, so one paste = exact host, no repeat.
        FakeField f = new FakeField("one.one.one.oneone.one.one.one"
                + "one.one.one.oneone.one.one.one", "one.one.one.one") {
            @Override public boolean setText(String t) {
                if (!t.isEmpty()) { setTextCount++; return false; }
                return super.setText(t);
            }
        };
        f.selectionHonoured = false;
        assertTrue(HostWriteLogic.writeExact(f, "one.one.one.one", null));
        assertEquals("one.one.one.one", f.text);
        assertEquals(1, f.pasteCount);
    }

    @Test public void alreadyExactIsNotRetyped() {
        FakeField f = new FakeField("one.one.one.one", "one.one.one.one");
        assertTrue(HostWriteLogic.writeExact(f, "one.one.one.one", null));
        assertEquals(0, f.setTextCount);
        assertEquals(0, f.pasteCount);
    }

    @Test public void hintCountsAsEmptyNotAsValue() {
        assertTrue(HostWriteLogic.isEmpty(
                "Enter hostname of DNS provider",
                "Enter hostname of DNS provider"));
        assertTrue(HostWriteLogic.isEmpty("", "hint"));
        assertTrue(HostWriteLogic.isEmpty(null, "hint"));
        assertFalse(HostWriteLogic.exactMatch(
                "Enter hostname of DNS provider",
                "Enter hostname of DNS provider", "one.one.one.one"));
        assertFalse(HostWriteLogic.exactMatch(
                "one.one.one.oneone.one.one.one", null, "one.one.one.one"));
        assertTrue(HostWriteLogic.exactMatch(
                " one.one.one.one ", null, "one.one.one.one"));
    }

    @Test public void everyProfileHostWritesExactlyOnce() {
        for (String host : DnsProfiles.HOSTS) {
            FakeField f = new FakeField("dns.adguard-dns.com", host);
            assertTrue(host, HostWriteLogic.writeExact(f, host, null));
            assertEquals(host, f.text);
        }
    }
}
