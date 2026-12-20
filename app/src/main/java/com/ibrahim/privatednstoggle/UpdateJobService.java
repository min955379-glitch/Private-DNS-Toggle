package com.ibrahim.privatednstoggle;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Periodic background update checker using built-in JobScheduler (API 26+,
 *  zero extra libraries or notification permissions). When Auto-update is ON,
 *  checks GitHub Releases every 12 hours, downloads & verifies any newer APK,
 *  and starts PackageInstaller automatically. */
public class UpdateJobService extends JobService {

    public static final int JOB_ID = 6001;
    public static final long INTERVAL_MS = 12L * 60L * 60L * 1000L;

    private volatile boolean stopped;

    public static void syncSchedule(Context c) {
        if (c == null) return;
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (!Prefs.autoUpdateEnabled(c)) {
            js.cancel(JOB_ID);
            return;
        }
        // Avoid re-scheduling if the periodic job is already registered.
        for (JobInfo existing : js.getAllPendingJobs()) {
            if (existing.getId() == JOB_ID) return;
        }
        JobInfo job = new JobInfo.Builder(
                JOB_ID,
                new ComponentName(c, UpdateJobService.class))
                .setPeriodic(INTERVAL_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true)
                .setPersisted(false)
                .build();
        try {
            js.schedule(job);
        } catch (Exception ignored) {}
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        stopped = false;
        final Context app = getApplicationContext();
        if (!Prefs.autoUpdateEnabled(app)) {
            return false;
        }
        new Thread(() -> {
            boolean retry = false;
            try {
                Updater.BgResult r = Updater.checkAndAutoUpdateInBackground(app);
                retry = (r == Updater.BgResult.RETRY_LATER) && !stopped;
            } catch (Exception ignored) {
                retry = false;
            } finally {
                jobFinished(params, retry);
            }
        }, "pdt-update-job").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        stopped = true;
        return true;
    }
}
