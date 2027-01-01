package vince.hub;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import rikka.shizuku.Shizuku;

/** Runs commands as root if available, else through Shizuku. The shell process (40 MB) ends after a minute without work. */
final class Shell {
    static final int NONE = 0, SHIZUKU = 1, ROOT = 2;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Boolean root;
    private static volatile IShell service;
    private static volatile CountDownLatch pending;
    private static final long IDLE = 60_000;
    private static final Runnable RELEASE = Shell::release;
    /** Not the lock of connect(): that waits for the main thread, where release() runs. */
    private static final Object BUSY = new Object();
    /** Calls that need the shell process now. */
    private static int busy;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder b) {
            service = IShell.Stub.asInterface(b);
            CountDownLatch k = pending;
            if (k != null) k.countDown();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            // May arrive after a new process has taken over.
            IShell s = service;
            if (s != null && !s.asBinder().pingBinder()) service = null;
        }
    };

    private Shell() {}

    static boolean shizukuRunning() {
        try { return Shizuku.pingBinder() && !Shizuku.isPreV11(); } catch (RuntimeException e) { return false; }
    }

    static boolean shizukuGranted() {
        try {
            return shizukuRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException e) { return false; }
    }

    /** Asks for root only if an su file exists. */
    private static boolean hasRoot() {
        Boolean r = root;
        if (r == null) {
            boolean found = false;
            String path = System.getenv("PATH");
            for (String d : ((path == null ? "" : path) + ":/system/bin:/system/xbin:/product/bin").split(":"))
                found |= !d.isEmpty() && new java.io.File(d, "su").exists();
            r = found && exec("su", "-c", "id -u").trim().equals("0");
            root = r;
        }
        return r;
    }

    /** Call from a background thread. */
    static int access() { return hasRoot() ? ROOT : shizukuGranted() ? SHIZUKU : NONE; }

    static void recheckRoot() { root = null; }

    /** Delivers the output on the main thread, or null without access. */
    static void run(String command, Consumer<String> result) {
        background(() -> runNow(command), result);
    }

    static <T> void background(java.util.function.Supplier<T> task, Consumer<T> result) {
        WORKER.execute(() -> {
            T c = task.get();
            MAIN.post(() -> result.accept(c));
        });
    }

    /**
     * Like run, but tells the two failures apart: null means that nothing was run, "" that access was lost on the way,
     * so part of the command may have taken effect.
     */
    static void runTracked(String command, Consumer<String> result) {
        background(() -> {
            if (access() == NONE) return null;
            String output = runNow(command);
            return output == null ? "" : output;
        }, result);
    }

    static String runNow(String command) {
        int d = access();
        if (d == ROOT) return exec("su", "-c", command);
        if (d == NONE) return null;
        begin();
        try {
            IShell s = connect();
            return s == null ? null : s.run(command);
        } catch (Exception e) {
            service = null;
            return null;
        } finally { end(); }
    }

    /** Keeps the shell process until end() is called as often. */
    static void begin() { synchronized (BUSY) { busy++; } }

    static void end() {
        synchronized (BUSY) { busy--; }
        MAIN.removeCallbacks(RELEASE);
        MAIN.postDelayed(RELEASE, IDLE);
    }

    private static void release() {
        synchronized (BUSY) {
            if (busy > 0 || service == null) return; // end() will ask again
            service = null;
            try { Shizuku.unbindUserService(serviceArgs(), CONNECTION, true); } catch (RuntimeException ignored) { }
        }
    }

    /** Connects to the shell process started by Shizuku, or returns null. */
    private static synchronized IShell connect() throws InterruptedException {
        IShell s = service;
        if (s != null && s.asBinder().pingBinder()) return s;
        pending = new CountDownLatch(1);
        MAIN.post(() -> {
            try { Shizuku.bindUserService(serviceArgs(), CONNECTION); } catch (RuntimeException ignored) { }
        });
        return pending.await(15, TimeUnit.SECONDS) ? service : null;
    }

    /** User ids without internet; null without shell access. Call from a background thread. */
    static int[] blockedUids() {
        begin();
        try {
            IShell s = shizukuGranted() ? connect() : null;
            return s == null ? null : s.blockedUids();
        } catch (Exception e) { return null; }
        finally { end(); }
    }

    /** False if the phone did not accept the change. Call from a background thread. */
    static boolean setInternet(int uid, boolean on) {
        begin();
        try {
            IShell s = shizukuGranted() ? connect() : null;
            if (s == null) return false;
            s.setInternet(uid, on);
            for (int u : s.blockedUids()) if (u == uid) return !on;
            return on;
        } catch (Exception e) { return false; }
        finally { end(); }
    }

    /** The pipe described in StorageHashes, or null without shell access. Call from a background thread, between begin() and end(). */
    static ParcelFileDescriptor storageHashes(String after) {
        try {
            IShell s = shizukuGranted() ? connect() : null;
            return s == null ? null : s.storageHashes(after);
        } catch (Exception e) { return null; }
    }

    private interface Call<T> { T on(IShell s) throws Exception; }

    /** other: the result without shell access or after an error. Call from a background thread. */
    private static <T> T call(T other, Call<T> call) {
        begin();
        try {
            IShell s = shizukuGranted() ? connect() : null;
            return s == null ? other : call.on(s);
        } catch (Exception e) { android.util.Log.w("Vince", "shell", e); return other; }
        finally { end(); }
    }

    /** See Hotspot.state(); null without shell access. */
    static String[] hotspot() { return call(null, IShell::hotspot); }
    static boolean blockClient(String mac, boolean on) { return call(false, s -> s.blockClient(mac, on)); }
    static boolean setSharedSound(boolean on) { return call(false, s -> { s.setSharedSound(on); return true; }); }

    private static Shizuku.UserServiceArgs serviceArgs() {
        return new Shizuku.UserServiceArgs(new ComponentName("vince.hub", ShellService.class.getName()))
                .daemon(false).processNameSuffix("shell").version(BuildConfig.VERSION_CODE);
    }

    static String exec(String... command) {
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            p.getOutputStream().close();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream g = p.getInputStream()) {
                byte[] t = new byte[8192];
                for (int n; (n = g.read(t)) > 0; ) o.write(t, 0, n);
            }
            p.waitFor();
            return o.toString("UTF-8");
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }
}
