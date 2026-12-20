package com.ibrahim.privatednstoggle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Pure-Java, structure-first Private DNS dialog logic (unit-testable).
 *
 *  v6.0 improvements:
 *  - Density-independent (dp) thresholds instead of hardcoded raw pixels so
 *    small 720p phones and large 1440p/large-font screens both work cleanly.
 *  - DNS-window safety guard: a random 3-radio dialog (e.g. Data Saver or
 *    Network Mode) is NEVER mistaken for the Private DNS dialog.
 *  - Supports all 3 targets: ON (provider hostname, index 2), AUTOMATIC
 *    (opportunistic, index 1), and OFF (index 0) via OptionSelection.
 *  - Expanded selected/not-selected markers (incl. Urdu, Chinese, Bengali,
 *    Persian, Arabic, Hindi).
 *  - Pure helpers for finding the Settings search button and search text box. */
public final class DialogLogic {
    private DialogLogic() {}

    public interface Node {
        String text();
        String viewId();
        String className();
        boolean checkable();
        boolean checked();
        boolean editable();
        boolean clickable();
        boolean enabled();
        boolean visibleToUser();  // tie-breaker ONLY, never a filter
        int left(); int top(); int right(); int bottom();
        int window();
        Node parent();
        List<Node> children();
    }

    private static int dp(int valueDp, float density) {
        float d = density > 0.5f ? density : 1.0f;
        return Math.round(valueDp * d);
    }

    public static boolean boundsVisible(Node n) {
        return n != null && n.right() > n.left() && n.bottom() > n.top();
    }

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

    /** True when the node itself or a nearby row container ancestor is clickable.
     *  Prevents gesture-tapping static ActionBar/Toolbar titles (e.g. "Network & internet"
     *  on Infinix HOT 10). */
    public static boolean hasClickableAncestor(Node n) {
        Node cur = n;
        for (int depth = 0; depth < 6 && cur != null; depth++) {
            if (cur.clickable()) return true;
            cur = cur.parent();
        }
        return false;
    }

    /** True when the node sits inside an ActionBar / Toolbar header. */
    public static boolean isToolbarNode(Node n) {
        Node cur = n;
        for (int depth = 0; depth < 4 && cur != null; depth++) {
            String cls = cur.className() == null ? "" : cur.className().toLowerCase(Locale.ROOT);
            String id = idSuffix(cur);
            if (cls.contains("toolbar") || cls.contains("actionbar")
                    || id.contains("toolbar") || id.contains("action_bar")
                    || id.equals("collapsing_toolbar")) {
                return true;
            }
            cur = cur.parent();
        }
        return false;
    }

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
        public List<Node> radios = new ArrayList<>();
        public List<Node> options = new ArrayList<>();
        public OptionKind optionKind = OptionKind.NONE;
        public Node editable;
        public Node save;
        public List<SettingsLabels.Category> labelCategories = new ArrayList<>();
        public boolean labelDisagreesWithOrder;
        public boolean byStructure;

        public boolean hasThreeRadios() { return radios.size() == 3; }
        public boolean hasThreeOptions() { return options.size() == 3; }
        public boolean rowMode() { return optionKind == OptionKind.ROW; }

        public static SettingsLabels.Category categoryForIndex(int i) {
            switch (i) {
                case 0: return SettingsLabels.Category.OFF;
                case 1: return SettingsLabels.Category.AUTOMATIC;
                default: return SettingsLabels.Category.PROVIDER;
            }
        }

        public int targetIndex(DnsState.Target target) {
            return OptionSelection.targetIndex(target);
        }

        public int targetIndex(boolean wantOn) {
            return targetIndex(wantOn ? DnsState.Target.ON : DnsState.Target.OFF);
        }

        public Node targetRadio(boolean wantOn) {
            return hasThreeRadios() ? radios.get(targetIndex(wantOn)) : null;
        }

        public Node targetOption(DnsState.Target target) {
            return hasThreeOptions() ? options.get(targetIndex(target)) : null;
        }

        public Node targetOption(boolean wantOn) {
            return targetOption(wantOn ? DnsState.Target.ON : DnsState.Target.OFF);
        }

        public boolean optionSelected(int i) {
            if (i < 0 || i >= options.size()) return false;
            Node n = options.get(i);
            if (optionKind == OptionKind.RADIO) return n.checked();
            Boolean marker = rowSelectedState(n);
            if (marker != null) return marker;
            if (i == 2 && editable != null && editable.enabled()
                    && checkedIndex() < 0) return true;
            return false;
        }

        public boolean selectionKnown() {
            if (optionKind == OptionKind.RADIO) return hasThreeOptions();
            for (Node n : options) {
                if (rowSelectedState(n) != null) return true;
            }
            return editable != null && editable.enabled();
        }

        public boolean targetChecked(DnsState.Target target) {
            return hasThreeOptions() && optionSelected(targetIndex(target));
        }

        public boolean targetChecked(boolean wantOn) {
            return targetChecked(wantOn ? DnsState.Target.ON : DnsState.Target.OFF);
        }

        public int checkedIndex() {
            for (int i = 0; i < options.size(); i++) {
                Node n = options.get(i);
                boolean sel = optionKind == OptionKind.RADIO
                        ? n.checked()
                        : Boolean.TRUE.equals(rowSelectedState(n));
                if (sel) return i;
            }
            return -1;
        }
    }

    private static final Comparator<Node> BY_POSITION =
            (a, b) -> a.top() != b.top()
                    ? Integer.compare(a.top(), b.top())
                    : Integer.compare(a.left(), b.left());

    /** Default density=1.0f overload for unit tests that pass logical coordinates. */
    public static Dialog detect(List<Node> roots) {
        return detect(roots, 1.0f);
    }

    /** Detect the Private DNS dialog/page by structure AND DNS safety guard.
     *  Never matches an unrelated 3-radio dialog in Settings. */
    public static Dialog detect(List<Node> roots, float density) {
        List<Node> all = flatten(roots);
        List<Integer> windows = new ArrayList<>();
        for (Node n : all) {
            if (!windows.contains(n.window())) windows.add(n.window());
        }
        int maxEditH = dp(200, density);
        Dialog fallback = null;
        for (int w : windows) {
            List<Node> windowNodes = new ArrayList<>();
            List<Node> radios = new ArrayList<>();
            Node editable = null;
            for (Node n : all) {
                if (n.window() != w || !boundsVisible(n)) continue;
                windowNodes.add(n);
                if (isRadioLike(n)) radios.add(n);
                if (n.editable() && !SettingsLabels.isSearchViewId(n.viewId())
                        && (n.bottom() - n.top()) <= maxEditH
                        && (editable == null
                            || editableScore(n) > editableScore(editable))) {
                    editable = n;
                }
            }
            if (!looksLikePrivateDnsWindow(windowNodes, editable != null)) {
                continue;
            }
            Collections.sort(radios, BY_POSITION);
            Node save = findSave(all, w, density);
            if (radios.size() == 3) {
                return build(w, radios, editable, save, true);
            }
            if (radios.size() > 3) {
                List<Node> filtered = filterThreeDnsRadios(radios);
                if (filtered.size() == 3) {
                    return build(w, filtered, editable, save, true);
                }
            }
            List<Node> rows = optionRows(all, w, editable != null,
                    save != null, density);
            if (rows.size() == 3) {
                return buildRows(w, rows, editable, save);
            }
            if (fallback == null && editable != null && save != null) {
                fallback = build(w, radios, editable, save, false);
            }
        }
        return fallback;
    }

    /** When a full-screen OEM Private DNS page contains extra checkable widgets
     *  besides the 3 DNS options, pick the unique OFF / AUTOMATIC / PROVIDER trio. */
    private static List<Node> filterThreeDnsRadios(List<Node> radios) {
        Node off = null, auto = null, prov = null;
        for (Node r : radios) {
            SettingsLabels.Category cat = labelCategoryOf(r);
            if (cat == SettingsLabels.Category.OFF) {
                if (off != null) return Collections.emptyList();
                off = r;
            } else if (cat == SettingsLabels.Category.AUTOMATIC) {
                if (auto != null) return Collections.emptyList();
                auto = r;
            } else if (cat == SettingsLabels.Category.PROVIDER) {
                if (prov != null) return Collections.emptyList();
                prov = r;
            }
        }
        if (off == null || auto == null || prov == null) {
            return Collections.emptyList();
        }
        List<Node> out = new ArrayList<>(3);
        out.add(off);
        out.add(auto);
        out.add(prov);
        return out;
    }

    /** Safety check: ensures we never click Save on an unrelated Settings
     *  dialog (e.g. a 3-radio "Data saver" or "Network mode" popup). */
    public static boolean looksLikePrivateDnsWindow(List<Node> windowNodes,
                                                    boolean hasEditable) {
        int optionLabelHits = 0;
        boolean sawOff = false, sawAuto = false, sawProvider = false;
        for (Node n : windowNodes) {
            String id = idSuffix(n);
            if (id.contains("private_dns") || id.contains("privatedns")) {
                return true;
            }
            if (modeLayoutCategory(n) != null) return true;
            String t = n.text();
            if (t == null || t.trim().isEmpty()) continue;
            if (SettingsLabels.isPrivateDnsRow(t)
                    || SettingsLabels.matches(t, SettingsLabels.Category.PRIVATE_DNS)) {
                return true;
            }
            String norm = SettingsLabels.normalize(t);
            if (norm.contains("private dns") || norm.contains("dns provider")
                    || norm.contains("dns hostname") || norm.contains("designated private dns")
                    || norm.contains("specified private dns") || norm.contains("configure private dns")
                    || norm.contains("نجی dns") || norm.contains("پرائیویٹ dns")
                    || norm.contains("私人 dns") || norm.contains("私人dns")
                    || norm.contains("dns الخاص") || norm.contains("निजी dns")
                    || norm.contains("özel dns") || norm.contains("частный dns")
                    || norm.contains("dns pribadi") || norm.contains("dns privado")
                    || norm.contains("dns privé") || norm.contains("privates dns")
                    || norm.contains("dns خصوصی") || norm.contains("প্রাইভেট dns")
                    || norm.contains("プライベート dns") || norm.contains("프라이빗 dns")) {
                return true;
            }
            if (SettingsLabels.matches(t, SettingsLabels.Category.PROVIDER)) {
                sawProvider = true;
            } else if (SettingsLabels.matches(t, SettingsLabels.Category.AUTOMATIC)) {
                sawAuto = true;
            } else if (SettingsLabels.matches(t, SettingsLabels.Category.OFF)) {
                sawOff = true;
            }
        }
        if (sawOff) optionLabelHits++;
        if (sawAuto) optionLabelHits++;
        if (sawProvider) optionLabelHits++;
        return sawProvider || optionLabelHits >= 2
                || (hasEditable && optionLabelHits >= 1);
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
        d.optionKind = radios.size() == 3 ? OptionKind.RADIO : OptionKind.NONE;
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

    /** Selected / Not selected marker in row text/contentDescription across languages. */
    public static Boolean selectedMarker(Node row) {
        String t = row == null ? null : row.text();
        if (t == null) return null;
        String n = " " + SettingsLabels.normalize(t) + " ";
        // Negative phrases MUST be checked and removed before positive ones.
        String[] notSel = {
            " not selected ", " unselected ", " not checked ", " unchecked ",
            " منتخب نہیں ", " غیر منتخب ",
            " غير محدد ",
            " चयनित नहीं ", " अचयनित ",
            " 未选择 ", " 未選取 ", " 未选中 ",
            " অনির্বাচিত ",
            " انتخاب نشده ",
            " nicht ausgewählt ",
            " no seleccionado ",
            " non sélectionné ",
            " não selecionado ",
            " tidak dipilih ",
            " seçili değil ",
            " не выбран", " не выбрано"
        };
        boolean sawNot = false;
        for (String m : notSel) {
            if (n.contains(m)) { sawNot = true; n = n.replace(m, " "); }
        }
        String[] sel = {
            " selected ", " checked ",
            " منتخب ",
            " محدد ",
            " चयनित ",
            " 已选择 ", " 已選取 ", " 已选中 ",
            " নির্বাচিত ",
            " انتخاب شده ",
            " ausgewählt ",
            " seleccionado ",
            " sélectionné ",
            " selecionado ",
            " terpilih ",
            " seçili ",
            " выбран", " выбрано"
        };
        for (String m : sel) if (n.contains(m)) return Boolean.TRUE;
        return sawNot ? Boolean.FALSE : null;
    }

    public static SettingsLabels.Category modeLayoutCategory(Node n) {
        String id = idSuffix(n);
        if (!id.contains("private_dns") && !id.contains("privatedns")) {
            return null;
        }
        if (id.contains("_off") || id.endsWith("off") || id.contains("mode_off")) {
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

    public static List<Node> optionRows(List<Node> all, int window,
                                        boolean hasEditable, boolean hasSave) {
        return optionRows(all, window, hasEditable, hasSave, 1.0f);
    }

    /** Selected state of a custom row container: checks the row's own text
     *  marker first, then any descendant checkable indicator or marker. */
    public static Boolean rowSelectedState(Node row) {
        if (row == null) return null;
        Boolean own = selectedMarker(row);
        if (own != null) return own;
        if (row.checkable()) return row.checked();
        List<Node> sub = new ArrayList<>();
        flatten(row, sub, new int[]{200});
        Boolean sawMarkerFalse = null;
        for (Node n : sub) {
            if (n == row || n.editable()) continue;
            if (n.checkable()) return n.checked();
            Boolean m = selectedMarker(n);
            if (Boolean.TRUE.equals(m)) return Boolean.TRUE;
            if (Boolean.FALSE.equals(m)) sawMarkerFalse = Boolean.FALSE;
        }
        return sawMarkerFalse;
    }

    public static List<Node> optionRows(List<Node> all, int window,
                                        boolean hasEditable, boolean hasSave,
                                        float density) {
        int minH = dp(24, density);
        int maxH = dp(340, density); // generous for large-font multi-line rows
        int minW = dp(120, density);
        List<Node> byId = new ArrayList<>();
        List<Node> byLabelWithMarker = new ArrayList<>();
        List<Node> byLabelPlain = new ArrayList<>();
        for (Node n : all) {
            if (n.window() != window || !boundsVisible(n)
                    || !n.clickable() || !n.enabled() || n.editable()
                    || isRadioLike(n) || isButtonLike(n)
                    || isPositiveButtonId(n) || isNegativeButtonId(n)) {
                continue;
            }
            int h = n.bottom() - n.top(), wdt = n.right() - n.left();
            if (h < minH || h > maxH || wdt < minW) continue;
            if (!n.checkable() && modeLayoutCategory(n) != null) {
                byId.add(n);
                continue;
            }
            SettingsLabels.Category lblCat = rowLabelCategory(n);
            if (lblCat == null) continue;
            if (hasEditable && hasSave && rowSelectedState(n) != null && !n.checkable()) {
                byLabelWithMarker.add(n);
            }
            // Fallback for OEMs (e.g. XOS/HiOS/ColorOS/MIUI/EMUI) that hide the
            // hostname EditText when Off/Auto is selected or omit text markers.
            if (hasSave) {
                byLabelPlain.add(n);
            }
        }
        List<Node> rows = dedupeRows(byId);
        if (rows.size() != 3) {
            List<Node> labelled = dedupeRows(byLabelWithMarker);
            if (labelled.size() == 3 && distinctCategories(labelled, true)) {
                rows = labelled;
            } else {
                List<Node> plain = dedupeRows(byLabelPlain);
                if (plain.size() == 3 && distinctCategories(plain, true)) {
                    rows = plain;
                } else if (rows.size() != 3) {
                    return new ArrayList<>();
                }
            }
        }
        Collections.sort(rows, BY_POSITION);
        if (distinctCategories(rows, false)) {
            return orderByCategory(rows, false);
        }
        if (distinctCategories(rows, true)) {
            return orderByCategory(rows, true);
        }
        return rows;
    }

    private static List<Node> orderByCategory(List<Node> rows, boolean byLabel) {
        List<Node> mapped = new ArrayList<>();
        for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                SettingsLabels.Category.OFF,
                SettingsLabels.Category.AUTOMATIC,
                SettingsLabels.Category.PROVIDER}) {
            for (Node r : rows) {
                SettingsLabels.Category cat = byLabel
                        ? rowLabelCategory(r) : modeLayoutCategory(r);
                if (cat == c) mapped.add(r);
            }
        }
        return mapped.size() == 3 ? mapped : rows;
    }

    private static boolean distinctCategories(List<Node> rows, boolean byLabel) {
        List<SettingsLabels.Category> seen = new ArrayList<>();
        for (Node r : rows) {
            SettingsLabels.Category c = byLabel
                    ? rowLabelCategory(r) : modeLayoutCategory(r);
            if (c == null || seen.contains(c)) return false;
            seen.add(c);
        }
        return seen.size() == 3;
    }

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

    public static SettingsLabels.Category rowLabelCategory(Node row) {
        if (row == null) return null;
        if (!row.editable()) {
            for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                    SettingsLabels.Category.OFF,
                    SettingsLabels.Category.AUTOMATIC,
                    SettingsLabels.Category.PROVIDER}) {
                if (SettingsLabels.matches(row.text(), c)) return c;
            }
        }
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
            SettingsLabels.Category byId = SettingsLabels.classifyViewId(n.viewId());
            if (byId == SettingsLabels.Category.OFF
                    || byId == SettingsLabels.Category.AUTOMATIC
                    || byId == SettingsLabels.Category.PROVIDER) return byId;
        }
        return null;
    }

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

    public static Node findSave(List<Node> all, int window) {
        return findSave(all, window, 1.0f);
    }

    public static Node findSave(List<Node> all, int window, float density) {
        Node byId = null, byLabel = null, byClickableText = null, rightmost = null;
        List<Node> buttons = new ArrayList<>();
        int alignTol = dp(40, density);
        for (Node n : all) {
            if (n.window() != window || !boundsVisible(n) || !n.enabled()) continue;
            if (n.editable() || n.checkable()) continue;
            boolean button = isButtonLike(n);
            if (button) buttons.add(n);
            if (isNegativeButtonId(n)) continue;
            if (!button && !n.clickable()) continue;
            if (isPositiveButtonId(n)) {
                if (byId == null || (n.visibleToUser() && !byId.visibleToUser())) byId = n;
                continue;
            }
            if (button && SettingsLabels.matches(n.text(), SettingsLabels.Category.SAVE)) {
                if (byLabel == null || (n.visibleToUser() && !byLabel.visibleToUser())) byLabel = n;
                continue;
            }
            if (!button && n.clickable()
                    && SettingsLabels.matches(n.text(), SettingsLabels.Category.SAVE)) {
                if (byClickableText == null
                        || (n.visibleToUser() && !byClickableText.visibleToUser())) {
                    byClickableText = n;
                }
                continue;
            }
            if (button && !SettingsLabels.matches(n.text(), SettingsLabels.Category.OFF)) {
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
        if (byClickableText != null) return byClickableText;
        if (rightmost != null) {
            for (Node b : buttons) {
                if (b != rightmost && b.right() <= rightmost.left() + dp(8, density)
                        && Math.abs(b.bottom() - rightmost.bottom()) <= alignTol) {
                    return rightmost;
                }
            }
        }
        return null;
    }

    /** Find the Settings search trigger button/bar before typing keywords. */
    public static Node findSearchTrigger(List<Node> roots) {
        for (Node n : flatten(roots)) {
            if (!boundsVisible(n) || !n.enabled()) continue;
            if (n.editable() && (SettingsLabels.isSearchViewId(n.viewId())
                    || SettingsLabels.isSearchTriggerText(n.text()))) {
                return n;
            }
            if (n.clickable() && (SettingsLabels.isSearchViewId(n.viewId())
                    || SettingsLabels.isSearchTriggerText(n.text()))) {
                return n;
            }
        }
        return null;
    }

    /** Find the editable search input box once Settings search is open. */
    public static Node findSearchField(List<Node> roots) {
        Node fallback = null;
        for (Node n : flatten(roots)) {
            if (!boundsVisible(n) || !n.editable() || !n.enabled()) continue;
            if (SettingsLabels.isSearchViewId(n.viewId())) return n;
            if (SettingsLabels.isSearchTriggerText(n.text())) return n;
            if (fallback == null) fallback = n;
        }
        return fallback;
    }

    public static boolean isInsideDialog(List<Node> roots, Node candidate) {
        return isInsideDialog(roots, candidate, 1.0f);
    }

    public static boolean isInsideDialog(List<Node> roots, Node candidate, float density) {
        if (candidate == null) return true;
        if (detect(roots, density) != null) return true;
        for (Node n : flatten(roots)) {
            if (n.window() != candidate.window() || !boundsVisible(n)) continue;
            if (isRadioLike(n)
                    || (n.editable() && !SettingsLabels.isSearchViewId(n.viewId()))
                    || isPositiveButtonId(n)
                    || modeLayoutCategory(n) != null) {
                return true;
            }
        }
        return false;
    }

    public enum TapMethod {
        RADIO_CLICK, ROW_CLICK, RADIO_GESTURE,
        OPTION_ROW_CLICK, ROW_GESTURE_CENTRE, ROW_GESTURE_LEFT
    }

    public static final int MAX_OPTION_ATTEMPTS = 6;

    public static TapMethod tapMethod(int attempt) {
        return tapMethod(attempt, false);
    }

    public static TapMethod tapMethod(int attempt, boolean rowMode) {
        TapMethod[] order = rowMode
                ? new TapMethod[]{TapMethod.OPTION_ROW_CLICK,
                        TapMethod.ROW_GESTURE_CENTRE, TapMethod.ROW_GESTURE_LEFT}
                : new TapMethod[]{TapMethod.RADIO_CLICK,
                        TapMethod.ROW_CLICK, TapMethod.RADIO_GESTURE};
        int i = Math.max(1, attempt) - 1;
        return order[i % order.length];
    }

    public static int rowGestureLeftX(Node row) {
        return rowGestureLeftX(row, 1.0f);
    }

    public static int rowGestureLeftX(Node row, float density) {
        int w = row.right() - row.left();
        int inset = Math.max(dp(12, density), Math.min(dp(36, density), w / 12));
        return row.left() + inset;
    }

    public static int rowGestureY(Node row) {
        return rowGestureY(row, 1.0f);
    }

    public static int rowGestureY(Node row, float density) {
        int h = row.bottom() - row.top();
        return row.top() + Math.min(h / 2, dp(44, density));
    }

    public static boolean shouldRetryOption(int attemptsDone) {
        return attemptsDone < MAX_OPTION_ATTEMPTS;
    }

    public enum FieldAction { WAIT_ENABLED, SKIP_ALREADY_SET, TYPE, NO_FIELD }

    public static FieldAction fieldAction(Node field, String hint, String wantHost) {
        if (field == null) return FieldAction.NO_FIELD;
        if (!field.enabled()) return FieldAction.WAIT_ENABLED;
        if (DebugLog.hostTextMatches(field.text(), hint, wantHost)) {
            return FieldAction.SKIP_ALREADY_SET;
        }
        return FieldAction.TYPE;
    }

    public enum SaveAction {
        TAP_SAVE, HIDE_KEYBOARD_THEN_REREAD, SCROLL_THEN_REREAD, STOP_SAVE_NOT_FOUND
    }

    public static final int MAX_SAVE_SEARCHES = 4;

    public static SaveAction saveAction(Node save, boolean keyboardLikely, int searchesDone) {
        if (save != null && boundsVisible(save)) {
            if (keyboardLikely && !save.visibleToUser() && searchesDone == 0) {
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
