package com.ibrahim.privatednstoggle;

import java.util.Locale;

/** Pure-Java interpretation of Settings.Global private_dns_mode /
 *  private_dns_specifier values (no Android dependencies, unit-testable).
 *
 *  Android values: mode "off", "opportunistic" (Automatic), or "hostname"
 *  (Private DNS provider hostname, specifier holds the hostname). A missing
 *  mode means the platform default, which is Automatic/opportunistic. */
public final class DnsState {

    public enum Mode { OFF, AUTOMATIC, HOSTNAME, UNKNOWN }

    /** Target action the user asked for. */
    public enum Target { ON, AUTOMATIC, OFF }

    public static final String KEY_MODE = "private_dns_mode";
    public static final String KEY_SPECIFIER = "private_dns_specifier";
    public static final String VALUE_OFF = "off";
    public static final String VALUE_AUTOMATIC = "opportunistic";
    public static final String VALUE_HOSTNAME = "hostname";

    public final Mode mode;
    public final String specifier;    // trimmed, "" when absent
    public final String rawMode;      // exactly as Settings.Global held it
    public final String rawSpecifier;

    public DnsState(String rawMode, String rawSpecifier) {
        this.rawMode = rawMode;
        this.rawSpecifier = rawSpecifier;
        this.specifier = rawSpecifier == null ? "" : rawSpecifier.trim();
        if (rawMode == null || rawMode.trim().isEmpty()) {
            this.mode = Mode.AUTOMATIC; // platform default
        } else {
            String m = rawMode.trim().toLowerCase(Locale.ROOT);
            if (VALUE_OFF.equals(m)) this.mode = Mode.OFF;
            else if (VALUE_AUTOMATIC.equals(m) || "automatic".equals(m)) this.mode = Mode.AUTOMATIC;
            else if (VALUE_HOSTNAME.equals(m)) this.mode = Mode.HOSTNAME;
            else this.mode = Mode.UNKNOWN;
        }
    }

    /** True only when a designated provider hostname is actually set. */
    public boolean isOn() {
        return mode == Mode.HOSTNAME && !specifier.isEmpty();
    }

    public boolean isOff() { return mode == Mode.OFF; }

    public boolean isAutomatic() { return mode == Mode.AUTOMATIC; }

    public boolean matchesTarget(Target target, String wantHost) {
        if (target == Target.ON) {
            return isOn() && wantHost != null
                    && specifier.equalsIgnoreCase(wantHost.trim());
        }
        if (target == Target.AUTOMATIC) return isAutomatic();
        return isOff();
    }

    /** Convenience overload for boolean ON/OFF checks. */
    public boolean matchesTarget(boolean wantOn, String wantHost) {
        return matchesTarget(wantOn ? Target.ON : Target.OFF, wantHost);
    }

    public String describe() {
        return "mode=" + rawMode + " specifier=" + rawSpecifier
                + " interpreted=" + mode + " isOn=" + isOn();
    }

    public boolean verify(Target target, String wantHost) {
        return matchesTarget(target, wantHost);
    }

    public boolean verify(boolean wantOn, String wantHost) {
        return matchesTarget(wantOn, wantHost);
    }
}
