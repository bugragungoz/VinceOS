package vince.hub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Periodic checks: system files, apps with the system key and new root certificates while the fraud guard is on, radios left on without a connection, and the watcher process. */
public class SecurityJob extends JobService {
    static final String WIFI = "wifi_off", BLUETOOTH = "bluetooth_off";
    private static final int FILES_ID = 74, WATCH_ID = 75, RADIO_ID = 76, WATCHER_ID = 77, READERS_ID = 78, NOTIFICATION = 73;
    private static final String CHANNEL = "security", KNOWN = "known";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("security", MODE_PRIVATE); }

    static void set(Context c, String key, boolean on) {
        SharedPreferences.Editor e = prefs(c).edit().putBoolean(key, on);
        e.remove("idle_" + key);
        e.apply();
        schedule(c);
    }

    static void schedule(Context c) {
        SharedPreferences p = prefs(c);
        plan(c, FILES_ID, true, 7 * 24 * 60 * 60 * 1000L);
        plan(c, WATCH_ID, WatcherClient.guard(c), 6 * 60 * 60 * 1000L);
        plan(c, RADIO_ID, p.getBoolean(WIFI, false) || p.getBoolean(BLUETOOTH, false), JobInfo.getMinPeriodMillis());
        plan(c, WATCHER_ID, WatcherClient.swipe(c) || WatcherClient.lock(c) || WatcherClient.guard(c) || MalwareScan.automatic(c), JobInfo.getMinPeriodMillis());
        if (!WatcherClient.guard(c)) for (int i = 0; i < 2; i++) c.getSystemService(JobScheduler.class).cancel(READERS_ID + i);
        else if (c.getSystemService(JobScheduler.class).getPendingJob(READERS_ID) == null
                && c.getSystemService(JobScheduler.class).getPendingJob(READERS_ID + 1) == null) observeReaders(c, READERS_ID);
    }

    /** Wakes Vince when a notification listener or accessibility service is switched on. Runs once, so each run plans the next under the other id. */
    private static void observeReaders(Context c, int id) {
        JobInfo.Builder b = new JobInfo.Builder(id, new ComponentName(c, SecurityJob.class)).setTriggerContentUpdateDelay(0).setTriggerContentMaxDelay(500);
        for (Guard g : Guard.values()) if (g.setting != null) b.addTriggerContentUri(new JobInfo.TriggerContentUri(Settings.Secure.getUriFor(g.setting), 0));
        c.getSystemService(JobScheduler.class).schedule(b.build());
    }

    private static void plan(Context c, int id, boolean on, long period) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!on) s.cancel(id);
        else if (s.getPendingJob(id) == null)
            s.schedule(new JobInfo.Builder(id, new ComponentName(c, SecurityJob.class)).setPeriodic(period).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        if (p.getJobId() >= READERS_ID && WatcherClient.guard(this)) observeReaders(this, 2 * READERS_ID + 1 - p.getJobId());
        BatteryJob.awaitShizuku(20, () -> {
            if (p.getJobId() == FILES_ID) SystemFiles.checkAndNotify(getApplicationContext(), again -> jobFinished(p, again));
            else if (p.getJobId() == WATCH_ID) Shell.background(() -> SecurityScan.run(this), s -> { compare(this, s); jobFinished(p, false); });
            else if (p.getJobId() >= WATCHER_ID) {
                // The watcher almost always runs; only a new start needs the phone to stay awake a little longer.
                if (WatcherClient.update(this)) jobFinished(p, false);
                else new Handler(Looper.getMainLooper()).postDelayed(() -> jobFinished(p, false), 5000);
            } else radios(() -> jobFinished(p, false));
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }

    /** The first scan is only remembered. A failed scan changes nothing. */
    private static void compare(Context c, SecurityScan s) {
        if (s == null || !WatcherClient.guard(c)) return;
        Set<String> known = prefs(c).getStringSet(KNOWN, null), now = s.fingerprint();
        prefs(c).edit().putStringSet(KNOWN, SecurityRules.remember(known, now)).apply();
        if (known == null) return;
        Set<String> added = SecurityRules.added(known, now);
        if (added.isEmpty()) return;
        StringBuilder text = new StringBuilder();
        for (SecurityScan.App a : s.apps) for (SecurityRules.Power w : a.powers)
            if (added.contains(a.pkg + "|" + w.name())) line(text, c.getString(R.string.sec_new_power, a.label, c.getString(SecurityScan.label(w))));
        List<String> names = new ArrayList<>();
        if (s.certificates != null) s.certificates.forEach((hash, name) -> { if (added.contains(SecurityRules.CERTIFICATE + hash)) names.add(name); });
        if (!names.isEmpty()) line(text, c.getString(R.string.sec_certificates_new, SecurityRules.names(names)));
        if (added.contains("proxy|" + s.table.proxy)) line(text, c.getString(R.string.sec_proxy_info, s.table.proxy));
        if (added.contains("dns|" + s.table.dns)) line(text, dns(c, s.table.dns));
        if (text.length() == 0) return;
        notify(c, null, c.getString(R.string.sec_new_title), text, SecurityActivity.class);
    }

    static String dns(Context c, String dns) { return dns.equals("off") ? c.getString(R.string.sec_dns_off_info) : c.getString(R.string.sec_dns_info, dns); }

    /** tag: one notification each; null replaces the last one. */
    static void notify(Context c, String tag, String title, CharSequence text, Class<?> page) { notify(c, tag, title, text, new Intent(c, page)); }

    static void notify(Context c, String tag, String title, CharSequence text, Intent page) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(CHANNEL, c.getString(R.string.security), NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(c, NOTIFICATION, page, PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true);
        if (tag != null) {
            // Android would group them by itself, and a tap on such a group opens the first page and removes them all.
            String group = page.getComponent().getClassName();
            b.setGroup(group);
            m.notify(group, NOTIFICATION, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_shield)
                    .setContentTitle(title).setGroup(group).setGroupSummary(true).setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN)
                    .setContentIntent(PendingIntent.getActivity(c, NOTIFICATION, new Intent().setComponent(page.getComponent()), PendingIntent.FLAG_IMMUTABLE)).build());
        }
        m.notify(tag, NOTIFICATION, b.build());
    }

    private static void line(StringBuilder s, String t) { if (s.length() > 0) s.append('\n'); s.append(t); }

    /** Called with a fresh scan while the user looks at the page, so the same change is not reported again. */
    static void seen(Context c, SecurityScan s) {
        if (WatcherClient.guard(c)) prefs(c).edit().putStringSet(KNOWN, SecurityRules.remember(prefs(c).getStringSet(KNOWN, null), s.fingerprint())).apply();
    }

    /** Turns a radio off when two checks in a row find it idle and the screen is off. */
    private void radios(Runnable done) {
        if (getSystemService(PowerManager.class).isInteractive()) {
            prefs(this).edit().remove("idle_" + WIFI).remove("idle_" + BLUETOOTH).apply();
            done.run();
            return;
        }
        Shell.run(SecurityRules.READ_RADIOS, output -> {
            boolean[] idle = SecurityRules.idleRadios(output);
            if (idle == null) { done.run(); return; }
            String command = radio(WIFI, idle[0], "cmd wifi set-wifi-enabled disabled; ")
                    + radio(BLUETOOTH, idle[1], "cmd bluetooth_manager disable; ");
            if (command.isEmpty()) done.run(); else Shell.run(command, x -> done.run());
        });
    }

    private String radio(String key, boolean idle, String off) {
        SharedPreferences p = prefs(this);
        boolean before = p.getBoolean("idle_" + key, false), act = p.getBoolean(key, false) && idle && before;
        p.edit().putBoolean("idle_" + key, idle && !act).apply();
        return act ? off : "";
    }
}
