package com.ibrahim.privatednstoggle;

import java.util.List;

/** Pure-Java option/radio association logic (unit-testable, no Android).
 *
 *  Root-cause guard for the v5.1 Samsung regression: a Private DNS dialog
 *  contains THREE radios in one subtree. Picking the "first" checkable in a
 *  parent subtree, or the "nearest" checkable to a label, can read/tap the
 *  Automatic (or Off) radio while believing it is the provider radio — so
 *  Turn ON never selected the third option and the hostname field stayed
 *  disabled. Here a radio is associated with a label only when it belongs
 *  to that label's row band and is not closer to another option's label;
 *  ambiguity returns -1 and the caller must stop without tapping. */
public final class OptionSelection {
    private OptionSelection() {}

    public static final class Box {
        public final int top, bottom;
        public Box(int top, int bottom) { this.top = top; this.bottom = bottom; }
        public int centerY() { return (top + bottom) / 2; }
        public int height() { return Math.max(0, bottom - top); }
        public boolean overlaps(Box o) { return top < o.bottom && o.top < bottom; }
    }

    public static final class Label {
        public final SettingsLabels.Category category;
        public final Box box;
        public Label(SettingsLabels.Category c, Box b) { category = c; box = b; }
    }

    /** The only option Turn ON / Turn OFF may ever select. */
    public static SettingsLabels.Category targetCategory(boolean wantOn) {
        return wantOn ? SettingsLabels.Category.PROVIDER
                      : SettingsLabels.Category.OFF;
    }

    /** True if tapping this category would violate the requested toggle.
     *  Automatic is forbidden for both directions. */
    public static boolean isForbidden(boolean wantOn,
                                      SettingsLabels.Category c) {
        if (c == null) return true;
        return c != targetCategory(wantOn);
    }

    private static int score(Box label, Box radio) {
        int d = Math.abs(label.centerY() - radio.centerY());
        return label.overlaps(radio) ? d : d + 100_000;
    }

    /** Index of the radio belonging to labels[targetIndex], or -1 when no
     *  radio clearly belongs to it (none in its row band, a tie, or the
     *  best radio is closer to a different option's label). Structural
     *  containment (single-radio row) is handled by the caller first; this
     *  is the row-band fallback and it never guesses across rows. */
    public static int chooseRadio(List<Label> labels, int targetIndex,
                                  List<Box> radios) {
        if (labels == null || radios == null || radios.isEmpty()
                || targetIndex < 0 || targetIndex >= labels.size()) return -1;
        Box target = labels.get(targetIndex).box;
        int best = -1, bestScore = Integer.MAX_VALUE, secondScore = Integer.MAX_VALUE;
        for (int i = 0; i < radios.size(); i++) {
            Box r = radios.get(i);
            // Must share the label's row band (overlap, or within one
            // label/radio height) — never a radio from another row.
            int d = Math.abs(target.centerY() - r.centerY());
            int band = Math.max(target.height(), r.height());
            if (!target.overlaps(r) && d > band) continue;
            int s = score(target, r);
            if (s < bestScore) { secondScore = bestScore; bestScore = s; best = i; }
            else if (s < secondScore) { secondScore = s; }
        }
        if (best < 0 || bestScore == secondScore) return -1; // none / tie
        // The chosen radio must not belong more clearly to another label.
        Box chosen = radios.get(best);
        for (int i = 0; i < labels.size(); i++) {
            if (i == targetIndex) continue;
            if (score(labels.get(i).box, chosen) < bestScore) return -1;
        }
        return best;
    }

    /** Tap-method order for retry attempt 1..n (caller re-reads the screen
     *  fresh before every attempt): radio click, row click, parent click,
     *  gesture on radio centre, gesture on row centre, gesture on label. */
    public enum TapMethod { RADIO_CLICK, ROW_CLICK, PARENT_CLICK,
                            RADIO_GESTURE, ROW_GESTURE, LABEL_GESTURE }

    public static TapMethod tapMethod(int attempt) {
        TapMethod[] order = TapMethod.values();
        int i = Math.max(1, attempt) - 1;
        return order[Math.min(i, order.length - 1)];
    }
}
