package com.ibrahim.privatednstoggle;

/** Pure-Java hostname-field write logic (unit-testable).
 *
 *  Includes:
 *  1) Step-by-step non-blocking state machine (StepSession) for
 *     DnsAccessibilityService so Android has time to apply SET_TEXT / PASTE
 *     between frames WITHOUT blocking the main thread with Thread.sleep().
 *  2) Synchronous helper writeExact(Field, host, log) for pure-Java tests.
 *
 *  Invariant: NEVER pastes onto non-empty text. Every cycle clears first
 *  (focus -> select-all -> SET_TEXT ""), verifies empty (hint counts as
 *  empty), then SET_TEXT exact; paste happens AT MOST ONCE per verified-empty
 *  clear cycle. Save is reached only on exact hostname equality. */
public final class HostWriteLogic {
    private HostWriteLogic() {}

    public interface Field {
        boolean focus();
        boolean selectAll();
        boolean setText(String text);
        boolean paste();
        String text();
        String hint();
    }

    public interface Log { void add(String msg); }

    public static final int MAX_CYCLES = 3;

    public static boolean exactMatch(String text, String hint, String host) {
        return DebugLog.hostTextMatches(text, hint, host);
    }

    public static boolean isEmpty(String text, String hint) {
        if (text == null) return true;
        String t = text.trim();
        if (t.isEmpty()) return true;
        return hint != null && t.equalsIgnoreCase(hint.trim());
    }

    public enum StepOp {
        DONE,
        FAILED,
        CLEAR,
        VERIFY_CLEAR_FOR_SET,
        SET_HOST,
        VERIFY_SET,
        CLEAR_FOR_PASTE,
        VERIFY_CLEAR_FOR_PASTE,
        PASTE_ONCE,
        VERIFY_PASTE
    }

    /** Non-blocking state machine driven by Handler.postDelayed() so each
     *  AccessibilityNodeInfo action has time to settle across frames. */
    public static final class StepSession {
        public final String host;
        private int cycle = 1;
        private StepOp phase = StepOp.CLEAR;
        private boolean pasteUsedThisRun;

        public StepSession(String host) {
            this.host = host == null ? "" : host.trim();
        }

        public int cycle() { return cycle; }
        public StepOp phase() { return phase; }
        public boolean pasteUsed() { return pasteUsedThisRun; }

        /** Given the freshly read field text/hint right now, return the next
         *  operation the service should execute before scheduling the next tick. */
        public StepOp next(String currentText, String hint) {
            if (exactMatch(currentText, hint, host)) {
                phase = StepOp.DONE;
                return StepOp.DONE;
            }
            switch (phase) {
                case CLEAR:
                    phase = StepOp.VERIFY_CLEAR_FOR_SET;
                    return StepOp.CLEAR;
                case VERIFY_CLEAR_FOR_SET:
                    if (!isEmpty(currentText, hint)) {
                        return retryOrFail();
                    }
                    phase = StepOp.VERIFY_SET;
                    return StepOp.SET_HOST;
                case VERIFY_SET:
                    // Not exact match (checked at top): clear again before paste.
                    phase = StepOp.VERIFY_CLEAR_FOR_PASTE;
                    return StepOp.CLEAR_FOR_PASTE;
                case VERIFY_CLEAR_FOR_PASTE:
                    if (!isEmpty(currentText, hint)) {
                        return retryOrFail();
                    }
                    pasteUsedThisRun = true;
                    phase = StepOp.VERIFY_PASTE;
                    return StepOp.PASTE_ONCE;
                case VERIFY_PASTE:
                    // Not exact match (checked at top): retry with fresh clear.
                    return retryOrFail();
                case DONE:
                    return StepOp.DONE;
                default:
                    return StepOp.FAILED;
            }
        }

        private StepOp retryOrFail() {
            if (cycle >= MAX_CYCLES) {
                phase = StepOp.FAILED;
                return StepOp.FAILED;
            }
            cycle++;
            phase = StepOp.VERIFY_CLEAR_FOR_SET;
            return StepOp.CLEAR;
        }
    }

    /** Clear the field and verify it reads back empty. */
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

    /** Synchronous write algorithm (kept for pure-Java tests and adapters). */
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
                continue;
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

            if (!clearAndVerify(f, log)) {
                if (log != null) {
                    log.add("cycle " + cycle
                            + ": clear before paste failed; skipping paste");
                }
                continue;
            }
            f.focus();
            f.selectAll();
            boolean pasteOk = f.paste();
            String afterPaste = f.text();
            if (log != null) {
                log.add("cycle " + cycle + " paste once ok=" + pasteOk
                        + " readback=" + afterPaste);
            }
            if (exactMatch(afterPaste, f.hint(), host)) return true;
            if (log != null) {
                log.add("cycle " + cycle
                        + ": readback not exact; will clear and retry");
            }
        }
        return exactMatch(f.text(), f.hint(), host);
    }
}
