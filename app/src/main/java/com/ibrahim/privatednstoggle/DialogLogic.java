package com.ibrahim.privatednstoggle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Pure-Java, structure-first Private DNS dialog logic (no Android types,
 *  unit-testable with fake node trees).
 *
 *  Why structure first (v5.3): label-only detection failed on a Samsung
 *  One UI dialog — the options were not matched, step() fell through to
 *  findPrivateDnsRow(), which matched the dialog's own "Private DNS"
 *  title and tapped it forever, and visible() rejected nodes Samsung
 *  reported as not visible-to-user. Here the dialog is detected by
 *  structure (3 radio-like nodes in one Settings window, or an editable
 *  field plus a positive button), options are mapped by on-screen order
 *  (Off, Automatic, Provider hostname — AOSP and One UI order), and
 *  labels/view-IDs only confirm. If labels disagree with order, order
 *  wins and the disagreement is reported for logging. Checked state is
 *  read from the real radio node itself, never a distance guess. */
public final class DialogLogic {
    private DialogLogic() {}

    /** Small node interface the service adapts AccessibilityNodeInfo to,
     *  and tests implement with fakes. Bounds are screen coordinates. */
    public interface Node {
        String text();            // text, else content description, else null
        String viewId();          // view-id resource name or null
        String className();
        boolean checkable();
        boolean checked();
        boolean editable();
        boolean clickable();
        boolean enabled();
        boolean visibleToUser();  // tie-breaker ONLY, never a filter
        int left(); int top(); int right(); int bottom();
        int window();             // window identity (grouping only)
        Node parent();
        List<Node> children();
    }

    /** Bounds-only visibility. Some Settings dialogs report nodes as not
     *  visible-to-user while they are on screen; v4.1 (which worked)
     *  checked bounds only. visibleToUser() is a tie-breaker only. */
    public static boolean boundsVisible(Node n) {
        return n != null && n.right() > n.left() && n.bottom() > n.top();
    }

    /** Radio-like: checkable, and not a switch/checkbox/toggle. Class
     *  RadioButton (incl. AppCompat) qualifies; an unknown checkable
     *  class also qualifies unless it is clearly another widget. */
    public static boolean isRadioLike(Node n) {
        if (n == null || !n.checkable() || n.editable()) return false;
        String cls = n.className() == null ? "" : n.className();
        String simple = cls.substring(cls.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        if (simple.contains("switch") || simple.contains("checkbox")
                || simple.contains("toggle") || simple.contains("seekbar")) {
            return false;
        }
        return true;
    }

    public static boolean isButtonLike(Node n) {
        if (n == null) return false;
        String cls = n.className() == null ? "" : n.className();
        return cls.contains("Button");
    }

    private static String idSuffix(Node n) {
        String id = n.viewId();
        if (id == null) return "";
        int slash = id.lastIndexOf('/');
        return (slash >= 0 ? id.substring(slash + 1) : id)
                .toLowerCase(Locale.ROOT);
    }

    public static boolean isPositiveButtonId(Node n) {
        return idSuffix(n).equals("button1");
    }

    public static boolean isNegativeButtonId(Node n) {
        String s = idSuffix(n);
        return s.equals("button2") || s.equals("button3")
                || s.contains("cancel");
    }

    /** Flatten a tree (pre-order), bounded. */
    public static List<Node> flatten(List<Node> roots) {
        List<Node> out = new ArrayList<>();
        for (Node r : roots) flatten(r, out, new int[]{3000});
        return out;
    }

    private static void flatten(Node n, List<Node> out, int[] budget) {
        if (n == null || budget[0]-- <= 0) return;
        out.add(n);
        List<Node> kids = n.children();
        if (kids != null) for (Node k : kids) flatten(k, out, budget);
    }

    public static final class Dialog {
        public int window;
        /** Exactly 3 radios sorted top-to-bottom when order mapping is
         *  usable; otherwise whatever radios were found (size != 3). */
        public List<Node> radios = new ArrayList<>();
        public Node editable;     // hostname field, or null
        public Node save;         // positive button, or null
        /** Label/view-id category per radio (confirmation only), may
         *  contain nulls. Order mapping is authoritative. */
        public List<SettingsLabels.Category> labelCategories =
                new ArrayList<>();
        public boolean labelDisagreesWithOrder;
        public boolean byStructure; // 3 radios, vs editable+button only

        public boolean hasThreeRadios() { return radios.size() == 3; }

        /** Order mapping: 0=Off, 1=Automatic, 2=Provider hostname. */
        public static SettingsLabels.Category categoryForIndex(int i) {
            switch (i) {
                case 0: return SettingsLabels.Category.OFF;
                case 1: return SettingsLabels.Category.AUTOMATIC;
                default: return SettingsLabels.Category.PROVIDER;
            }
        }

        public int targetIndex(boolean wantOn) { return wantOn ? 2 : 0; }

        public Node targetRadio(boolean wantOn) {
            return hasThreeRadios() ? radios.get(targetIndex(wantOn)) : null;
        }

        /** Checked state from the real target radio node itself. */
        public boolean targetChecked(boolean wantOn) {
            Node r = targetRadio(wantOn);
            return r != null && r.checked();
        }

        /** Index of the checked radio, or -1. */
        public int checkedIndex() {
            for (int i = 0; i < radios.size(); i++) {
                if (radios.get(i).checked()) return i;
            }
            return -1;
        }
    }

    private static final Comparator<Node> BY_POSITION =
            (a, b) -> a.top() != b.top()
                    ? Integer.compare(a.top(), b.top())
                    : Integer.compare(a.left(), b.left());

    /** Detect the Private DNS dialog/page by structure, per window.
     *  Returns null when no window looks like the dialog. A window with
     *  exactly 3 radio-like nodes wins; otherwise a window with an
     *  editable field plus a positive button counts (radios may still
     *  be unusable then — caller stops with a named step, never taps
     *  the dialog title as a settings row). */
    public static Dialog detect(List<Node> roots) {
        List<Node> all = flatten(roots);
        // Group bounds-visible nodes by window, preserving first-seen order.
        List<Integer> windows = new ArrayList<>();
        for (Node n : all) {
            if (!windows.contains(n.window())) windows.add(n.window());
        }
        Dialog fallback = null;
        for (int w : windows) {
            List<Node> radios = new ArrayList<>();
            Node editable = null;
            for (Node n : all) {
                if (n.window() != w || !boundsVisible(n)) continue;
                if (isRadioLike(n)) radios.add(n);
                if (n.editable() && n.bottom() - n.top() <= 400
                        && (editable == null
                            || editableScore(n) > editableScore(editable))) {
                    editable = n;
                }
            }
            Collections.sort(radios, BY_POSITION);
            Node save = findSave(all, w);
            if (radios.size() == 3) {
                return build(w, radios, editable, save, true);
            }
            if (fallback == null && editable != null && save != null) {
                fallback = build(w, radios, editable, save, false);
            }
        }
        return fallback;
    }

    private static int editableScore(Node n) {
        String id = idSuffix(n);
        int score = 0;
        if (id.contains("hostname") || id.contains("private_dns")
                || id.contains("dns")) score += 10;
        if (n.enabled()) score += 1;
        return score;
    }

    private static Dialog build(int window, List<Node> radios,
                                Node editable, Node save,
                                boolean byStructure) {
        Dialog d = new Dialog();
        d.window = window;
        d.radios = radios;
        d.editable = editable;
        d.save = save;
        d.byStructure = byStructure;
        for (int i = 0; i < radios.size(); i++) {
            SettingsLabels.Category cat = labelCategoryOf(radios.get(i));
            d.labelCategories.add(cat);
            if (cat != null && radios.size() == 3
                    && cat != Dialog.categoryForIndex(i)) {
                d.labelDisagreesWithOrder = true;
            }
        }
        return d;
    }

    /** Label/view-id category confirming a radio: the radio's own text
     *  or view-id, else texts inside its row container (smallest
     *  ancestor holding exactly this one radio). Distance to a label is
     *  never used, so a multi-line row with the radio far from the label
     *  still confirms correctly. */
    public static SettingsLabels.Category labelCategoryOf(Node radio) {
        SettingsLabels.Category own = classify(radio);
        if (own != null) return own;
        Node row = rowContainer(radio);
        if (row == null) return null;
        List<Node> sub = new ArrayList<>();
        flatten(row, sub, new int[]{400});
        for (Node n : sub) {
            if (n == radio || n.editable()) continue;
            SettingsLabels.Category c = classify(n);
            if (c != null) return c;
        }
        return null;
    }

    private static SettingsLabels.Category classify(Node n) {
        for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                SettingsLabels.Category.OFF,
                SettingsLabels.Category.AUTOMATIC,
                SettingsLabels.Category.PROVIDER}) {
            if (SettingsLabels.matches(n.text(), c)) return c;
        }
        if (!n.editable() && (n.checkable() || n.clickable())) {
            SettingsLabels.Category byId =
                    SettingsLabels.classifyViewId(n.viewId());
            if (byId == SettingsLabels.Category.OFF
                    || byId == SettingsLabels.Category.AUTOMATIC
                    || byId == SettingsLabels.Category.PROVIDER) return byId;
        }
        return null;
    }

    /** Smallest ancestor whose subtree contains exactly one radio-like
     *  node (this radio's row), or null. Bounded climb. */
    public static Node rowContainer(Node radio) {
        Node p = radio.parent();
        for (int depth = 0; depth < 6 && p != null; depth++) {
            List<Node> sub = new ArrayList<>();
            flatten(p, sub, new int[]{600});
            int count = 0;
            for (Node n : sub) if (isRadioLike(n) && boundsVisible(n)) count++;
            if (count == 1) return p;
            if (count > 1) return null;
            p = p.parent();
        }
        return null;
    }

    /** Clickable row parent for a radio: nearest clickable ancestor that
     *  still contains only this one radio. Never climbs into a container
     *  holding other options (that can select the checked row). */
    public static Node clickableRowParent(Node radio) {
        Node p = radio.parent();
        for (int depth = 0; depth < 6 && p != null; depth++) {
            List<Node> sub = new ArrayList<>();
            flatten(p, sub, new int[]{600});
            int count = 0;
            for (Node n : sub) if (isRadioLike(n) && boundsVisible(n)) count++;
            if (count > 1) return null;
            if (count == 1 && p.clickable()) return p;
            p = p.parent();
        }
        return null;
    }

    /** Positive/Save button in a window: android:id/button1 first, then
     *  a Save-labelled button, then the right-most button at the bottom
     *  of the dialog. Cancel/negative buttons are never chosen.
     *  visibleToUser only breaks ties. */
    public static Node findSave(List<Node> all, int window) {
        Node byId = null, byLabel = null, rightmost = null;
        List<Node> buttons = new ArrayList<>();
        for (Node n : all) {
            if (n.window() != window || !boundsVisible(n) || !n.enabled()) {
                continue;
            }
            if (n.editable() || n.checkable()) continue;
            boolean button = isButtonLike(n);
            if (button) buttons.add(n);
            if (isNegativeButtonId(n)) continue;
            if (!button && !n.clickable()) continue;
            if (isPositiveButtonId(n)) {
                if (byId == null || (n.visibleToUser()
                        && !byId.visibleToUser())) byId = n;
                continue;
            }
            if (button && SettingsLabels.matches(n.text(),
                    SettingsLabels.Category.SAVE)) {
                if (byLabel == null || (n.visibleToUser()
                        && !byLabel.visibleToUser())) byLabel = n;
                continue;
            }
            if (button && !SettingsLabels.matches(n.text(),
                    SettingsLabels.Category.OFF)) {
                // Right-most bottom button candidate. Require it to sit
                // in the lower part relative to other buttons by simply
                // preferring max bottom, then max right.
                if (rightmost == null
                        || n.bottom() > rightmost.bottom()
                        || (n.bottom() == rightmost.bottom()
                            && n.right() > rightmost.right())) {
                    rightmost = n;
                }
            }
        }
        if (byId != null) return byId;
        if (byLabel != null) return byLabel;
        // Right-most fallback only for a dialog button bar: another
        // button (e.g. Cancel) must share roughly the same bottom edge
        // to its left, so a stray page button is never tapped as Save.
        if (rightmost != null) {
            for (Node b : buttons) {
                if (b != rightmost && b.right() <= rightmost.left() + 8
                        && Math.abs(b.bottom() - rightmost.bottom()) <= 80) {
                    return rightmost;
                }
            }
        }
        return null;
    }

    /** True when a node must never be tapped as the "Private DNS"
     *  settings row: a dialog/page is open (structure-detected), or the
     *  node sits in a window that already shows dialog parts (radios,
     *  editable field, positive button). This is the v5.2 title-tap
     *  loop guard. */
    public static boolean isInsideDialog(List<Node> roots, Node candidate) {
        if (candidate == null) return true;
        if (detect(roots) != null) return true;
        for (Node n : flatten(roots)) {
            if (n.window() != candidate.window() || !boundsVisible(n)) {
                continue;
            }
            if (isRadioLike(n) || n.editable() || isPositiveButtonId(n)) {
                return true;
            }
        }
        return false;
    }

    // ---- step decisions (pure, tested) --------------------------------

    public enum TapMethod { RADIO_CLICK, ROW_CLICK, RADIO_GESTURE }

    public static final int MAX_OPTION_ATTEMPTS = 6;

    /** Attempt 1..n: radio ACTION_CLICK, row-parent click, gesture at
     *  radio centre, then repeat. Caller re-reads the screen and checks
     *  the real radio's checked state after every attempt. */
    public static TapMethod tapMethod(int attempt) {
        TapMethod[] order = TapMethod.values();
        int i = Math.max(1, attempt) - 1;
        return order[i % order.length];
    }

    /** After a failed tap attempt: retry, or stop with a named step.
     *  There is no silent long wait. */
    public static boolean shouldRetryOption(int attemptsDone) {
        return attemptsDone < MAX_OPTION_ATTEMPTS;
    }

    public enum FieldAction { WAIT_ENABLED, SKIP_ALREADY_SET, TYPE, NO_FIELD }

    /** Hostname field decision. The field is disabled until the provider
     *  option is selected, so WAIT_ENABLED is bounded by the caller.
     *  Hint text never counts as the typed value. */
    public static FieldAction fieldAction(Node field, String hint,
                                          String wantHost) {
        if (field == null) return FieldAction.NO_FIELD;
        if (!field.enabled()) return FieldAction.WAIT_ENABLED;
        if (DebugLog.hostTextMatches(field.text(), hint, wantHost)) {
            return FieldAction.SKIP_ALREADY_SET;
        }
        return FieldAction.TYPE;
    }

    public enum SaveAction { TAP_SAVE, HIDE_KEYBOARD_THEN_REREAD,
                             SCROLL_THEN_REREAD, STOP_SAVE_NOT_FOUND }

    public static final int MAX_SAVE_SEARCHES = 4;

    /** Save search decision. When the keyboard covers Save (field was
     *  focused/typed, or Save reports not visible-to-user while having
     *  real bounds), hide the keyboard and re-read instead of gesturing
     *  into the keyboard. Bounds-only visibility still allows tapping a
     *  Save that merely reports visibleToUser=false when no keyboard is
     *  involved. */
    public static SaveAction saveAction(Node save, boolean keyboardLikely,
                                        int searchesDone) {
        if (save != null && boundsVisible(save)) {
            if (keyboardLikely && !save.visibleToUser()
                    && searchesDone == 0) {
                return SaveAction.HIDE_KEYBOARD_THEN_REREAD;
            }
            return SaveAction.TAP_SAVE;
        }
        if (searchesDone >= MAX_SAVE_SEARCHES) {
            return SaveAction.STOP_SAVE_NOT_FOUND;
        }
        if (keyboardLikely && searchesDone % 2 == 0) {
            return SaveAction.HIDE_KEYBOARD_THEN_REREAD;
        }
        return SaveAction.SCROLL_THEN_REREAD;
    }
}
