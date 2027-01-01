package vince.hub;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Looper;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.view.Display;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Process started by Shizuku with shell access; outlives the app. Watches for the three-finger swipe, locked apps and apps with a power that banking trojans use, see Guard.
 * Runs only on events: no polling, no wake locks.
 */
public class Watcher extends IWatcher.Stub {
    /** Foreground service of an app in a call: FOREGROUND_SERVICE_TYPE_PHONE_CALL | MICROPHONE. */
    private static final int CALL_SERVICE = 4 | 128;
    private static final Pattern CALL_SCREEN = Pattern.compile(
            "voip|webrtc|incall|incomingcall|callactivity|callingactivity|\\.calling\\.", Pattern.CASE_INSENSITIVE);
    private static final Pattern SERVICE_APP = Pattern.compile("^\\s*app=ProcessRecord\\{\\S+ (\\d+):[^/]*/(?:u(\\d+)a(\\d+)|(\\d+))\\b"),
            SERVICE_TYPE = Pattern.compile("^\\s*isForeground=true .*?\\btypes=0x([0-9a-f]+)");
    private static final int PINNED = 2; // WINDOWING_MODE_PINNED: picture in picture

    /** status() returns {swipe error, lock error, guard error}; WatcherClient turns them into text. */
    static final String NO_PANEL = "no_panel", UNREADABLE = "unreadable";
    static final String ERR_START = "start|", ERR_RUN = "run|", ERR_UNPROTECTED = "unprotected|", ERR_LAUNCH = "launch|";

    private final Context c;
    private final int owner;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Display display;
    private final KeyguardManager keyguard;
    /** As of the last event, see screenChanged(). */
    private volatile boolean screenOn;
    private final PowerManager power;
    private volatile String swipeError, lockError, listenError, smsError, shellError, readerError, powerError, roleError, adminError;

    // Three-finger swipe, guarded by swipeLock
    private final Object swipeLock = new Object();
    private boolean swipeWanted;
    private Thread reader;

    // App lock, main thread only
    private final LockState state = new LockState();
    private final Map<Integer, Integer> inCall = new HashMap<>();
    private Set<String> exempt = new HashSet<>();
    private boolean lockOn;
    private Object taskListener, processListener;
    private final KeyguardManager.KeyguardLockedStateListener keyguardListener = locked -> {
        if (locked) state.screenOff(SystemClock.elapsedRealtime());
        requestCheck();
    };
    private String lastPackage;
    private long lastShown;
    private final Runnable check = this::check, verify = this::verify;

    // Fraud guard. The map is replaced, never changed; commands run on their own thread so the lock does not wait.
    private final ExecutorService guardWorker = Executors.newSingleThreadExecutor(),
            /** A role brings its permissions with it, so taking it back must not wait for the other checks. */
            roleWorker = Executors.newSingleThreadExecutor();
    private final Runnable smsCheck = new Check(guardWorker, () -> { limitShell(); limitSms(); }), readerCheck = new Check(guardWorker, this::limitReaders),
            powerCheck = new Check(guardWorker, this::limitPowers), vpnCheck = new Check(guardWorker, this::checkVpn), adminCheck = new Check(guardWorker, this::limitAdmins), roleCheck = new Check(roleWorker, this::limitRoles);
    /** Role worker only: the last default app of each role that was allowed. */
    private final Map<String, String> lastRole = new HashMap<>();
    private final Runnable appCheck = new Check(guardWorker, this::tellNewApp);
    private volatile Map<Guard, Set<String>> allowed;
    /** Vince wants to scan every new app. */
    private volatile boolean newApps;
    /** How many of the three steps of listening are done, so that a retry does not listen twice. */
    private int guardListening;
    /** The list of all apps leaves some 14 MB behind, and an idle process does not collect it by itself. */
    private final Runnable tidy = new Check(guardWorker, () -> Runtime.getRuntime().gc());
    /** Worker thread only: apps already limited; null before the first round. */
    private Set<String> smsHandled;

    public Watcher(Context c) {
        this.c = c;
        owner = c.getApplicationInfo().uid;
        endOlder();
        startWaiter();
        keyguard = c.getSystemService(KeyguardManager.class);
        DisplayManager d = c.getSystemService(DisplayManager.class);
        display = d.getDisplay(Display.DEFAULT_DISPLAY);
        power = c.getSystemService(PowerManager.class);
        screenOn = power.isInteractive();
        DisplayManager.DisplayListener l = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int id) { }
            @Override public void onDisplayRemoved(int id) { }
            @Override public void onDisplayChanged(int id) { if (id == Display.DEFAULT_DISPLAY) screenChanged(); }
        };
        if (Build.VERSION.SDK_INT >= 36) d.registerDisplayListener(handler::post,
                DisplayManager.EVENT_TYPE_DISPLAY_CHANGED | DisplayManager.EVENT_TYPE_DISPLAY_STATE, l);
        else d.registerDisplayListener(l, handler);
    }

    /** A watcher outlives a restart of Shizuku, which then starts another one. Two would take every screenshot twice. */
    private static void endOlder() {
        String me = name(Process.myPid());
        String[] all = new File("/proc").list();
        if (all == null || !me.endsWith(":watcher")) return;
        for (String p : all) if (p.matches("[0-9]+") && Integer.parseInt(p) != Process.myPid() && name(Integer.parseInt(p)).equals(me))
            Process.killProcess(Integer.parseInt(p));
    }

    /** Kept so that the pipe stays open as long as this process lives. */
    private static java.lang.Process waiter;

    /**
     * Android freezes Vince in the background, so it would learn of this process's death minutes later. A shell waits on a pipe,
     * which closes with this process, and then wakes Vince. A watcher that dies in its first minute is left to SecurityJob.
     */
    private void startWaiter() {
        File none = new File("/dev/null");
        try {
            waiter = new ProcessBuilder("sh", "-c", "sleep 60; kill -0 " + Process.myPid() + " || exit; read -r x; sleep 1; exec am broadcast -n "
                    + c.getPackageName() + "/" + GuardNoticeReceiver.class.getName() + " --es " + GuardNoticeReceiver.KIND + " " + GuardNoticeReceiver.ENDED)
                    .redirectOutput(none).redirectError(none).start();
        } catch (java.io.IOException e) { android.util.Log.w("Vince", "waiter", e); }
    }

    private static String name(int pid) {
        byte[] b = new byte[256];
        try (FileInputStream in = new FileInputStream("/proc/" + pid + "/cmdline")) {
            int n = in.read(b), end = 0;
            while (end < n && b[end] != 0) end++;
            return new String(b, 0, end, java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) { return ""; }
    }

    // ---- Calls from the app ----

    /** Stops another app that got hold of the binder from unlocking or changing settings. */
    private void enforceCaller(boolean allowShell) {
        ShellService.enforceCaller(owner, allowShell);
    }

    @Override public void destroy() { enforceCaller(true); System.exit(0); }

    @Override public void configure(boolean swipe, boolean lock, String[] packages, long relockMs, Bundle guard, boolean newApps) {
        enforceCaller(false);
        configureSwipe(swipe);
        Map<Guard, Set<String>> lists = null;
        if (guard != null) {
            lists = new EnumMap<>(Guard.class);
            for (Guard g : Guard.values()) {
                String[] a = guard.getStringArray(g.name());
                if (a != null) lists.put(g, new HashSet<>(Arrays.asList(a)));
            }
        }
        allowed = lists;
        this.newApps = newApps;
        handler.post(this::configureGuard);
        Set<String> s = new HashSet<>(Arrays.asList(packages));
        handler.post(() -> configureLock(lock, s, relockMs));
    }

    @Override public void unlocked(String pkg) {
        enforceCaller(false);
        // Must be handled before the lock screen closes; the next check comes right after.
        handler.postAtFrontOfQueue(() -> { state.unlocked(pkg, SystemClock.elapsedRealtime()); state.retry(); lockError = null; });
    }

    @Override public String[] status() {
        enforceCaller(false);
        // Nothing tells when the user ends the VPN by hand. The main page asks again the next time it opens.
        if (vpnLeft != null) vpnCheck.run();
        // What the guard could not do before it was turned off is no problem any more.
        return new String[]{swipeError, lockError, listenError != null || allowed == null ? listenError : shellError != null ? shellError : vpnLeft != null ? "VPN: " + vpnLeft : smsError != null ? smsError : readerError != null ? readerError
            : powerError != null ? powerError : roleError != null ? roleError : adminError};
    }

    /**
     * Android holds display events back from a process that it counts as cached. This one is, soon after every start: Android
     * judges by the user id, and its own short-lived com.android.shell has the same. So every other event comes by here too.
     */
    private void screenChanged() {
        boolean a = power.isInteractive();
        if (a == screenOn) return;
        screenOn = a;
        if (allowed != null) { readerCheck.run(); adminCheck.run(); }
        if (!lockOn) return;
        if (!a) state.screenOff(SystemClock.elapsedRealtime());
        state.retry();
        // When the screen goes off, show the lock under the keyguard once it settles, so the app is hidden when it comes back on.
        handler.removeCallbacks(check);
        handler.postDelayed(check, a ? 0 : 400);
    }

    // ---- Three-finger swipe ----

    private void configureSwipe(boolean on) {
        synchronized (swipeLock) {
            swipeWanted = on;
            if (!on) swipeError = null;
            // When turned off, the reader thread ends itself at the next touch; until then it sleeps.
            if (!on || reader != null) return;
            reader = new Thread(this::readSwipes, "three-finger-swipe");
            reader.start();
        }
    }

    private boolean swipeStopped() {
        synchronized (swipeLock) {
            if (swipeWanted) return false;
            reader = null;
            return true;
        }
    }

    private void readSwipes() {
        for (int failures = 0; !swipeStopped(); ) {
            try {
                ThreeFingerSwipe.Panel p = ThreeFingerSwipe.Panel.parse(Shell.exec("getevent", "-p"));
                if (p == null) throw new Exception(NO_PANEL);
                Display.Mode m = display.getMode();
                ThreeFingerSwipe u = new ThreeFingerSwipe(p, m.getPhysicalWidth(), m.getPhysicalHeight(), display::getRotation);
                try (FileInputStream g = new FileInputStream(p.path)) {
                    // struct input_event: two long time, u16 type, u16 code, s32 value
                    int z = Process.is64Bit() ? 8 : 4, size = 2 * z + 8;
                    byte[] t = new byte[size * 64];
                    ByteBuffer b = ByteBuffer.wrap(t).order(ByteOrder.nativeOrder());
                    swipeError = null;
                    for (int n; (n = g.read(t)) > 0; ) {
                        failures = 0;
                        if (swipeStopped()) return;
                        for (int i = 0; i + size <= n; i += size) {
                            long sec = z == 8 ? b.getLong(i) : b.getInt(i), us = z == 8 ? b.getLong(i + 8) : b.getInt(i + 4);
                            if (u.event(sec * 1000 + us / 1000, b.getShort(i + 2 * z) & 0xffff,
                                    b.getShort(i + 2 * z + 2) & 0xffff, b.getInt(i + 2 * z + 4)) && power.isInteractive()) takeScreenshot(u);
                        }
                    }
                }
                throw new Exception(UNREADABLE);
            } catch (Throwable e) {
                swipeError = String.valueOf(e.getMessage());
                // The panel may have reconnected: retry a few times, then stop until the setting is turned on again.
                if (++failures > 5) { synchronized (swipeLock) { reader = null; } return; }
                SystemClock.sleep(3000);
            }
        }
    }

    private void takeScreenshot(ThreeFingerSwipe u) {
        try {
            // A press from another device cancels the touch in the window below (InputState::shouldCancelPreviousStream).
            // It is cancelled right away too, so no click happens.
            long s = SystemClock.uptimeMillis();
            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL}) {
                MotionEvent m = MotionEvent.obtain(s, s, action, u.screenX, u.screenY, 0);
                m.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                inject(m);
                m.recycle();
            }
        } catch (Throwable ignored) { /* The app also sees the touch; the screenshot is still taken. */ }
        try {
            // Same path as `input keyevent 120` without a new process.
            long s = SystemClock.uptimeMillis();
            for (int action : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
                if (!inject(new KeyEvent(s, s, action, KeyEvent.KEYCODE_SYSRQ, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD)))
                    throw new Exception("key not injected");
        } catch (Throwable e) {
            Shell.exec("input", "keyevent", "120");
        }
    }

    private static boolean inject(InputEvent e) throws Exception {
        Class<?> k;
        try { k = Class.forName("android.hardware.input.InputManagerGlobal"); }
        catch (ClassNotFoundException old) { k = Class.forName("android.hardware.input.InputManager"); }
        Object o = k.getMethod("getInstance").invoke(null);
        return (Boolean) k.getMethod("injectInputEvent", InputEvent.class, int.class).invoke(o, e, 0);
    }

    // ---- Fraud guard ----

    /** Events only trigger a new look at all apps. Android lets only real apps observe settings, so SecurityJob does that and calls configure. */
    private void configureGuard() {
        listenError = null;
        if (allowed == null) guardWorker.execute(() -> smsHandled = null);
        if (allowed == null && !newApps) return;
        try {
            if (guardListening == 0) {
                Class<?> k = Class.forName("android.content.pm.PackageManager$OnPermissionsChangedListener");
                Object l = Proxy.newProxyInstance(Watcher.class.getClassLoader(), new Class<?>[]{k}, (proxy, m, a) -> {
                    if (m.getName().equals("hashCode")) return System.identityHashCode(proxy);
                    if (m.getName().equals("equals")) return proxy == a[0];
                    if (m.getName().equals("onPermissionsChanged")) smsChanged();
                    return null;
                });
                PackageManager.class.getMethod("addOnPermissionsChangeListener", k).invoke(c.getPackageManager(), l);
                guardListening = 1;
            }
            if (guardListening == 1) {
                Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "launcherapps");
                Object apps = Class.forName("android.content.pm.ILauncherApps$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
                String events = "android.content.pm.IOnAppsChangedListener";
                int added = transactionCode(events, "onPackageAdded"), changed = transactionCode(events, "onPackageChanged");
                register(apps, "addOnAppsChangedListener", events, new Binder() {
                    @Override protected boolean onTransact(int code, Parcel v, Parcel y, int f) throws android.os.RemoteException {
                        if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, v, y, f);
                        smsChanged();
                        if (newApps && (code == added || code == changed)) { handler.removeCallbacks(appCheck); handler.postDelayed(appCheck, 1000); }
                        return true;
                    }
                }, "com.android.shell");
                guardListening = 2;
            }
            if (guardListening == 2) {
                listenPowers();
                guardListening = 3;
            }
        } catch (Throwable e) { android.util.Log.w("Vince", "guard", e); listenError = cause(e); }
        if (allowed == null) return;
        smsCheck.run();
        readerCheck.run();
        powerCheck.run();
        adminCheck.run();
        roleCheck.run();
    }

    private void listenPowers() throws Exception {
        Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "appops");
        Object ops = Class.forName("com.android.internal.app.IAppOpsService$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
        List<String> names = new ArrayList<>(List.of(Guard.PLATFORM_VPN));
        for (Guard g : Guard.values()) if (g.op != null) names.add(g.op);
        for (String n : names) {
            int op = (Integer) Class.forName("android.app.AppOpsManager").getMethod("strDebugOpToOp", String.class).invoke(null, n);
            register(ops, "startWatchingMode", "com.android.internal.app.IAppOpsCallback", new Later(powerCheck, 0), op, null);
        }
        Class<?> k = Class.forName("android.app.role.OnRoleHoldersChangedListener");
        call(c.getSystemService(Context.ROLE_SERVICE), "addOnRoleHoldersChangedListenerAsUser", (java.util.concurrent.Executor) handler::post,
                Proxy.newProxyInstance(Watcher.class.getClassLoader(), new Class<?>[]{k}, (proxy, m, a) -> {
                    if (m.getName().equals("hashCode")) return System.identityHashCode(proxy);
                    if (m.getName().equals("equals")) return proxy == a[0];
                    if (m.getName().equals("onRoleHoldersChanged") && allowed != null) roleCheck.run();
                    return null;
                }), Process.myUserHandle());
        // Nothing tells when an app becomes administrator, but the user has to leave Android's page for it.
        register(taskService(), "registerTaskStackListener", "android.app.ITaskStackListener", new Later(adminCheck, 500));
    }

    /** Runs the check after any event, once for several in a row. */
    private final class Later extends Binder {
        private final Runnable check;
        private final long delay;
        Later(Runnable check, long delay) { this.check = check; this.delay = delay; }
        @Override protected boolean onTransact(int code, Parcel v, Parcel y, int f) throws android.os.RemoteException {
            if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, v, y, f);
            if (allowed == null) return true;
            handler.removeCallbacks(check);
            handler.postDelayed(check, delay);
            return true;
        }
    }

    private boolean system(String pkg) {
        try { return (c.getPackageManager().getApplicationInfo(pkg, 0).flags & ApplicationInfo.FLAG_SYSTEM) != 0; }
        catch (PackageManager.NameNotFoundException e) { return true; } // Gone: nothing to take back.
    }

    /** Drawing over other apps, seeing which app is open, installing apps. */
    private void limitPowers() {
        Map<Guard, Set<String>> all = allowed;
        if (all == null) return;
        try {
            checkVpn();
            for (Guard g : all.keySet()) {
                if (g.op == null) continue;
                String read = Shell.exec("sh", "-c", g.readHolders(g == Guard.FILES ? GuardActivity.asking(c, g) : List.of()));
                if (Guard.unread(read)) throw new IllegalStateException(read);
                for (String p : Guard.holders(read)) {
                    if (!Guard.refuses(allowed, g, p) || system(p)) continue;
                    Shell.exec("sh", "-c", g.set(p, false));
                    tell(g, p);
                    if (g == Guard.VPN) endVpn(p);
                }
            }
            powerError = null;
        } catch (Throwable e) { powerError = cause(e); }
    }

    /**
     * Android's own VPN runs in the system: it goes on without the permission and without the app. There is only one place for a
     * VPN, so the shell takes it and starts none.
     */
    private void endVpn(String pkg) {
        if (!runsVpn(pkg)) return;
        String shell = "com.android.shell";
        Shell.exec("cmd", "appops", "set", shell, Guard.VPN.op, "allow");
        try {
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "vpn_management");
            Object vpn = Class.forName("android.net.IVpnManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
            Class.forName("android.net.IVpnManager").getMethod("prepareVpn", String.class, String.class, int.class).invoke(vpn, shell, null, 0);
            // Android refuses without an error if the user made it the always-on VPN.
            if (runsVpn(pkg)) vpnLeft = pkg;
        } catch (Throwable e) {
            android.util.Log.w("Vince", "vpn", e);
            vpnLeft = pkg;
        }
        finally { Shell.exec("cmd", "appops", "set", shell, Guard.VPN.op, "default"); }
    }

    /** An app whose VPN could not be ended. */
    private volatile String vpnLeft;

    private void checkVpn() {
        Map<Guard, Set<String>> all = allowed;
        String left = vpnLeft;
        if (left != null && (all == null || all.getOrDefault(Guard.VPN, Set.of()).contains(left) || !runsVpn(left))) vpnLeft = null;
    }

    private static boolean runsVpn(String pkg) { return Shell.exec("dumpsys", "vpn_management").contains("Active package name: " + pkg + "\n"); }

    /** Gives the role back to the app that had it. */
    private void limitRoles() {
        Map<Guard, Set<String>> all = allowed;
        Set<String> keep = all == null ? null : all.get(Guard.ROLES);
        if (keep == null) return;
        try {
            for (String r : Guard.ROLE_NAMES) {
                String now = roleHolder(r);
                if (now == null) continue;
                if (!Guard.refuses(allowed, Guard.ROLES, now) || system(now)) { lastRole.put(r, now); continue; }
                Set<String> next = new LinkedHashSet<>();
                // Not if the user took it off the list since: it would get the role back, lose it again, and nobody would have it.
                String last = lastRole.get(r);
                if (last != null && (!Guard.refuses(allowed, Guard.ROLES, last) || system(last))) next.add(last);
                next.addAll(keep);
                // The new holder replaces the old one in a single step. Android refuses apps that cannot do the job.
                for (String p : next) {
                    Shell.exec("cmd", "role", "add-role-holder", r, p, "0");
                    if (p.equals(roleHolder(r))) break;
                }
                if (now.equals(roleHolder(r))) Shell.exec("cmd", "role", "remove-role-holder", r, now, "0");
                tell(Guard.ROLES, now);
            }
            roleError = null;
        } catch (Throwable e) { roleError = cause(e); }
    }

    /**
     * Runs on its worker. One that is already waiting there is not added again: a new private space alone reports over 200 apps,
     * and each of them had the whole list read while the other checks waited for minutes.
     */
    private final class Check implements Runnable {
        private final ExecutorService worker;
        private final Runnable check;
        private final AtomicBoolean waiting = new AtomicBoolean();
        Check(ExecutorService worker, Runnable check) { this.worker = worker; this.check = check; }
        @Override public void run() {
            if (!waiting.compareAndSet(false, true)) return;
            worker.execute(() -> {
                waiting.set(false);
                // Should Android never answer, this process ends and the waiter has a new one started. The handler does not count deep sleep.
                Runnable stuck = () -> { android.util.Log.e("Vince", "a check hangs, starting over"); Process.killProcess(Process.myPid()); };
                handler.postDelayed(stuck, 90_000);
                try { check.run(); } finally { handler.removeCallbacks(stuck); }
            });
        }
    }

    private String roleHolder(String role) throws Exception {
        List<?> l = (List<?>) call(c.getSystemService(Context.ROLE_SERVICE), "getRoleHolders", role);
        return l.isEmpty() ? null : (String) l.get(0);
    }

    private void limitAdmins() {
        Map<Guard, Set<String>> all = allowed;
        Set<String> keep = all == null ? null : all.get(Guard.ADMIN);
        if (keep == null) return;
        try {
            DevicePolicyManager m = c.getSystemService(DevicePolicyManager.class);
            List<ComponentName> admins = m.getActiveAdmins();
            if (admins != null) for (ComponentName a : admins) {
                if (!Guard.refuses(allowed, Guard.ADMIN, a.getPackageName()) || system(a.getPackageName())) continue;
                m.removeActiveAdmin(a);
                tell(Guard.ADMIN, a.getPackageName());
            }
            adminError = null;
        } catch (Throwable e) { adminError = cause(e); }
    }

    private void smsChanged() {
        if (allowed == null) return;
        handler.removeCallbacks(smsCheck);
        handler.post(smsCheck);
    }

    /** 0 if Android does not tell: then the access ends. */
    private int shellFlags(String pkg) {
        try {
            return (Integer) PackageManager.class.getMethod("getPermissionFlags", String.class, String.class, android.os.UserHandle.class)
                    .invoke(c.getPackageManager(), Guard.SHELL.permission, pkg, Process.myUserHandle());
        } catch (ReflectiveOperationException e) { android.util.Log.w("Vince", "permission flags", e); return 0; }
    }

    /** Ends the access to Shizuqu of every app the user did not allow. This process stays when the server restarts. */
    private void limitShell() {
        Map<Guard, Set<String>> all = allowed;
        Set<String> keep = all == null ? null : all.get(Guard.SHELL);
        if (keep == null) return;
        Set<String> stuck = new HashSet<>();
        try {
            for (String p : GuardActivity.shellApps(c)) {
                if (!Guard.refuses(allowed, Guard.SHELL, p) || system(p)) continue;
                // Ending the server would not help if Android keeps the permission, and as a new server brings a new watcher, that one
                // would end it again, without an end. Only the flags tell: an app that gives itself the permission back looks the same.
                if (Guard.fixed(shellFlags(p))) { stuck.add(p); continue; }
                Shell.exec("sh", "-c", Guard.revokeShell(p));
                if (GuardActivity.shellApps(c).contains(p)) stuck.add(p); else tell(Guard.SHELL, p);
            }
            shellError = stuck.isEmpty() ? null : stuck.toString();
        } catch (Throwable e) { shellError = cause(e); }
    }

    /** Takes SMS access from every installed app the user did not allow. Parts of the ROM are left to the user. */
    private void limitSms() {
        Map<Guard, Set<String>> all = allowed;
        if (all == null || all.get(Guard.SMS) == null) return;
        Set<String> sms = all.get(Guard.SMS), seen = new HashSet<>();
        boolean first = smsHandled == null;
        try {
            for (PackageInfo p : c.getPackageManager().getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
                if (p.applicationInfo == null || (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                List<String> asked = SmsRules.requested(p.requestedPermissions);
                if (asked.isEmpty()) continue;
                if (sms.contains(p.packageName)) continue;
                seen.add(p.packageName);
                List<String> granted = GuardActivity.granted(p);
                boolean reads = !granted.isEmpty() && SmsRules.reads(granted, AppAccess.parse(Shell.exec("cmd", "appops", "get", p.packageName)));
                // An app that was given empty data in the permission manager keeps it.
                if (!reads && (!granted.isEmpty() || !first && smsHandled.contains(p.packageName))) continue;
                if (!Guard.refuses(allowed, Guard.SMS, p.packageName)) continue;
                Shell.exec("sh", "-c", SmsRules.block(p.packageName, asked));
                if (reads || !first) tell(Guard.SMS, p.packageName);
            }
            // An app that was removed or allowed starts anew.
            smsHandled = seen;
            smsError = null;
        } catch (Throwable e) { smsError = cause(e); }
        handler.removeCallbacks(tidy);
        handler.postDelayed(tidy, 10_000);
    }

    /** Switches off every notification listener and accessibility service the user did not allow, parts of the ROM included, and foreign keyboards. */
    private void limitReaders() {
        Map<Guard, Set<String>> all = allowed;
        if (all == null) return;
        try {
            for (Guard g : all.keySet()) {
                if (g.setting == null) continue;
                String now = Shell.exec("settings", "get", "secure", g.setting);
                if (Guard.unread(now)) throw new IllegalStateException(now);
                Set<String> keep = new HashSet<>(all.get(g));
                if (!g.watchesSystem()) for (String p : Guard.packages(now)) if (system(p)) keep.add(p);
                Set<String> refused = Guard.components(now, keep, false);
                if (refused.isEmpty()) continue;
                Set<String> told = new LinkedHashSet<>();
                for (String x : refused) told.add(Guard.pkg(x));
                List<String> off = GuardActivity.components(c, g, told);
                // All of them change in one step, so look again if the user allowed one meanwhile.
                if (!told.stream().allMatch(p -> Guard.refuses(allowed, g, p))) { readerCheck.run(); continue; }
                Shell.exec("sh", "-c", g.off(now, keep, off));
                for (String p : told) tell(g, p);
            }
            readerError = null;
        } catch (Throwable e) { readerError = cause(e); }
    }

    private void tellNewApp() {
        Shell.exec("am", "broadcast", "-n", c.getPackageName() + "/" + GuardNoticeReceiver.class.getName(),
                "--es", GuardNoticeReceiver.KIND, GuardNoticeReceiver.NEW_APP);
    }

    private void tell(Guard g, String pkg) {
        Shell.exec("am", "broadcast", "-n", c.getPackageName() + "/" + GuardNoticeReceiver.class.getName(),
                "--es", GuardNoticeReceiver.PACKAGE, pkg, "--es", GuardNoticeReceiver.KIND, g.name());
    }

    // ---- App lock ----

    private void configureLock(boolean on, Set<String> packages, long relockMs) {
        try {
            exempt = exemptPackages(c);
            packages.removeAll(exempt);
            state.configure(on ? packages : new HashSet<>(), relockMs);
            if (on != lockOn) { if (on) listen(); else stopListening(); }
            lockOn = on;
            state.retry();
            lockError = null;
            if (on) check();
        } catch (Throwable e) {
            stopListening();
            lockOn = false;
            lockError = ERR_START + cause(e);
        }
    }

    private static Object taskService() throws Exception {
        return Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null);
    }

    private static Object activityService() throws Exception {
        return ActivityManager.class.getMethod("getService").invoke(null);
    }

    @SuppressLint("MissingPermission") // held by the shell uid
    private void listen() throws Exception {
        // Task events are not inspected: any of them triggers a new look at the visible tasks.
        keyguard.addKeyguardLockedStateListener(handler::post, keyguardListener);
        taskListener = register(taskService(), "registerTaskStackListener", "android.app.ITaskStackListener", new Binder() {
            @Override protected boolean onTransact(int code, Parcel v, Parcel y, int b) throws android.os.RemoteException {
                if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, v, y, b);
                requestCheck();
                return true;
            }
        });
        String name = "android.app.IProcessObserver";
        int servicesCode = transactionCode(name, "onForegroundServicesChanged"), activitiesCode = transactionCode(name, "onForegroundActivitiesChanged"),
                diedCode = transactionCode(name, "onProcessDied");
        processListener = register(activityService(), "registerProcessObserver", name, new Binder() {
            @Override protected boolean onTransact(int code, Parcel v, Parcel y, int b) throws android.os.RemoteException {
                if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, v, y, b);
                if (code != servicesCode && code != activitiesCode && code != diedCode) return true;
                v.enforceInterface(name);
                int pid = v.readInt(), uid = v.readInt();
                boolean calling = code == servicesCode && (v.readInt() & CALL_SERVICE) != 0;
                if (code != activitiesCode) handler.post(() -> { if (calling) inCall.put(pid, uid); else inCall.remove(pid); });
                requestCheck();
                return true;
            }
        });
        // Only changes are reported, so a call that runs already has to be looked up.
        inCall.putAll(runningCalls(Shell.exec("dumpsys", "activity", "services")));
    }

    /** Process and user id of every app with a call service, from the list of Android's services. */
    static Map<Integer, Integer> runningCalls(String services) {
        Map<Integer, Integer> calls = new HashMap<>();
        int pid = 0, uid = 0;
        for (String line : services.split("\n")) {
            if (line.contains("* ServiceRecord{")) pid = 0;
            Matcher a = SERVICE_APP.matcher(line), t = SERVICE_TYPE.matcher(line);
            if (a.find()) {
                pid = Integer.parseInt(a.group(1));
                uid = a.group(4) != null ? Integer.parseInt(a.group(4)) : Integer.parseInt(a.group(2)) * 100_000 + 10_000 + Integer.parseInt(a.group(3));
            } else if (pid != 0 && t.find() && (Long.parseLong(t.group(1), 16) & CALL_SERVICE) != 0) calls.put(pid, uid);
        }
        return calls;
    }

    @SuppressLint("MissingPermission")
    private void stopListening() {
        try { if (taskListener != null) call(taskService(), "unregisterTaskStackListener", taskListener); } catch (Throwable ignored) { }
        try { if (processListener != null) call(activityService(), "unregisterProcessObserver", processListener); } catch (Throwable ignored) { }
        try { keyguard.removeKeyguardLockedStateListener(keyguardListener); } catch (Throwable ignored) { }
        taskListener = processListener = null;
        inCall.clear();
        handler.removeCallbacks(look);
        handler.removeCallbacks(check);
        handler.removeCallbacks(verify);
    }

    /** Fakes a hidden AIDL interface for asBinder() only; calls arrive raw at b. */
    private static Object register(Object service, String method, String iface, Binder b, Object... before) throws Exception {
        Class<?> k = Class.forName(iface);
        Object o = Proxy.newProxyInstance(Watcher.class.getClassLoader(), new Class<?>[]{k}, (proxy, m, a) -> {
            switch (m.getName()) {
                case "asBinder": return b;
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == a[0];
                case "toString": return iface;
                default: return null;
            }
        });
        b.attachInterface((IInterface) o, iface);
        Object[] a = Arrays.copyOf(before, before.length + 1);
        a[before.length] = o;
        call(service, method, a);
        return o;
    }

    private static Object call(Object o, String name, Object... a) throws Exception {
        for (Method m : o.getClass().getMethods())
            if (m.getName().equals(name) && m.getParameterCount() == a.length) {
                m.setAccessible(true); // binder proxy classes are not public
                return m.invoke(o, a);
            }
        throw new NoSuchMethodException(name);
    }

    private static int transactionCode(String iface, String name) throws Exception {
        Field f = Class.forName(iface + "$Stub").getDeclaredField("TRANSACTION_" + name);
        f.setAccessible(true);
        return f.getInt(null);
    }

    private final Runnable look = () -> {
        screenChanged();
        // Nothing can be seen while the screen is off, and screenChanged() checks when it comes on.
        if (screenOn) check();
    };

    private void requestCheck() {
        handler.removeCallbacks(look);
        handler.post(look);
    }

    private void check() {
        if (!lockOn) return;
        try {
            String p = packageToLock();
            if (p == null) { state.retry(); return; }
            long s = SystemClock.elapsedRealtime();
            if (state.givenUp(p)) return;
            // Events caused by the lock opening must not start it again; look once more when the time is up.
            if (p.equals(lastPackage) && s - lastShown < 600) {
                handler.removeCallbacks(check);
                handler.postDelayed(check, 600);
                return;
            }
            lastPackage = p; lastShown = s;
            showLock(p);
            handler.removeCallbacks(verify);
            if (screenOn) handler.postDelayed(verify, 2000);
        } catch (Throwable e) { lockError = ERR_RUN + cause(e); }
    }

    /** Did the lock appear? If not, retries twice, then reports it on the settings screen. */
    private void verify() {
        if (!lockOn || !screenOn) return;
        try {
            String p = packageToLock();
            if (p == null) { state.retry(); lockError = null; return; }
            lockError = ERR_UNPROTECTED + p;
            state.failed(p);
            if (!state.givenUp(p)) { lastPackage = null; check(); }
        } catch (Throwable e) { lockError = ERR_RUN + cause(e); }
    }

    /** Visible app that needs unlocking; null if none or if the lock is already in front. */
    private String packageToLock() throws Exception {
        boolean keyguardLocked = keyguard.isKeyguardLocked(), first = true, lockShown = false;
        Set<String> foreground = new HashSet<>(), candidates = new LinkedHashSet<>();
        for (Object o : (List<?>) call(taskService(), "getTasks", 12, false, false, Display.INVALID_DISPLAY)) {
            ActivityManager.RunningTaskInfo g = (ActivityManager.RunningTaskInfo) o;
            if (g.topActivity == null || (Integer) call(g, "getWindowingMode") == PINNED) continue;
            // The first task is in front; it may not count as visible while the screen is off or it is still opening.
            boolean visible = (Boolean) g.getClass().getField("isVisible").get(g);
            if (!visible && !first) continue;
            first = false;
            if (g.topActivity.getClassName().equals(LockActivity.class.getName())) { lockShown = true; break; }
            // An app shown over the keyguard is a call or alarm screen; leave it alone.
            boolean skip = keyguardLocked && visible || isInCall(g.topActivity);
            // The app that started the task is visible behind another app's small window.
            for (ComponentName a : new ComponentName[]{g.topActivity, g.baseActivity}) {
                if (a == null) continue;
                foreground.add(a.getPackageName());
                if (!skip) candidates.add(a.getPackageName());
            }
        }
        long now = SystemClock.elapsedRealtime();
        state.expire(now);
        if (lockShown) foreground.clear();
        if (screenOn && !keyguardLocked) state.foreground(foreground, now);
        // Tasks come front to back: what was found before the lock lies above it.
        for (String p : candidates) if (!exempt.contains(p) && state.mustAsk(p)) return p;
        return null;
    }

    static boolean isCallScreen(String activity) { return CALL_SCREEN.matcher(activity).find(); }

    private boolean isInCall(ComponentName a) {
        if (isCallScreen(a.getClassName())) return true;
        if (inCall.isEmpty()) return false;
        try { return inCall.containsValue(c.getPackageManager().getPackageUid(a.getPackageName(), 0)); }
        catch (Exception e) { return false; }
    }

    private void showLock(String pkg) throws Exception {
        Bundle b = new Bundle();
        b.putBinder(LockActivity.WATCHER, this);
        Intent i = new Intent().setClassName(c.getPackageName(), LockActivity.class.getName())
                .putExtras(b).putExtra(LockActivity.PACKAGE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        int s = (Integer) call(taskService(), "startActivityAsUser", null, "com.android.shell", null, i, null, null, null, 0, 0, null, null, 0);
        if (s < 0) lockError = ERR_LAUNCH + s;
    }

    /** Never locked: Vince, home, phone, system UI and keyboards. */
    static Set<String> exemptPackages(Context c) {
        Set<String> s = new HashSet<>(Arrays.asList(c.getPackageName(), "com.android.systemui", "com.android.phone",
                "com.android.server.telecom", "com.android.incallui", "com.android.dialer", "com.google.android.dialer",
                "com.android.emergency", "com.android.permissioncontroller", "com.google.android.permissioncontroller"));
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (android.content.pm.ResolveInfo r : c.getPackageManager().queryIntentActivities(home, 0))
                if (!r.activityInfo.packageName.equals("com.android.settings")) s.add(r.activityInfo.packageName);
        } catch (RuntimeException ignored) { }
        try {
            android.telecom.TelecomManager t = c.getSystemService(android.telecom.TelecomManager.class);
            s.add(t.getDefaultDialerPackage());
            s.add(t.getSystemDialerPackage());
        } catch (RuntimeException ignored) { }
        try {
            for (android.view.inputmethod.InputMethodInfo m : c.getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .getEnabledInputMethodList()) s.add(m.getPackageName());
        } catch (RuntimeException ignored) { }
        return s;
    }

    private static String cause(Throwable e) {
        while (e.getCause() != null) e = e.getCause();
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }
}
