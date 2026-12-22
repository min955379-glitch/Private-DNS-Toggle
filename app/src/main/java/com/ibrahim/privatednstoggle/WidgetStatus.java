package com.ibrahim.privatednstoggle;

/** Maps the actual system DNS hostname to a display name, never to a saved selection. */
final class WidgetStatus {
    private WidgetStatus() { }

    static String activeProviderName(DnsState state, String[] names, String other) {
        if (state == null || !state.isOn()) return null;
        int index = DnsProfiles.indexOfHost(state.specifier);
        if (names == null || index < 0 || index >= names.length
                || names[index] == null || names[index].isEmpty()) return other;
        return names[index];
    }
}
