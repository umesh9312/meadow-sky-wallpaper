package com.buddyapps.meadowlive;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WeatherSyncJobService extends JobService {
    private static final int JOB_ID = 4201;
    private static final long PERIOD_MS = 45L * 60L * 1000L; // 45 minutes
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context appCtx = getApplicationContext();
        EXECUTOR.execute(() -> {
            OpenMeteoClient.fetchAndStore(appCtx);
            jobFinished(params, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    public static void schedule(Context ctx) {
        JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        for (JobInfo existing : js.getAllPendingJobs()) {
            if (existing.getId() == JOB_ID) {
                return;
            }
        }
        ComponentName cn = new ComponentName(ctx, WeatherSyncJobService.class);
        JobInfo info = new JobInfo.Builder(JOB_ID, cn)
                .setPeriodic(PERIOD_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build();
        js.schedule(info);
    }

    public static void syncNowAsync(Context ctx, final Runnable onDone) {
        final Context appCtx = ctx.getApplicationContext();
        EXECUTOR.execute(() -> {
            OpenMeteoClient.fetchAndStore(appCtx);
            if (onDone != null) {
                onDone.run();
            }
        });
    }
}
