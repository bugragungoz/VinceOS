package vince.hub;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/** The full scan at the time the user chose, and a look at apps right after they are installed. */
public class AntivirusJob extends JobService {
    private static final int FULL_ID = 90, NEW_APPS_ID = 91;
    private static final String DAYS = "days", MINUTE = "minute", LAST_AUTO = "last_auto";

    static int days(Context c) { return MalwareScan.prefs(c).getInt(DAYS, ScanPlan.DEFAULT_DAYS); }
    static int minute(Context c) { return MalwareScan.prefs(c).getInt(MINUTE, ScanPlan.DEFAULT_MINUTE); }

    static void plan(Context c, int days, int minute) {
        MalwareScan.prefs(c).edit().putInt(DAYS, days).putInt(MINUTE, minute).apply();
        schedule(c);
    }

    static long next(Context c) {
        SharedPreferences p = MalwareScan.prefs(c);
        return ScanPlan.next(p.getLong(LAST_AUTO, 0), System.currentTimeMillis(), days(c), minute(c), ZoneId.systemDefault());
    }

    /** Also after a restart and when the clock changes, because Android forgets alarms or keeps the old time. */
    static void schedule(Context c) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent i = PendingIntent.getBroadcast(c, 0, new Intent(c, ScanAlarm.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (MalwareScan.automatic(c)) {
            // Otherwise Android may be up to an hour late.
            if (m.canScheduleExactAlarms()) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(c), i);
            else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(c), i);
        } else {
            m.cancel(i);
            for (int id : new int[]{FULL_ID, NEW_APPS_ID}) c.getSystemService(JobScheduler.class).cancel(id);
        }
    }

    /** With an almost empty battery Android starts the job once the phone is charged a little. */
    static void scan(Context c) {
        MalwareScan.prefs(c).edit().putLong(LAST_AUTO, System.currentTimeMillis()).apply();
        schedule(c);
        if (MalwareScan.automatic(c)) c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(FULL_ID,
                new ComponentName(c, AntivirusJob.class)).setRequiresBatteryNotLow(true).setPersisted(true).build());
    }

    static void newApps(Context c) {
        if (MalwareScan.automatic(c)) c.getSystemService(JobScheduler.class).schedule(
                new JobInfo.Builder(NEW_APPS_ID, new ComponentName(c, AntivirusJob.class)).setExpedited(true).build());
    }

    /** Main thread: the running job of each id. */
    private final Map<Integer, MalwareScan.Stop> stops = new HashMap<>();

    @Override public boolean onStartJob(JobParameters p) {
        MalwareScan.Stop stop = new MalwareScan.Stop();
        stops.put(p.getJobId(), stop);
        Runnable scan = () -> {
            // Android ended the job while it waited for Shizuku.
            if (stop.now) return;
            new Thread(() -> {
                try { if (p.getJobId() == FULL_ID) MalwareScan.allNow(this, stop); else MalwareScan.newAppsNow(this, stop); }
                catch (Exception e) { android.util.Log.w("Vince", "antivirus", e); }
                jobFinished(p, false);
            }, "antivirus").start();
        };
        // Only the files need Shizuku. Android shows every app's APK to Vince.
        if (p.getJobId() == FULL_ID) BatteryJob.awaitShizuku(20, scan); else scan.run();
        return true;
    }

    /** Android starts it again later. A scan that took too long goes on from there, unless it did not even get through the apps. */
    @Override public boolean onStopJob(JobParameters p) {
        MalwareScan.Stop stop = stops.get(p.getJobId());
        if (stop != null) stop.now = true;
        return p.getJobId() != FULL_ID || p.getStopReason() != JobParameters.STOP_REASON_TIMEOUT || MalwareScan.canContinue();
    }
}
