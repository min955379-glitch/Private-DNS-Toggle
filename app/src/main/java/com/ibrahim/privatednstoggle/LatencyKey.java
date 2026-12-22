package com.ibrahim.privatednstoggle;

/** Reject completed measurements if either DNS settings or network changed. */
final class LatencyKey {
    private LatencyKey() { }
    static boolean matches(DnsState state, String host, String network, String currentNetwork) {
        return state != null && state.isOn()
                && DnsProfiles.normalizeHostname(state.specifier).equals(host)
                && network != null && !network.isEmpty() && network.equals(currentNetwork);
    }
    static boolean mayPublish(DnsState state, String host, String network,
                              String currentNetwork, int generation, int currentGeneration) {
        return generation == currentGeneration && matches(state, host, network, currentNetwork);
    }
}
