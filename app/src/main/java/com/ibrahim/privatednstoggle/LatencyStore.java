package com.ibrahim.privatednstoggle;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.PersistableBundle;
import android.os.Handler;
import android.os.Looper;

/** One-shot, generation-guarded probe state shared by the screen and widgets. */
final class LatencyStore {
    private static volatile Runnable listener;
    static void setListener(Runnable callback) { listener = callback; }
    static void notifyUpdated() {
        Runnable callback = listener;
        if (callback != null) new Handler(Looper.getMainLooper()).post(callback);
    }
    static final long PENDING = -2, NO_REPLY = -1;
    static final int JOB_ID = 6102;
    private static final String FILE = "dns_latency";
    private LatencyStore() { }

    static Network activeNetwork(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        return cm == null ? null : cm.getActiveNetwork();
    }
    static String networkKey(Network n) { return n == null ? "" : n.toString(); }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    static synchronized void request(Context c, boolean force) {
        DnsState state = DnsController.readState(c);
        SharedPreferences p = prefs(c);
        Network net = activeNetwork(c);
        String host = state.isOn() ? DnsProfiles.normalizeHostname(state.specifier) : "";
        String network = state.isOn() ? networkKey(net) : "";
        boolean changed = !host.equals(p.getString("host", ""))
                || !network.equals(p.getString("network", ""));
        JobScheduler scheduler = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (!force && !changed) {
            // Recover a pending marker left behind if Android removed/killed its job.
            if (host.isEmpty() || network.isEmpty() || p.getLong("ms", PENDING) != PENDING
                    || scheduler == null || scheduler.getPendingJob(JOB_ID) != null) return;
        }
        int generation = p.getInt("generation", 0) + 1;
        p.edit().putString("host", host).putString("network", network)
                .putLong("ms", host.isEmpty() ? PENDING : net == null ? NO_REPLY : PENDING)
                .putInt("generation", generation).apply();
        if (scheduler != null) scheduler.cancel(JOB_ID);
        if (host.isEmpty() || net == null) return;
        if (scheduler == null) {
            p.edit().putLong("ms", NO_REPLY).apply();
            return;
        }
        PersistableBundle extras = new PersistableBundle();
        extras.putString("host", host); extras.putString("network", network);
        extras.putInt("generation", generation);
        try {
            int result = scheduler.schedule(new JobInfo.Builder(JOB_ID,
                    new ComponentName(c, LatencyJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setOverrideDeadline(0)
                    .setExtras(extras).build());
            if (result != JobScheduler.RESULT_SUCCESS) p.edit().putLong("ms", NO_REPLY).apply();
        } catch (RuntimeException e) {
            p.edit().putLong("ms", NO_REPLY).apply();
        }
    }

    static synchronized long read(Context c, DnsState state) {
        if (!state.isOn()) return PENDING;
        SharedPreferences p = prefs(c);
        String network = networkKey(activeNetwork(c));
        if (network.isEmpty() && p.getString("network", "").isEmpty()
                && DnsProfiles.normalizeHostname(state.specifier).equals(p.getString("host", ""))) {
            return NO_REPLY;
        }
        if (!LatencyKey.matches(state, p.getString("host", ""), p.getString("network", ""), network))
            return PENDING;
        return p.getLong("ms", PENDING);
    }

    static synchronized boolean publish(Context c, String host, String network, int generation, long ms) {
        SharedPreferences p = prefs(c);
        DnsState state = DnsController.readState(c);
        if (!LatencyKey.mayPublish(state, host, network, networkKey(activeNetwork(c)),
                generation, p.getInt("generation", 0))) return false;
        p.edit().putLong("ms", ms < 0 ? NO_REPLY : ms).apply();
        return true;
    }
}
