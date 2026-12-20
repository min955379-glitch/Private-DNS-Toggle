package com.ibrahim.privatednstoggle;

/** Pure-Java hostname-field write algorithm (v5.5).
 *
 *  Root cause of the repeated-hostname screenshot: the old writeHost()
 *  computed a selection bundle once from the field's old text, tried
 *  SET_TEXT, and on any read-back mismatch fell through to clipboard
 *  PASTE with that stale selection. On Samsung the selection was not
 *  honoured, so each paste APPENDED the hostname to the existing text,
 *  and the outer retry loop (up to 4 write tries, each SET_TEXT+paste)
 *  repeated it ~5 times ("one.one.one.one" x5, "Copied." toast). Save
 *  then never happened because the field never equalled the hostname.
 *
 *  This algorithm can never append:
 *  - Every write cycle starts by clearing: focus, select-all (fresh
 *    length), SET_TEXT "", and verifying the field reads back EMPTY
 *    (hint text counts as empty). If it cannot be verified empty,
 *    paste is never attempted.
 *  - SET_TEXT with the exact hostname, then exact read-back equality.
 *  - Paste is a fallback only, once per verified-clear cycle, after
 *    select-all on the empty field, then exact read-back.
 *  - A wrong/duplicated read-back triggers a fresh clear cycle,
 *    bounded; it is never pasted onto again.
 *  - Success is reported only on exact equality, so the caller can
 *    never tap Save with an invalid or duplicated hostname. */
public final class HostWriteLogic {
    private HostWriteLogic() {}

    /** Field operations the service adapts to AccessibilityNodeInfo.
     *  Every operation must act on a freshly-read field node. */
    public interface Field {
        boolean focus();
        /** Select the whole current text (fresh length each call). */
        boolean selectAll();
        boolean setText(String text);
        /** Paste the clipboard (caller sets it to the hostname first
         *  and restores the old clip afterwards). */
        boolean paste();
        /** Current field text, or null. Hint is reported separately. */
        String text();
        String hint();
    }

    public interface Log { void add(String msg); }

    public static final int MAX_CYCLES = 3;

    /** Exact hostname equality: trimmed, case-insensitive (hostnames
     *  are), but never a substring/duplication match. Hint text never
     *  counts as the value. */
    public static boolean exactMatch(String text, String hint, String host) {
        return DebugLog.hostTextMatches(text, hint, host);
    }

    /** Empty means no text, blank text, or only the hint showing. */
    public static boolean isEmpty(String text, String hint) {
        if (text == null) return true;
        String t = text.trim();
        if (t.isEmpty()) return true;
        return hint != null && t.equalsIgnoreCase(hint.trim());
    }

    /** Clear the field and verify it reads back empty. Select-all uses
     *  the fresh text length; delete is SET_TEXT "". Returns false when
     *  empty cannot be verified — caller must not paste then. */
    public static boolean clearAndVerify(Field f, Log log) {
        f.focus();
        f.selectAll();
        f.setText("");
        boolean empty = isEmpty(f.text(), f.hint());
        if (log != null) {
            log.add("clear field select-all+delete verifiedEmpty=" + empty
                    + " text=" + f.text());
        }
        return empty;
    }

    /** Write the exact hostname. Bounded cycles; each cycle clears
     *  first. Returns true only when the field reads back exactly the
     *  hostname. Never appends, never pastes onto existing text. */
    public static boolean writeExact(Field f, String host, Log log) {
        if (f == null || host == null) return false;
        if (exactMatch(f.text(), f.hint(), host)) {
            if (log != null) log.add("hostname already exact, not retyping");
            return true;
        }
        for (int cycle = 1; cycle <= MAX_CYCLES; cycle++) {
            if (!clearAndVerify(f, log)) {
                if (log != null) {
                    log.add("cycle " + cycle
                            + ": field not verified empty; not pasting");
                }
                continue; // retry clear; never paste onto text
            }
            f.focus();
            f.selectAll();
            boolean setOk = f.setText(host);
            String afterSet = f.text();
            if (log != null) {
                log.add("cycle " + cycle + " SET_TEXT ok=" + setOk
                        + " readback=" + afterSet);
            }
            if (exactMatch(afterSet, f.hint(), host)) return true;

            // Paste fallback: only after a fresh verified clear, once.
            if (!clearAndVerify(f, log)) {
                if (log != null) {
                    log.add("cycle " + cycle
                            + ": clear before paste failed; skipping paste");
                }
                continue;
            }
            f.focus();
            f.selectAll(); // empty field: selection is the whole (empty) text
            boolean pasteOk = f.paste();
            String afterPaste = f.text();
            if (log != null) {
                log.add("cycle " + cycle + " paste once ok=" + pasteOk
                        + " readback=" + afterPaste);
            }
            if (exactMatch(afterPaste, f.hint(), host)) return true;
            if (log != null) {
                log.add("cycle " + cycle
                        + ": readback not exact (duplication/wrong); "
                        + "will clear and retry, never append");
            }
        }
        return exactMatch(f.text(), f.hint(), host);
    }
}
