package com.ibrahim.privatednstoggle;

/** Which Private DNS dialog option a toggle may select (used by DialogLogic). */
public final class OptionSelection {
    private OptionSelection() {}

    public static SettingsLabels.Category targetCategory(DnsState.Target target) {
        if (target == DnsState.Target.ON) return SettingsLabels.Category.PROVIDER;
        if (target == DnsState.Target.AUTOMATIC) return SettingsLabels.Category.AUTOMATIC;
        return SettingsLabels.Category.OFF;
    }

    public static SettingsLabels.Category targetCategory(boolean wantOn) {
        return targetCategory(wantOn ? DnsState.Target.ON : DnsState.Target.OFF);
    }

    public static int targetIndex(DnsState.Target target) {
        if (target == DnsState.Target.ON) return 2;
        if (target == DnsState.Target.AUTOMATIC) return 1;
        return 0;
    }

    public static boolean isForbidden(DnsState.Target target,
                                      SettingsLabels.Category c) {
        if (c == null) return true;
        return c != targetCategory(target);
    }

    public static boolean isForbidden(boolean wantOn,
                                      SettingsLabels.Category c) {
        return isForbidden(wantOn ? DnsState.Target.ON : DnsState.Target.OFF, c);
    }
}
