package vince.hub;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import java.io.IOException;

/** Updates the PhoneBlock list on unmetered networks. Scheduled only while an API key is set. */
public class PhoneBlockJob extends JobService {
    private static final int JOB_ID = 73;
    /** Checks twice a day; NumberReputation.update allows one request in 24 hours. */
    private static final long PERIOD_MS = 12 * 60 * 60 * 1000L;

    static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (Reputation.apiKey(c).isEmpty()) { s.cancel(JOB_ID); return; }
        s.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, PhoneBlockJob.class)).setPeriodic(PERIOD_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        String key = Reputation.apiKey(this);
        if (key.isEmpty()) return false;
        new Thread(() -> {
            boolean failed = false;
            try { Reputation.get(this).update(key, System.currentTimeMillis()); }
            catch (IOException | RuntimeException e) { failed = true; }
            if (Reputation.apiKey(this).isEmpty()) forget(); // removed while the update was running
            else Reputation.prefs(this).edit().putBoolean("failed", failed).apply();
            jobFinished(p, false);
        }, "phoneblock").start();
        return true;
    }

    private void forget() {
        try { Reputation.get(this).clear(); } catch (IOException e) { /* nothing stored */ }
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
