package vince.hub;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import rikka.shizuku.Shizuku;

/** Stores the watcher settings. Starts the watcher if any feature is on, stops it if none is. */
final class WatcherClient {
    static final long[] RELOCK_MS = {0, 60_000, 300_000};
    static final int[] RELOCK_LABELS = {R.string.relock_screen_off, R.string.relock_1_minute, R.string.relock_5_minutes};

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile IWatcher watcher;
    private static Context c;
    private static int attempts;
    private static boolean adopting;
    private static long connectedAt;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder b) {
            watcher = IWatcher.Stub.asInterface(b);
            connectedAt = SystemClock.elapsedRealtime();
            update(c);
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            watcher = null;
            // If Shizuku stopped, VinceApp reconnects when it returns; retry here only if the watcher alone died.
            // A watcher that ran for a while gets its retries back; one that dies at once does not.
            if (SystemClock.elapsedRealtime() - connectedAt > 60_000) attempts = 0;
            if (attempts++ < 3) MAIN.postDelayed(() -> update(c), 5000);
        }
    };

    private WatcherClient() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("watcher", Context.MODE_PRIVATE); }
    static boolean swipe(Context c) { return prefs(c).getBoolean("swipe", false); }
    static boolean lock(Context c) { return prefs(c).getBoolean("lock", false); }
    static Set<String> packages(Context c) { return new HashSet<>(prefs(c).getStringSet("packages", new HashSet<>())); }
    static long relockMs(Context c) { return prefs(c).getLong("relock_ms", 0); }

    static boolean guard(Context c) { return prefs(c).getBoolean("sms", false); }
    static Set<String> allowed(Context c, Guard g) { return new HashSet<>(prefs(c).getStringSet(g.store, new HashSet<>())); }

    static void setGuard(Context c, boolean on) { save(c, prefs(c).edit().putBoolean("sms", on)); }
    static void setAllowed(Context c, Guard g, Set<String> p) { save(c, prefs(c).edit().putStringSet(g.store, new HashSet<>(p))); }
    static void allow(Context c, Guard g, String pkg, boolean on) {
        // No list yet: adopt() or setGuard() will write all who have the access. One with only this app would shut out the others.
        if (!prefs(c).contains(g.store)) return;
        Set<String> s = allowed(c, g);
        if (on ? s.add(pkg) : s.remove(pkg)) setAllowed(c, g, s);
    }

    static void setSwipe(Context c, boolean on) { save(c, prefs(c).edit().putBoolean("swipe", on)); }
    static void setLock(Context c, boolean on) { save(c, prefs(c).edit().putBoolean("lock", on)); }
    static void setPackages(Context c, Set<String> p) { save(c, prefs(c).edit().putStringSet("packages", new HashSet<>(p))); }
    static void setRelockMs(Context c, long ms) { save(c, prefs(c).edit().putLong("relock_ms", ms)); }

    /** From a backup. Only switches on, and only adds apps; lists is null without the guard. The caller starts the watcher. */
    static void restore(Context c, boolean swipe, boolean lock, Set<String> locked, Long relock, Map<Guard, Set<String>> lists) {
        SharedPreferences.Editor e = prefs(c).edit();
        // Whoever holds the phone must not get a longer pause for a lock that is on.
        if (relock != null && !lock(c)) e.putLong("relock_ms", relock);
        if (swipe) e.putBoolean("swipe", true);
        if (lock) e.putBoolean("lock", true);
        Set<String> all = packages(c);
        all.addAll(locked);
        e.putStringSet("packages", all);
        if (lists != null) {
            lists.forEach((g, p) -> e.putStringSet(g.store, new HashSet<>(p)));
            e.putBoolean("sms", true);
        }
        e.apply();
    }

    /** Main thread only. */
    static void restored(Context c) { attempts = 0; SecurityJob.schedule(c); update(c); }

    private static void save(Context c, SharedPreferences.Editor e) { e.apply(); attempts = 0; SecurityJob.schedule(c); update(c); }

    /**
     * Main thread only. Starting and stopping the watcher needs Shizuku; one that still runs gets its settings without it.
     * True if a running watcher has the settings now.
     */
    static boolean update(Context context) {
        c = context.getApplicationContext();
        boolean swipe = swipe(c), lock = lock(c), guard = guard(c), scan = MalwareScan.automatic(c), any = swipe || lock || guard || scan, told = false;
        if (guard) adopt(c);
        try {
            IWatcher w = watcher;
            if (w != null && w.asBinder().pingBinder()) {
                w.configure(swipe, lock, packages(c).toArray(new String[0]), relockMs(c),
                        guard ? lists(c) : null, scan);
                told = true;
            }
            if (told && any || !Shell.shizukuGranted()) return told;
            if (any) Shizuku.bindUserService(serviceArgs(), CONNECTION);
            else {
                watcher = null;
                Shizuku.unbindUserService(serviceArgs(), CONNECTION, true);
            }
        } catch (Exception e) {
            android.util.Log.w("Vince", "watcher", e);
        }
        return told;
    }

    private static Bundle lists(Context c) {
        Bundle b = new Bundle();
        for (Guard g : Guard.values()) if (prefs(c).contains(g.store)) b.putStringArray(g.name(), allowed(c, g).toArray(new String[0]));
        return b;
    }

    /** What an update of Vince added to the guard starts like the switch: whoever has the access now keeps it. */
    private static void adopt(Context c) {
        boolean missing = false;
        for (Guard g : Guard.values()) missing |= !prefs(c).contains(g.store);
        if (!missing || adopting || !Shell.shizukuGranted()) return;
        adopting = true;
        Shell.background(() -> GuardActivity.holders(c), s -> {
            adopting = false;
            if (s == null) return;
            SharedPreferences.Editor e = prefs(c).edit();
            for (Guard g : Guard.values()) if (!prefs(c).contains(g.store)) e.putStringSet(g.store, s.get(g));
            save(c, e);
        });
    }

    /** Problem with the features that are on, or null. Call from a background thread. */
    static String problem(Context c) {
        if (!swipe(c) && !lock(c) && !guard(c) && !MalwareScan.automatic(c)) return null;
        if (!Shell.shizukuGranted()) return c.getString(R.string.watcher_no_shizuku);
        IWatcher w = watcher;
        if (w == null) return c.getString(R.string.watcher_starting);
        try {
            String[] s = w.status();
            String swipe = s[0] == null ? null : swipeError(c, s[0]), lock = s[1] == null ? null : lockError(c, s[1]);
            String guard = s[2] == null ? null : c.getString(R.string.guard_error, s[2]);
            StringBuilder all = new StringBuilder();
            for (String e : new String[]{swipe, lock, guard}) if (e != null) all.append(all.length() == 0 ? "" : "\n").append(e);
            return all.length() == 0 ? null : all.toString();
        } catch (Exception e) { return c.getString(R.string.watcher_no_reply); }
    }

    private static String swipeError(Context c, String e) {
        return c.getString(R.string.swipe_error, e.equals(Watcher.NO_PANEL) ? c.getString(R.string.swipe_no_panel)
                : e.equals(Watcher.UNREADABLE) ? c.getString(R.string.swipe_unreadable) : e);
    }

    private static String lockError(Context c, String e) {
        String detail = e.substring(e.indexOf('|') + 1);
        return c.getString(e.startsWith(Watcher.ERR_START) ? R.string.lock_error_start
                : e.startsWith(Watcher.ERR_UNPROTECTED) ? R.string.lock_error_unprotected
                : e.startsWith(Watcher.ERR_LAUNCH) ? R.string.lock_error_launch : R.string.lock_error, detail);
    }

    /** A new app version makes Shizuku replace the old process, which would otherwise keep running the old code. */
    private static Shizuku.UserServiceArgs serviceArgs() {
        return new Shizuku.UserServiceArgs(new ComponentName("vince.hub", Watcher.class.getName()))
                .daemon(true).processNameSuffix("watcher").version(BuildConfig.VERSION_CODE);
    }
}
