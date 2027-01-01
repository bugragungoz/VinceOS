package vince.hub;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.FutureTask;

/** Per-app battery protection: stores, applies and repairs it after use or a reboot. */
final class BatteryGuard {
    static final class App {
        String pkg, label;
        int uid;
        boolean alarm, listener, stopped, critical;
        BatteryRules.State state;
        BatteryRules.Saved saved;
        double backgroundMah;
    }

    private static final int JOB_ID = 71;

    private BatteryGuard() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("battery", Context.MODE_PRIVATE); }

    /** Entries of removed or reinstalled apps (changed uid) are dropped. */
    static Map<String, BatteryRules.Saved> savedApps(Context c) {
        Map<String, BatteryRules.Saved> m = new TreeMap<>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            if (!BatteryRules.valid(e.getKey())) continue;
            BatteryRules.Saved k = BatteryRules.Saved.decode(String.valueOf(e.getValue()));
            int uid = -1;
            try { uid = c.getPackageManager().getApplicationInfo(e.getKey(), 0).uid; } catch (PackageManager.NameNotFoundException ignored) { }
            if (k == null || k.uid != uid) prefs(c).edit().remove(e.getKey()).apply();
            else m.put(e.getKey(), k);
        }
        return m;
    }

    /** Apps the user can choose; null if the phone cannot be read. */
    static void list(Context c, Consumer<List<App>> result) {
        Context u = c.getApplicationContext();
        // Labels come from the APKs, which is slow; load them while the command runs.
        FutureTask<List<App>> apps = new FutureTask<>(() -> installedApps(u));
        new Thread(apps).start();
        Shell.background(() -> {
            BatteryRules.Table t = BatteryRules.parse(Shell.runNow(BatteryRules.readCommand()));
            if (t == null) return null;
            try {
                List<App> l = apps.get();
                Set<String> critical = critical(u, t);
                Map<String, BatteryRules.Saved> k = savedApps(u);
                // Keep a protected app listed if it later became e.g. the keyboard, or it could not be set back to normal.
                l.removeIf(x -> critical.contains(x.pkg) && !k.containsKey(x.pkg));
                for (App x : l) {
                    x.state = t.state(x.pkg);
                    x.saved = k.get(x.pkg);
                    x.critical = critical.contains(x.pkg);
                    x.listener = t.listeners.contains(x.pkg);
                }
                return l;
            } catch (Exception e) { return null; }
        }, result);
    }

    private static List<App> installedApps(Context c) {
        PackageManager y = c.getPackageManager();
        List<App> l = new ArrayList<>();
        for (PackageInfo p : y.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            ApplicationInfo a = p.applicationInfo;
            if (a == null || !a.enabled || (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || !BatteryRules.valid(p.packageName)) continue;
            App x = new App();
            x.pkg = p.packageName;
            x.label = a.loadLabel(y).toString();
            x.uid = a.uid;
            x.stopped = (a.flags & ApplicationInfo.FLAG_STOPPED) != 0;
            List<String> permissions = p.requestedPermissions == null ? List.of() : Arrays.asList(p.requestedPermissions);
            x.alarm = permissions.contains(Manifest.permission.USE_EXACT_ALARM) || permissions.contains(Manifest.permission.SCHEDULE_EXACT_ALARM);
            l.add(x);
        }
        Collator names = Collator.getInstance();
        l.sort((a, b) -> names.compare(a.label, b.label));
        return l;
    }

    /** Packages that would break the phone or Vince if restricted. System apps are not listed at all. */
    private static Set<String> critical(Context c, BatteryRules.Table t) {
        Set<String> k = new HashSet<>(t.roleHolders);
        k.addAll(t.systemExempt);
        k.add(c.getPackageName());
        k.add("moe.shizuku.privileged.api");
        PackageManager y = c.getPackageManager();
        for (ResolveInfo r : y.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            k.add(r.activityInfo.packageName);
        k.add(c.getSystemService(TelecomManager.class).getDefaultDialerPackage());
        k.add(Telephony.Sms.getDefaultSmsPackage(c));
        List<ComponentName> admins = c.getSystemService(DevicePolicyManager.class).getActiveAdmins();
        if (admins != null) for (ComponentName a : admins) k.add(a.getPackageName());
        return k;
    }

    /** Applies the level and reads it back. Result: BatteryRules.NONE, PARTIAL or FULL. */
    static void apply(Context c, App x, int level, Consumer<Integer> result) {
        Context u = c.getApplicationContext();
        BatteryRules.Saved previous = x.saved;
        BatteryRules.Saved next = previous != null ? previous.withLevel(level) : new BatteryRules.Saved(level, x.uid, x.state, x.stopped);
        // Write the original state to disk before touching the phone, so an interrupted change can be undone.
        if (!prefs(u).edit().putString(x.pkg, next.encode()).commit()) { result.accept(BatteryRules.NONE); return; }
        Shell.runTracked(BatteryRules.applyCommand(x.pkg, next) + BatteryRules.readCommand(), output -> {
            if (output == null) { // No access, so nothing changed: restore the entry too.
                if (previous == null) prefs(u).edit().remove(x.pkg).apply();
                else prefs(u).edit().putString(x.pkg, previous.encode()).apply();
                result.accept(BatteryRules.NONE);
                return;
            }
            // Without a readable answer the entry stays, or the original state would be lost; the repair job finishes the change.
            BatteryRules.Table t = BatteryRules.parse(output);
            if (t != null) x.state = t.state(x.pkg);
            int s = t == null ? BatteryRules.NONE : BatteryRules.match(next, x.state);
            x.saved = next;
            // Keep the entry if normal was not fully restored, so a repair can retry.
            if (level == BatteryRules.NORMAL && s != BatteryRules.NONE) {
                prefs(u).edit().remove(x.pkg).apply();
                x.saved = null;
            }
            schedule(u);
            result.accept(s);
        });
    }

    /** For a restored backup: package to level. False if the phone could not be read or changed. Call from a background thread. */
    static boolean applyAll(Context c, Map<String, Integer> levels) {
        if (levels.isEmpty()) return true;
        BatteryRules.Table t = BatteryRules.parse(Shell.runNow(BatteryRules.readCommand()));
        if (t == null) return false;
        Set<String> critical = critical(c, t);
        Map<String, BatteryRules.Saved> k = savedApps(c);
        boolean done = true;
        for (Map.Entry<String, Integer> e : levels.entrySet()) {
            if (critical.contains(e.getKey())) continue;
            ApplicationInfo a;
            try { a = c.getPackageManager().getApplicationInfo(e.getKey(), 0); } catch (PackageManager.NameNotFoundException x) { continue; }
            BatteryRules.Saved before = k.get(e.getKey()), next = before != null ? before.withLevel(e.getValue())
                    : new BatteryRules.Saved(e.getValue(), a.uid, t.state(e.getKey()), (a.flags & ApplicationInfo.FLAG_STOPPED) != 0);
            done &= prefs(c).edit().putString(e.getKey(), next.encode()).commit() && Shell.runNow(BatteryRules.applyCommand(e.getKey(), next)) != null;
        }
        schedule(c);
        return done;
    }

    /** Using an app raises its bucket; only apps that drifted are set again. stopStrict: also stop strict apps left in the background. */
    static void repair(Context c, BooleanSupplier stopStrict, Consumer<Boolean> done) {
        Context u = c.getApplicationContext();
        if (savedApps(u).isEmpty()) { schedule(u); done.accept(true); return; }
        Shell.run(BatteryRules.readCommand(), output -> {
            BatteryRules.Table t = BatteryRules.parse(output);
            StringBuilder s = new StringBuilder();
            // Read now: the user may have changed an app since.
            if (t != null) for (Map.Entry<String, BatteryRules.Saved> e : savedApps(u).entrySet()) {
                BatteryRules.Saved x = e.getValue();
                int match = BatteryRules.match(x, t.state(e.getKey()));
                if (x.level == BatteryRules.NORMAL && match != BatteryRules.NONE) prefs(u).edit().remove(e.getKey()).apply();
                else if (match != BatteryRules.FULL) s.append(BatteryRules.applyCommand(e.getKey(), x));
                else if (stopStrict.getAsBoolean() && x.level == BatteryRules.STRICT) s.append(BatteryRules.stopCommand(e.getKey(), x.uid));
            }
            if (s.length() == 0) done.accept(t != null); else Shell.run(s.toString(), b -> done.accept(b != null));
        });
    }

    /** Once per boot, when Shizuku is ready. Tried again if the phone could not be read or changed. */
    static void restore(Context c) {
        int bootCount = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        SharedPreferences a = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (a.getInt("battery_boot", -1) == bootCount) return;
        repair(c, () -> false, read -> { if (read) a.edit().putInt("battery_boot", bootCount).apply(); });
    }

    /** Schedules idle-time repair while any app is protected, else cancels it. */
    static void schedule(Context c) {
        JobScheduler z = c.getSystemService(JobScheduler.class);
        if (prefs(c).getAll().isEmpty()) { z.cancel(JOB_ID); return; }
        if (z.getPendingJob(JOB_ID) != null) return;
        z.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, BatteryJob.class)).setPeriodic(2 * 60 * 60 * 1000L)
                .setRequiresDeviceIdle(true).setPersisted(true).build());
    }
}
