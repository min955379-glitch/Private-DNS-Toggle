package com.ibrahim.privatednstoggle;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Intent;
import android.net.Network;
import java.util.concurrent.ConcurrentHashMap;

/** A single user-triggered or switch-triggered probe; never periodic. */
public class LatencyJobService extends JobService {
    private final ConcurrentHashMap<JobParameters, Boolean> running = new ConcurrentHashMap<>();
    @Override public boolean onStartJob(JobParameters params) {
        running.put(params, Boolean.TRUE);
        String host = params.getExtras().getString("host", "");
        String network = params.getExtras().getString("network", "");
        int generation = params.getExtras().getInt("generation", 0);
        new Thread(() -> {
            Network active = LatencyStore.activeNetwork(this);
            long ms = network.equals(LatencyStore.networkKey(active))
                    ? DnsOverTls.measure(this, host, active) : LatencyStore.NO_REPLY;
            if (!running.remove(params, Boolean.TRUE)) return;
            if (LatencyStore.publish(this, host, network, generation, ms)) {
                DnsWidget.updateAll(this);
                sendBroadcast(new Intent(LatencyStore.ACTION_UPDATED).setPackage(getPackageName()));
            }
            jobFinished(params, false);
        }, "pdt-dns-latency").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) {
        running.remove(params);
        return false;
    }
}
