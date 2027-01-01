package vince.hub;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.os.Handler;
import android.os.Looper;

/** Runs after the screen has been off for about half an hour and takes a few seconds. */
public class BatteryJob extends JobService {
    private JobParameters running;

    @Override public boolean onStartJob(JobParameters p) {
        running = p;
        // Android ends it when the phone is used again. Then no app may be stopped any more.
        awaitShizuku(20, () -> { if (running == p) BatteryGuard.repair(this, () -> running == p, read -> jobFinished(p, false)); });
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { running = null; return false; }

    /** After a cold start Shizuku connects a few hundred ms later. */
    static void awaitShizuku(int tries, Runnable task) {
        if (tries == 0 || Shell.shizukuGranted()) task.run();
        else new Handler(Looper.getMainLooper()).postDelayed(() -> awaitShizuku(tries - 1, task), 500);
    }
}
