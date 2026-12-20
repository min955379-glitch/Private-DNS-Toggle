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

    public enum OptionKind { RADIO, ROW, NONE }

    public static final class Dialog {
        public int window;
        /** Exactly 3 radios sorted top-to-bottom when order mapping is
         *  usable; otherwise whatever radios were found (size != 3). */
        public List<Node> radios = new ArrayList<>();
        /** v5.4: some Settings apps expose NO radio nodes at all — the
         *  three options are clickable row containers (e.g. view-ids
         *  private_dns_mode_off_layout / _opportunistic_layout /
         *  _provider_layout) whose text carries "Selected"/"Not
         *  selected". options unifies radios and rows in
         *  Off/Automatic/Provider order. */
        public List<Node> options = new ArrayList<>();
        public OptionKind optionKind = OptionKind.NONE;
        public Node editable;     // hostname field, or null
        public Node save;         // positive button, or null
        /** Label/view-id category per radio (confirmation only), may
         *  contain nulls. Order mapping is authoritative. */
        public List<SettingsLabels.Category> labelCategories =
                new ArrayList<>();
        public boolean labelDisagreesWithOrder;
        public boolean byStructure; // 3 radios, vs editable+button only

        public boolean hasThreeRadios() { return radios.size() == 3; }
        public boolean hasThreeOptions() { return options.size() == 3; }
        public boolean rowMode() { return optionKind == OptionKind.ROW; }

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

        public Node targetOption(boolean wantOn) {
            return hasThreeOptions()
                    ? options.get(targetIndex(wantOn)) : null;
        }

        /** Selected state of option i: the real radio's checked flag,
         *  or the row's Selected marker. For the provider row, an
         *  enabled hostname field is also proof (it stays disabled
         *  while Off/Automatic is selected), unless another row is
         *  explicitly marked Selected. */
        public boolean optionSelected(int i) {
            if (i < 0 || i >= options.size()) return false;
            Node n = options.get(i);
            if (optionKind == OptionKind.RADIO) return n.checked();
            Boolean marker = selectedMarker(n);
            if (marker != null) return marker;
            if (i == 2 && editable != null && editable.enabled()
                    && checkedIndex() < 0) return true;
            return false;
        }

        /** True when selection state is actually readable (radio
         *  checked flags, or at least one row Selected marker). */
        public boolean selectionKnown() {
            if (optionKind == OptionKind.RADIO) return hasThreeOptions();
            for (Node n : options) {
                if (selectedMarker(n) != null) return true;
            }
            return editable != null && editable.enabled();
        }

        public boolean targetChecked(boolean wantOn) {
            return hasThreeOptions()
                    && optionSelected(targetIndex(wantOn));
        }

        /** Index of the selected option, or -1 when none is readable. */
        public int checkedIndex() {
            for (int i = 0; i < options.size(); i++) {
                Node n = options.get(i);
                boolean sel = optionKind == OptionKind.RADIO
                        ? n.checked()
                        : Boolean.TRUE.equals(selectedMarker(n));
                if (sel) return i;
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
            // v5.4 row-container options (radios=0 in the real dump).
            List<Node> rows = optionRows(all, w, editable != null,
                    save != null);
            if (rows.size() == 3) {
                return buildRows(w, rows, editable, save);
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
        d.options = radios;
        d.optionKind = radios.size() == 3
                ? OptionKind.RADIO : OptionKind.NONE;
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


    /** Selected marker in a row's text/description: TRUE for
     *  "… Selected …", FALSE for "… Not selected …", null when the
     *  row carries no readable marker. "Not selected" is checked
     *  first and stripped so it never counts as selected. */
    public static Boolean selectedMarker(Node row) {
        String t = row == null ? null : row.text();
        if (t == null) return null;
        String n = " " + SettingsLabels.normalize(t) + " ";
        String[] notSel = {" not selected ", " unselected ",
                " not checked ", " unchecked ", " nicht ausgewählt ",
                " no seleccionado ", " non sélectionné ",
                " não selecionado ", " tidak dipilih ",
                " seçili değil ", " не выбран", " не выбрано"};
        boolean sawNot = false;
        for (String m : notSel) {
            if (n.contains(m)) { sawNot = true; n = n.replace(m, " "); }
        }
        String[] sel = {" selected ", " checked ", " ausgewählt ",
                " seleccionado ", " sélectionné ", " selecionado ",
                " terpilih ", " seçili ", " выбран", " выбрано",
                " محدد ", " चयनित "};
        for (String m : sel) if (n.contains(m)) return Boolean.TRUE;
        return sawNot ? Boolean.FALSE : null;
    }

    /** Category from a mode-layout view-id suffix, e.g.
     *  private_dns_mode_off_layout / _opportunistic_layout /
     *  _provider_layout. Null when the id is not a mode layout. */
    public static SettingsLabels.Category modeLayoutCategory(Node n) {
        String id = idSuffix(n);
        if (!id.contains("private_dns") && !id.contains("privatedns")) {
            return null;
        }
        if (id.contains("_off") || id.endsWith("off")
                || id.contains("mode_off")) {
            return SettingsLabels.Category.OFF;
        }
        if (id.contains("opportunistic") || id.contains("automatic")) {
            return SettingsLabels.Category.AUTOMATIC;
        }
        if (id.contains("provider") || id.contains("designated")) {
            return SettingsLabels.Category.PROVIDER;
        }
        return null;
    }

    /** The 3 clickable option-row containers in a window, in
     *  Off/Automatic/Provider order, or an empty list. A row qualifies
     *  by a mode-layout view-id, or (only with dialog context: an
     *  editable field + positive button) by containing exactly one
     *  option label. When all three rows carry distinct mode-layout
     *  ids, the ids map them; otherwise on-screen order maps them and
     *  labels/ids only confirm. Generic: no brand/model checks. */
    public static List<Node> optionRows(List<Node> all, int window,
                                        boolean hasEditable,
                                        boolean hasSave) {
        List<Node> byId = new ArrayList<>();
        List<Node> byLabel = new ArrayList<>();
        for (Node n : all) {
            if (n.window() != window || !boundsVisible(n)
                    || !n.clickable() || !n.enabled() || n.editable()
                    || n.checkable() || isButtonLike(n)
                    || isPositiveButtonId(n) || isNegativeButtonId(n)) {
                continue;
            }
            int h = n.bottom() - n.top(), wdt = n.right() - n.left();
            if (h < 48 || h > 700 || wdt < 240) continue;
            if (modeLayoutCategory(n) != null) { byId.add(n); continue; }
            if (hasEditable && hasSave
                    && rowLabelCategory(n) != null
                    && selectedMarker(n) != null) {
                byLabel.add(n);
            }
        }
        List<Node> rows = dedupeRows(byId);
        if (rows.size() != 3) {
            List<Node> labelled = dedupeRows(byLabel);
            // Label rows only when they are exactly the 3 options with
            // distinct labels; anything else is ambiguous — tap nothing.
            if (labelled.size() == 3 && distinctCategories(labelled, true)) {
                rows = labelled;
            } else if (rows.size() != 3) {
                return new ArrayList<>();
            }
        }
        Collections.sort(rows, BY_POSITION);
        if (distinctCategories(rows, false)) {
            // Distinct mode-layout ids are authoritative mapping.
            List<Node> mapped = new ArrayList<>();
            for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                    SettingsLabels.Category.OFF,
                    SettingsLabels.Category.AUTOMATIC,
                    SettingsLabels.Category.PROVIDER}) {
                for (Node r : rows) {
                    if (modeLayoutCategory(r) == c) mapped.add(r);
                }
            }
            if (mapped.size() == 3) return mapped;
        }
        return rows; // order mapping: Off, Automatic, Provider
    }

    private static boolean distinctCategories(List<Node> rows,
                                              boolean byLabel) {
        List<SettingsLabels.Category> seen = new ArrayList<>();
        for (Node r : rows) {
            SettingsLabels.Category c = byLabel
                    ? rowLabelCategory(r) : modeLayoutCategory(r);
            if (c == null || seen.contains(c)) return false;
            seen.add(c);
        }
        return seen.size() == 3;
    }

    /** Drop ancestor/descendant duplicates, keeping the mode-id row,
     *  else the smallest container. */
    private static List<Node> dedupeRows(List<Node> in) {
        List<Node> out = new ArrayList<>();
        for (Node n : in) {
            boolean dup = false;
            for (int i = 0; i < out.size(); i++) {
                Node o = out.get(i);
                if (isAncestor(o, n) || isAncestor(n, o)) {
                    Node keep = modeLayoutCategory(o) != null ? o
                            : modeLayoutCategory(n) != null ? n
                            : area(o) <= area(n) ? o : n;
                    out.set(i, keep);
                    dup = true;
                    break;
                }
            }
            if (!dup) out.add(n);
        }
        return out;
    }

    private static long area(Node n) {
        return (long) (n.right() - n.left()) * (n.bottom() - n.top());
    }

    private static boolean isAncestor(Node a, Node b) {
        for (Node p = b.parent(); p != null; p = p.parent()) {
            if (p == a) return true;
        }
        return false;
    }

    /** Exactly one option-label category inside a row subtree, else
     *  null (ambiguous rows are never tapped). */
    public static SettingsLabels.Category rowLabelCategory(Node row) {
        List<Node> sub = new ArrayList<>();
        flatten(row, sub, new int[]{400});
        SettingsLabels.Category found = null;
        for (Node n : sub) {
            if (n == row || n.editable()) continue;
            for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                    SettingsLabels.Category.OFF,
                    SettingsLabels.Category.AUTOMATIC,
                    SettingsLabels.Category.PROVIDER}) {
                if (SettingsLabels.matches(n.text(), c)) {
                    if (found != null && found != c) return null;
                    found = c;
                }
            }
        }
        return found;
    }

    private static Dialog buildRows(int window, List<Node> rows,
                                    Node editable, Node save) {
        Dialog d = new Dialog();
        d.window = window;
        d.options = rows;
        d.optionKind = OptionKind.ROW;
        d.editable = editable;
        d.save = save;
        d.byStructure = true;
        for (int i = 0; i < rows.size(); i++) {
            SettingsLabels.Category cat = modeLayoutCategory(rows.get(i));
            if (cat == null) cat = rowLabelCategory(rows.get(i));
            d.labelCategories.add(cat);
            if (cat != null && cat != Dialog.categoryForIndex(i)) {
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
            if (isRadioLike(n) || n.editable() || isPositiveButtonId(n)
                    || modeLayoutCategory(n) != null) {
                return true;
            }
        }
        return false;
    }

    // ---- step decisions (pure, tested) --------------------------------

    public enum TapMethod { RADIO_CLICK, ROW_CLICK, RADIO_GESTURE,
                            OPTION_ROW_CLICK, ROW_GESTURE_CENTRE,
                            ROW_GESTURE_LEFT }

    public static final int MAX_OPTION_ATTEMPTS = 6;

    /** Attempt 1..n: radio ACTION_CLICK, row-parent click, gesture at
     *  radio centre, then repeat. Caller re-reads the screen and checks
     *  the real radio's checked state after every attempt. */
    public static TapMethod tapMethod(int attempt) {
        return tapMethod(attempt, false);
    }

    /** Row-container options: ACTION_CLICK on the row itself, then a
     *  gesture at the row centre, then a gesture at the left radio
     *  area inside the row bounds; repeat. Caller re-reads and checks
     *  the Selected marker after every attempt. */
    public static TapMethod tapMethod(int attempt, boolean rowMode) {
        TapMethod[] order = rowMode
                ? new TapMethod[]{TapMethod.OPTION_ROW_CLICK,
                        TapMethod.ROW_GESTURE_CENTRE,
                        TapMethod.ROW_GESTURE_LEFT}
                : new TapMethod[]{TapMethod.RADIO_CLICK,
                        TapMethod.ROW_CLICK, TapMethod.RADIO_GESTURE};
        int i = Math.max(1, attempt) - 1;
        return order[i % order.length];
    }

    /** Left radio-area gesture point inside a row's bounds. */
    public static int rowGestureLeftX(Node row) {
        int w = row.right() - row.left();
        int inset = Math.max(24, Math.min(96, w / 12));
        return row.left() + inset;
    }

    public static int rowGestureY(Node row) {
        int h = row.bottom() - row.top();
        return row.top() + Math.min(h / 2, 110);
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
