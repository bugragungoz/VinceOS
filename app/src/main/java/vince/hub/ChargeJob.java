package vince.hub;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Starts ChargeService when a charger is connected. Manifest receivers do not get ACTION_POWER_CONNECTED (Android 8+),
 * so this is a job with a charging constraint. Starting a foreground service from here needs a permission that Vince has as
 * a system app, or a short exemption from Shizuku.
 */
public class ChargeJob extends JobService {
    private static final int JOB_ID = 72;

    static boolean enabled(Context c) { return c.getSharedPreferences("charge", MODE_PRIVATE).getBoolean("on", false); }

    static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        s.cancel(JOB_ID);
        if (enabled(c)) s.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, ChargeJob.class))
                .setPeriodic(JobInfo.getMinPeriodMillis()).setRequiresCharging(true).setPersisted(true).build());
    }

    /** Call while the app is in front; no exemption is needed then. */
    static void startNow(Context c) {
        if (!enabled(c)) return;
        if (c.getSystemService(JobScheduler.class).getPendingJob(JOB_ID) == null) schedule(c);
        if (!ChargeService.running && ChargeService.pluggedIn(c)) launch(c);
    }

    private static void launch(Context c) {
        try { c.startForegroundService(new Intent(c, ChargeService.class)); }
        catch (IllegalStateException e) { /* ForegroundServiceStartNotAllowedException */ }
    }

    @Override public boolean onStartJob(JobParameters p) {
        if (!enabled(this) || ChargeService.running || !ChargeService.pluggedIn(this)) return false;
        BatteryJob.awaitShizuku(20, () -> Shell.run("cmd deviceidle tempwhitelist -d 20000 " + getPackageName(), output -> {
            if (enabled(this) && !ChargeService.running && ChargeService.pluggedIn(this)) launch(this);
            jobFinished(p, false);
        }));
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
