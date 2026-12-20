package com.ibrahim.privatednstoggle;

/** Which option a toggle may select. The structural selection logic
 *  itself lives in DialogLogic (order mapping + real radio node);
 *  the old label-distance radio guessing was removed in v5.3 because
 *  multi-line rows put the radio centre too far from the label. */
public final class OptionSelection {
    private OptionSelection() {}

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
}
